package com.example.finance.presentation.setup

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.finance.R
import com.example.finance.data.local.entity.WalletType
import com.example.finance.presentation.components.AnimatedProgressBar
import com.example.finance.presentation.components.ModernCard
import com.example.finance.presentation.components.bouncyClickable
import com.example.finance.presentation.settings.LANG_EN
import com.example.finance.presentation.settings.LANG_ES
import com.example.finance.presentation.settings.LANG_SYSTEM
import com.example.finance.presentation.theme.FinTheme
import com.example.finance.util.categoryColors
import com.example.finance.util.categoryExpenseIcons
import com.example.finance.util.categoryIncomeIcons
import com.example.finance.util.iconForName
import com.example.finance.util.walletIcons
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SetupScreenV2(viewModel: SetupViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var direction by remember { mutableIntStateOf(1) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            SetupHeader(
                step = state.step,
                onSkip = { viewModel.skipSetup() }
            )
            LanguageSelector()
            Spacer(Modifier.height(4.dp))

            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = state.step,
                    transitionSpec = {
                        (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { direction * it / 2 } + fadeIn(tween(320)))
                            .togetherWith(
                                slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -direction * it / 2 } + fadeOut(tween(180))
                            )
                            .using(SizeTransform(clip = false))
                    },
                    label = "setupStep"
                ) { step ->
                    when (step) {
                        0 -> IncomeStep(
                            suggestions = state.incomeSuggestions,
                            onToggle = viewModel::toggleIncome,
                            onAddCustom = viewModel::addCustomIncome,
                            onEdit = viewModel::updateIncome,
                            onDelete = viewModel::removeIncome
                        )

                        1 -> WalletStep(
                            suggestions = state.walletSuggestions,
                            onToggle = viewModel::toggleWallet,
                            onAddCustom = viewModel::addCustomWallet,
                            onEdit = viewModel::updateWallet,
                            onDelete = viewModel::removeWallet
                        )

                        else -> ExpenseStep(
                            suggestions = state.expenseSuggestions,
                            onToggle = viewModel::toggleExpense,
                            onAddCustom = viewModel::addCustomExpense,
                            onEdit = viewModel::updateExpense,
                            onDelete = viewModel::removeExpense
                        )
                    }
                }

                if (state.isSaving) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        direction = -1
                        viewModel.previousStep()
                    },
                    enabled = state.step > 0 && !state.isSaving,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.setup_back))
                }

                if (state.step < 2) {
                    Button(
                        onClick = {
                            direction = 1
                            viewModel.nextStep()
                        },
                        enabled = !state.isSaving,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.setup_next), fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { viewModel.completeSetup() },
                        enabled = !state.isSaving && state.canFinish(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.setup_finish), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/* ── Header ────────────────────────────────────────────────────────────── */

@Composable
private fun SetupHeader(step: Int, onSkip: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (slideInVertically { it } + fadeIn()).togetherWith(slideOutVertically { -it } + fadeOut())
                },
                label = "stepCounter"
            ) { s ->
                Text(
                    text = stringResource(R.string.setup_step_counter, s + 1),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            TextButton(onClick = onSkip) {
                Text(stringResource(R.string.setup_skip))
            }
        }
        Text(
            text = stringResource(R.string.setup_title),
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(Modifier.height(12.dp))
        AnimatedProgressBar(
            progress = (step + 1) / 3f,
            brush = FinTheme.gradients.hero,
            height = 8.dp,
            modifier = Modifier.padding(end = 12.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.setup_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
    }
}

/* ── Language selector ─────────────────────────────────────────────────── */

@Composable
private fun LanguageSelector() {
    val currentLang = remember {
        val locales = AppCompatDelegate.getApplicationLocales()
        when {
            locales.isEmpty -> LANG_SYSTEM
            locales[0]?.language == "es" -> LANG_ES
            locales[0]?.language == "en" -> LANG_EN
            else -> LANG_SYSTEM
        }
    }

    ModernCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.Language, null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    stringResource(R.string.settings_language),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    LANG_SYSTEM to stringResource(R.string.settings_lang_system),
                    LANG_EN to stringResource(R.string.settings_lang_english),
                    LANG_ES to stringResource(R.string.settings_lang_spanish)
                ).forEach { (code, label) ->
                    FilterChip(
                        selected = currentLang == code,
                        onClick = {
                            val localeList = when (code) {
                                LANG_EN -> LocaleListCompat.forLanguageTags("en")
                                LANG_ES -> LocaleListCompat.forLanguageTags("es")
                                else -> LocaleListCompat.getEmptyLocaleList()
                            }
                            AppCompatDelegate.setApplicationLocales(localeList)
                        },
                        label = { Text(label, style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }
        }
    }
}

/* ── Income step ───────────────────────────────────────────────────────── */

@Composable
private fun IncomeStep(
    suggestions: List<SetupCategorySuggestion>,
    onToggle: (String) -> Unit,
    onAddCustom: (String, String, String) -> Unit,
    onEdit: (String, String, String, String) -> Unit,
    onDelete: (String) -> Unit
) {
    var selectedColor by remember { mutableStateOf("#4CAF50") }
    var selectedIcon by remember { mutableStateOf("attach_money") }
    var editingItem by remember { mutableStateOf<EditingCategory?>(null) }

    editingItem?.let { item ->
        EditItemDialog(
            initialName = item.name,
            initialColor = item.colorHex,
            initialIcon = item.iconName,
            iconOptions = categoryIncomeIcons,
            onDismiss = { editingItem = null },
            onSave = { name, color, icon, _ ->
                onEdit(item.id, name, color, icon)
                editingItem = null
            }
        )
    }

    StepScaffold(
        title = stringResource(R.string.setup_income_title),
        subtitle = stringResource(R.string.setup_income_subtitle),
        addLabel = stringResource(R.string.setup_add_income_source),
        selectedColor = selectedColor,
        iconOptions = categoryIncomeIcons,
        selectedIcon = selectedIcon,
        onColorSelected = { selectedColor = it },
        onIconSelected = { selectedIcon = it },
        onAddCustom = onAddCustom
    ) {
        items(suggestions, key = { it.id }) { item ->
            val resolvedName = item.customName ?: stringResource(item.nameResId!!)
            SuggestionRow(
                label = resolvedName,
                icon = item.iconName,
                colorHex = item.colorHex,
                selected = item.selected,
                onToggle = { onToggle(item.id) },
                onEdit = {
                    editingItem = EditingCategory(item.id, resolvedName, item.colorHex, item.iconName)
                },
                onDelete = { onDelete(item.id) }
            )
        }
    }
}

/* ── Wallet step ───────────────────────────────────────────────────────── */

@Composable
private fun WalletStep(
    suggestions: List<SetupWalletSuggestion>,
    onToggle: (String) -> Unit,
    onAddCustom: (String, WalletType, String, String) -> Unit,
    onEdit: (String, String, WalletType, String, String) -> Unit,
    onDelete: (String) -> Unit
) {
    var walletType by remember { mutableStateOf(WalletType.CASH) }
    var selectedColor by remember { mutableStateOf("#3F51B5") }
    var selectedIcon by remember { mutableStateOf("account_balance_wallet") }
    var editingItem by remember { mutableStateOf<EditingWallet?>(null) }

    editingItem?.let { item ->
        EditItemDialog(
            initialName = item.name,
            initialColor = item.colorHex,
            initialIcon = item.iconName,
            iconOptions = walletIcons,
            initialWalletType = item.type,
            onDismiss = { editingItem = null },
            onSave = { name, color, icon, type ->
                onEdit(item.id, name, type!!, color, icon)
                editingItem = null
            }
        )
    }

    StepScaffold(
        title = stringResource(R.string.setup_wallet_title),
        subtitle = stringResource(R.string.setup_wallet_subtitle),
        addLabel = stringResource(R.string.setup_add_wallet),
        selectedColor = selectedColor,
        iconOptions = walletIcons,
        selectedIcon = selectedIcon,
        onColorSelected = { selectedColor = it },
        onIconSelected = { selectedIcon = it },
        onAddCustom = { name, color, icon -> onAddCustom(name, walletType, color, icon) },
        extraControls = {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WalletType.entries.forEach { type ->
                    FilterChip(
                        selected = walletType == type,
                        onClick = { walletType = type },
                        label = { Text(stringResource(type.labelResId())) }
                    )
                }
            }
        }
    ) {
        items(suggestions, key = { it.id }) { item ->
            val resolvedName = item.customName ?: stringResource(item.nameResId!!)
            SuggestionRow(
                label = "$resolvedName (${stringResource(item.type.labelResId())})",
                icon = item.iconName,
                colorHex = item.colorHex,
                selected = item.selected,
                onToggle = { onToggle(item.id) },
                onEdit = {
                    editingItem = EditingWallet(
                        item.id, resolvedName, item.type, item.colorHex, item.iconName
                    )
                },
                onDelete = { onDelete(item.id) }
            )
        }
    }
}

/* ── Expense step ──────────────────────────────────────────────────────── */

@Composable
private fun ExpenseStep(
    suggestions: List<SetupCategorySuggestion>,
    onToggle: (String) -> Unit,
    onAddCustom: (String, String, String) -> Unit,
    onEdit: (String, String, String, String) -> Unit,
    onDelete: (String) -> Unit
) {
    var selectedColor by remember { mutableStateOf("#F44336") }
    var selectedIcon by remember { mutableStateOf("more_horiz") }
    var editingItem by remember { mutableStateOf<EditingCategory?>(null) }

    editingItem?.let { item ->
        EditItemDialog(
            initialName = item.name,
            initialColor = item.colorHex,
            initialIcon = item.iconName,
            iconOptions = categoryExpenseIcons,
            onDismiss = { editingItem = null },
            onSave = { name, color, icon, _ ->
                onEdit(item.id, name, color, icon)
                editingItem = null
            }
        )
    }

    StepScaffold(
        title = stringResource(R.string.setup_outcomes_title),
        subtitle = stringResource(R.string.setup_outcomes_subtitle),
        addLabel = stringResource(R.string.setup_add_outcome),
        selectedColor = selectedColor,
        iconOptions = categoryExpenseIcons,
        selectedIcon = selectedIcon,
        onColorSelected = { selectedColor = it },
        onIconSelected = { selectedIcon = it },
        onAddCustom = onAddCustom
    ) {
        items(suggestions, key = { it.id }) { item ->
            val resolvedName = item.customName ?: stringResource(item.nameResId!!)
            SuggestionRow(
                label = resolvedName,
                icon = item.iconName,
                colorHex = item.colorHex,
                selected = item.selected,
                onToggle = { onToggle(item.id) },
                onEdit = {
                    editingItem = EditingCategory(item.id, resolvedName, item.colorHex, item.iconName)
                },
                onDelete = { onDelete(item.id) }
            )
        }
    }
}

/* ── Suggestion row (animated card + edit + delete) ────────────────────── */

@Composable
private fun SuggestionRow(
    label: String,
    icon: String,
    colorHex: String,
    selected: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val color = try {
        Color(colorHex.toColorInt())
    } catch (_: Exception) {
        MaterialTheme.colorScheme.primary
    }

    val containerColor by animateColorAsState(
        targetValue = if (selected) color.copy(alpha = 0.16f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "suggestionContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) color else Color.Transparent,
        label = "suggestionBorder"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .bouncyClickable(onClick = onToggle),
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        iconForName(icon),
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = color
                    )
                }
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = color
                    )
                }
            }
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Filled.Edit,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

