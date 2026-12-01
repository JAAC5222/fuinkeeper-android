package com.example.finance.presentation.categories

import com.example.finance.presentation.components.TranslatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.finance.R
import com.example.finance.domain.model.Transaction
import com.example.finance.presentation.components.GradientHeroCard
import com.example.finance.presentation.components.ModernCard
import com.example.finance.presentation.components.StaggeredItem
import com.example.finance.presentation.components.bouncyClickable
import com.example.finance.presentation.home.TransactionRow
import com.example.finance.util.categoryColors
import com.example.finance.util.categoryExpenseIcons
import com.example.finance.util.iconForName
import com.example.finance.util.formatMoney
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailScreen(
    onNavigateBack: () -> Unit,
    viewModel: CategoryDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showEditDialog by remember { mutableStateOf(false) }
    var editingMovement by remember { mutableStateOf<Transaction?>(null) }
    var showDeleteMovementConfirm by remember { mutableStateOf(false) }
    var editMovementAmount by remember { mutableStateOf("") }
    var editMovementNote by remember { mutableStateOf("") }
    var editName by remember { mutableStateOf("") }
    var editBudget by remember { mutableStateOf("") }
    var editIcon by remember { mutableStateOf(categoryExpenseIcons.first()) }
    var editColor by remember { mutableStateOf(categoryColors.first()) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(state.category?.id) {
        state.category?.let { cat ->
            editName = cat.name
            editBudget = if (cat.budgetLimit > 0) cat.budgetLimit.toString() else ""
            editIcon = cat.iconName
            editColor = cat.colorHex
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.category?.name ?: stringResource(R.string.category_detail_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    TextButton(onClick = { showEditDialog = true }, enabled = state.category != null) {
                        Text(stringResource(R.string.category_detail_edit))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                val category = state.category
                if (category == null) {
                    ModernCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.err_category_not_found),
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    val baseColor = try {
                        Color(android.graphics.Color.parseColor(category.colorHex))
                    } catch (_: Exception) {
                        MaterialTheme.colorScheme.primary
                    }
                    StaggeredItem(index = 0) {
                        GradientHeroCard(
                            modifier = Modifier.fillMaxWidth(),
                            brush = Brush.linearGradient(
                                listOf(lerp(baseColor, Color.Black, 0.25f), baseColor)
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        iconForName(category.iconName),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TranslatedContent(listOf(category.name), onDarkBackground = true) { (name) ->
                                        Text(
                                            name,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color.White
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.categories_budget_fmt, formatMoney(category.budgetLimit)),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = stringResource(R.string.category_detail_total_movements, state.movements.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.movements.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.category_detail_no_movements),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            } else {
                item {
                    Text(
                        text = stringResource(R.string.category_detail_movements),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                itemsIndexed(state.movements, key = { _, tx -> tx.id }) { index, tx ->
                    StaggeredItem(index = 1 + index, modifier = Modifier.animateItem()) {
                        TransactionRow(
                            tx,
                            modifier = Modifier.bouncyClickable {
                                editingMovement = tx
                                editMovementAmount = tx.amount.toString()
                                editMovementNote = tx.note
                            }
                        )
                    }
                }
            }
        }
    }

    editingMovement?.let { movement ->
        AlertDialog(
            onDismissRequest = { editingMovement = null },
            title = { Text(stringResource(R.string.transactions_edit)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editMovementAmount,
                        onValueChange = { editMovementAmount = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.label_amount)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editMovementNote,
                        onValueChange = { editMovementNote = it },
                        label = { Text(stringResource(R.string.label_note_optional)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateMovement(
                            transaction = movement,
                            amount = editMovementAmount.toDoubleOrNull() ?: 0.0,
                            note = editMovementNote
                        )
                        editingMovement = null
                    },
                    enabled = (editMovementAmount.toDoubleOrNull() ?: 0.0) > 0.0
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        showDeleteMovementConfirm = true
                    }) {
                        Text(
                            stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    TextButton(onClick = { editingMovement = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        )
    }

    if (showDeleteMovementConfirm && editingMovement != null) {
        AlertDialog(
            onDismissRequest = { showDeleteMovementConfirm = false },
            title = { Text(stringResource(R.string.category_detail_delete_movement_title)) },
            text = { Text(stringResource(R.string.category_detail_delete_movement_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteMovement(editingMovement!!)
                        showDeleteMovementConfirm = false
                        editingMovement = null
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteMovementConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showEditDialog && state.category != null) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(stringResource(R.string.categories_edit_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text(stringResource(R.string.categories_name_label)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editBudget,
                        onValueChange = { editBudget = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.categories_monthly_budget)) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(stringResource(R.string.label_icon), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categoryExpenseIcons) { iconName ->
                            val selected = editIcon == iconName
                            Card(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clickable { editIcon = iconName },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                                shape = CircleShape
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = iconForName(iconName),
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(stringResource(R.string.label_color), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categoryColors) { hex ->
                            val selected = editColor == hex
                            val parsed = try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { MaterialTheme.colorScheme.primary }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(parsed)
                                    .clickable { editColor = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateCategory(
                            name = editName,
                            colorHex = editColor,
                            iconName = editIcon,
                            budgetLimit = editBudget.toDoubleOrNull() ?: 0.0
                        )
                        showEditDialog = false
                    },
                    enabled = editName.isNotBlank()
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}





