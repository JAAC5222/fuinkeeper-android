package com.example.finance.presentation.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.finance.R
import com.example.finance.data.local.entity.PendingMovementEntity
import com.example.finance.domain.bank.BankMovementKind
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.presentation.components.ModernCard
import com.example.finance.util.formatMoney
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingMovementsScreen(
    onNavigateBack: () -> Unit,
    viewModel: PendingMovementsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirming by remember { mutableStateOf<PendingItem?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.bank_pending_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_cancel))
                    }
                }
            )
        }
    ) { padding ->
        if (state.items.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.bank_pending_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.items, key = { it.movement.id }) { item ->
                    PendingCard(
                        item = item,
                        onConfirm = { confirming = item },
                        onDismiss = { viewModel.dismiss(item.movement) }
                    )
                }
            }
        }
    }

    confirming?.let { item ->
        // Si la lista cambió y el movimiento ya no está, se cierra la hoja.
        if (state.items.none { it.movement.id == item.movement.id }) {
            confirming = null
        } else {
            ConfirmSheet(
                item = item,
                state = state,
                onDismiss = { confirming = null },
                onConfirm = { walletId, categoryId, mode, note ->
                    viewModel.confirm(item.movement, walletId, categoryId, mode, note)
                    confirming = null
                }
            )
        }
    }
}

@Composable
private fun PendingCard(item: PendingItem, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val movement = item.movement
    ModernCard(modifier = Modifier.fillMaxWidth(), onClick = onConfirm) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    stringResource(kindLabel(movement.kind)),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    (if (movement.kind.isIncome) "+" else "-") + formatMoney(movement.amount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (movement.kind.isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            movement.merchant?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Text(
                listOfNotNull(
                    movement.bank.displayName,
                    movement.last4?.let { "•••• $it" },
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(movement.postedAt))
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (item.possibleDuplicate) {
                Text(
                    stringResource(R.string.bank_pending_possible_duplicate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.bank_pending_dismiss)) }
                TextButton(onClick = onConfirm) { Text(stringResource(R.string.bank_pending_review)) }
            }
        }
    }
}

private fun kindLabel(kind: BankMovementKind): Int = when (kind) {
    BankMovementKind.PURCHASE -> R.string.bank_kind_purchase
    BankMovementKind.DEPOSIT -> R.string.bank_kind_deposit
    BankMovementKind.TRANSFER_OUT -> R.string.bank_kind_transfer_out
    BankMovementKind.TRANSFER_IN -> R.string.bank_kind_transfer_in
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfirmSheet(
    item: PendingItem,
    state: PendingUiState,
    onDismiss: () -> Unit,
    onConfirm: (walletId: Long, categoryId: Long?, ExpenseMode, note: String) -> Unit
) {
    val movement: PendingMovementEntity = item.movement
    val income = movement.kind.isIncome
    val categories = if (income) state.incomeCategories else state.expenseCategories

    var walletId by remember(movement.id) { mutableLongStateOf(item.suggestedWalletId ?: 0L) }
    var categoryId by remember(movement.id) { mutableLongStateOf(item.suggestedCategoryId ?: 0L) }
    var mode by remember(movement.id) { mutableStateOf(ExpenseMode.PERSONAL) }
    var note by remember(movement.id) { mutableStateOf(movement.merchant.orEmpty()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(kindLabel(movement.kind)) + " · " + formatMoney(movement.amount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (item.possibleDuplicate) {
                Text(
                    stringResource(R.string.bank_pending_possible_duplicate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Selector(
                label = stringResource(R.string.label_wallet),
                selected = state.wallets.firstOrNull { it.id == walletId }?.name
                    ?: stringResource(R.string.transactions_select_wallet),
                options = state.wallets.map { it.id to it.name },
                onSelected = { walletId = it }
            )
            Selector(
                label = stringResource(R.string.label_category),
                selected = categories.firstOrNull { it.id == categoryId }?.name
                    ?: stringResource(R.string.transactions_select_category),
                options = categories.map { it.id to it.name },
                onSelected = { categoryId = it }
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.label_note_optional)) },
                modifier = Modifier.fillMaxWidth()
            )
            if (!income) {
                Text(stringResource(R.string.label_expense_mode), style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ExpenseMode.PERSONAL to R.string.expense_mode_personal,
                        ExpenseMode.PERCENTAGES to R.string.expense_mode_percentages,
                        ExpenseMode.FIFTY_FIFTY to R.string.expense_mode_5050,
                        ExpenseMode.ZERO_PERCENT to R.string.expense_mode_zero
                    ).forEach { (value, label) ->
                        FilterChip(selected = mode == value, onClick = { mode = value }, label = { Text(stringResource(label)) })
                    }
                }
            }
            Text(
                movement.sourceText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { onConfirm(walletId, categoryId.takeIf { it != 0L }, mode, note) },
                enabled = walletId != 0L,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.bank_pending_register)) }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Selector(
    label: String,
    selected: String,
    options: List<Pair<Long, String>>,
    onSelected: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (id, title) ->
                DropdownMenuItem(text = { Text(title) }, onClick = {
                    onSelected(id)
                    expanded = false
                })
            }
        }
    }
}