/* ── Edit dialog ───────────────────────────────────────────────────────── */

private data class EditingCategory(
    val id: String,
    val name: String,
    val colorHex: String,
    val iconName: String
)

private data class EditingWallet(
    val id: String,
    val name: String,
    val type: WalletType,
    val colorHex: String,
    val iconName: String
)

@Composable
private fun EditItemDialog(
    initialName: String,
    initialColor: String,
    initialIcon: String,
    iconOptions: List<String>,
    initialWalletType: WalletType? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, colorHex: String, iconName: String, walletType: WalletType?) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var colorHex by remember { mutableStateOf(initialColor) }
    var iconName by remember { mutableStateOf(initialIcon) }
    var walletType by remember { mutableStateOf(initialWalletType) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(stringResource(R.string.setup_edit_item)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.label_description)) },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    stringResource(R.string.label_color),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categoryColors.forEach { hex ->
                        val color = try {
                            Color(hex.toColorInt())
                        } catch (_: Exception) {
                            MaterialTheme.colorScheme.primary
                        }
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (colorHex == hex) {
                                Icon(
                                    Icons.Filled.Check, null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    stringResource(R.string.label_icon),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    iconOptions.forEach { icon ->
                        val sel = iconName == icon
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { iconName = icon },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                iconForName(icon),
                                contentDescription = null,
                                tint = if (sel) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (initialWalletType != null) {
                    Text(
                        stringResource(R.string.label_type),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletType.entries.forEach { type ->
                            FilterChip(
                                selected = walletType == type,
                                onClick = { walletType = type },
                                label = { Text(stringResource(type.labelResId())) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), colorHex, iconName, walletType) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

/* ── Wallet type helper ────────────────────────────────────────────────── */

private fun WalletType.labelResId(): Int = when (this) {
    WalletType.CASH -> R.string.setup_wallet_type_cash
    WalletType.CARD -> R.string.setup_wallet_type_card
    WalletType.SAVINGS -> R.string.setup_wallet_type_savings
    WalletType.INVESTMENT -> R.string.setup_wallet_type_investment
    WalletType.CREDIT -> R.string.setup_wallet_type_credit
}

/* ── Step scaffold (shared layout for each step) ───────────────────────── */

@Composable
private fun StepScaffold(
    title: String,
    subtitle: String,
    addLabel: String,
    selectedColor: String,
    iconOptions: List<String>,
    selectedIcon: String,
    onColorSelected: (String) -> Unit,
    onIconSelected: (String) -> Unit,
    onAddCustom: (String, String, String) -> Unit,
    extraControls: @Composable (() -> Unit)? = null,
    suggestionsContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    var customValue by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customValue,
                    onValueChange = { customValue = it },
                    singleLine = true,
                    label = { Text(addLabel) },
                    modifier = Modifier.weight(1f)
                )
                AssistChip(
                    onClick = {
                        onAddCustom(customValue, selectedColor, selectedIcon)
                        customValue = ""
                    },
                    enabled = customValue.isNotBlank(),
                    label = { Text(stringResource(R.string.action_add)) },
                    leadingIcon = { Icon(Icons.Filled.Add, null) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.label_color),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categoryColors) { hex ->
                    val color = try {
                        Color(hex.toColorInt())
                    } catch (_: Exception) {
                        MaterialTheme.colorScheme.primary
                    }
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(color)
                            .clickable { onColorSelected(hex) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedColor == hex) {
                            Icon(
                                Icons.Filled.Check, null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.label_icon),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(iconOptions) { iconName ->
                    val selected = selectedIcon == iconName
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { onIconSelected(iconName) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            iconForName(iconName),
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (extraControls != null) {
            item { extraControls() }
        }

        suggestionsContent()

        item { Spacer(Modifier.height(16.dp)) }
    }
}
