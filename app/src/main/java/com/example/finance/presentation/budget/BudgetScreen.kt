package com.example.finance.presentation.budget

import com.example.finance.presentation.components.TranslatedContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.finance.R
import com.example.finance.domain.model.BudgetSummary
import com.example.finance.domain.model.Category
import com.example.finance.presentation.components.AnimatedAmountText
import com.example.finance.presentation.components.AnimatedProgressBar
import com.example.finance.presentation.components.GradientHeroCard
import com.example.finance.presentation.components.ModernCard
import com.example.finance.presentation.components.StaggeredItem
import com.example.finance.presentation.theme.FinTheme
import com.example.finance.presentation.theme.MoneyMedium
import com.example.finance.util.formatMoney
import com.example.finance.util.iconForName
import com.example.finance.util.monthName
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    onNavigateBack: () -> Unit = {},
    viewModel: BudgetViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSetBudgetDialog by remember { mutableStateOf(false) }
    var direction by remember { mutableIntStateOf(1) }
    LaunchedEffect(Unit) { viewModel.uiEvent.collectLatest { snackbarHostState.showSnackbar(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_budget)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { direction = -1; viewModel.previousMonth() }) { Icon(Icons.Filled.ChevronLeft, null) }
                    AnimatedContent(
                        targetState = state.month to state.year,
                        transitionSpec = {
                            (slideInHorizontally { direction * it / 2 } + fadeIn())
                                .togetherWith(slideOutHorizontally { -direction * it / 2 } + fadeOut())
                        },
                        label = "budgetMonth"
                    ) { (month, year) ->
                        Text("${monthName(month)} $year", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { direction = 1; viewModel.nextMonth() }) { Icon(Icons.Filled.ChevronRight, null) }
                }
            }
            item {
                StaggeredItem(index = 0) {
                    GradientHeroCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(
                                        stringResource(R.string.budget_total).uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.75f)
                                    )
                                    AnimatedAmountText(
                                        amount = state.totalBudget,
                                        style = MoneyMedium,
                                        color = Color.White
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        stringResource(R.string.budget_spent).uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.75f)
                                    )
                                    AnimatedAmountText(
                                        amount = state.totalSpent,
                                        style = MoneyMedium,
                                        color = Color.White
                                    )
                                }
                            }
                            if (state.totalBudget > 0) {
                                Spacer(Modifier.height(14.dp))
                                AnimatedProgressBar(
                                    progress = (state.totalSpent / state.totalBudget).toFloat(),
                                    brush = SolidColor(Color.White),
                                    trackColor = Color.White.copy(alpha = 0.25f),
                                    height = 8.dp
                                )
                            }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.budget_category_budgets), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showSetBudgetDialog = true }) { Text(stringResource(R.string.budget_set_budget_btn)) }
                }
            }
            if (state.budgetSummaries.isEmpty())
                item { Text(stringResource(R.string.budget_none), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else
                itemsIndexed(state.budgetSummaries, key = { _, s -> s.categoryId }) { index, summary ->
                    StaggeredItem(index = 1 + index, modifier = Modifier.animateItem()) {
                        BudgetSummaryCard(summary)
                    }
                }
        }
    }
    if (showSetBudgetDialog) {
        SetBudgetDialog(state.expenseCategories, onDismiss = { showSetBudgetDialog = false },
            onConfirm = { catId, limit -> viewModel.setBudget(catId, limit); showSetBudgetDialog = false })
    }
}

@Composable
fun BudgetSummaryCard(summary: BudgetSummary) {
    val color = try { Color(android.graphics.Color.parseColor(summary.categoryColor)) } catch (_: Exception) { MaterialTheme.colorScheme.primary }
    val statusColor by animateColorAsState(
        targetValue = if (summary.isOverBudget) FinTheme.colors.expense else FinTheme.colors.income,
        label = "budgetStatus"
    )
    ModernCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(MaterialTheme.shapes.medium).background(color.copy(alpha = 0.15f)), Alignment.Center) {
                    Icon(iconForName(summary.categoryIcon), null, tint = color, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    TranslatedContent(listOf(summary.categoryName)) { (name) ->
                        Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text("${formatMoney(summary.spentAmount)} / ${formatMoney(summary.limitAmount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (summary.isOverBudget) "-${formatMoney(summary.spentAmount - summary.limitAmount)}"
                    else stringResource(R.string.budget_remaining_left, formatMoney(summary.remaining)),
                    style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold,
                    color = statusColor
                )
            }
            Spacer(Modifier.height(10.dp))
            AnimatedProgressBar(
                progress = summary.progress,
                brush = if (summary.isOverBudget) {
                    FinTheme.gradients.expense
                } else {
                    Brush.linearGradient(listOf(color.copy(alpha = 0.7f), color))
                },
                height = 6.dp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetBudgetDialog(categories: List<Category>, onDismiss: () -> Unit, onConfirm: (Long, Double) -> Unit) {
    var selectedCategoryId by remember { mutableLongStateOf(categories.firstOrNull()?.id ?: 0L) }
    var limitStr by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(stringResource(R.string.budget_set_monthly)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = categories.find { it.id == selectedCategoryId }?.name ?: stringResource(R.string.transactions_select_category),
                        onValueChange = {}, readOnly = true,
                        label = { Text(stringResource(R.string.label_category)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        categories.forEach { c ->
                            DropdownMenuItem(text = { Text(c.name) }, onClick = { selectedCategoryId = c.id; expanded = false })
                        }
                    }
                }
                OutlinedTextField(value = limitStr, onValueChange = { limitStr = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.budget_monthly_limit)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selectedCategoryId, limitStr.toDoubleOrNull() ?: 0.0) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
