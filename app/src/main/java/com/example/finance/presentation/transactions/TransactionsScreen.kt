package com.example.finance.presentation.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.finance.R
import com.example.finance.presentation.register.EditMovementScreen
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.Wallet
import com.example.finance.presentation.components.StaggeredItem
import com.example.finance.presentation.components.bouncyClickable
import com.example.finance.presentation.home.TransactionRow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.TextButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Checkbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TransactionsScreen(
    onNavigateBack: () -> Unit = {},
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var pendingDelete by remember { mutableStateOf(emptyList<com.example.finance.domain.model.Transaction>()) }
    val selected = state.transactions.filter { it.id in selectedIds }
    val selecting = selected.isNotEmpty()

    fun toggle(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    BackHandler(enabled = selecting) { selectedIds = emptySet() }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (selecting) stringResource(R.string.transactions_selected_count, selected.size)
                        else stringResource(R.string.nav_transactions)
                    )
                },
                navigationIcon = {
                    if (selecting) {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel))
                        }
                    } else {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    }
                },
                actions = {
                    if (selecting) {
                        IconButton(onClick = { selectedIds = state.transactions.map { it.id }.toSet() }) {
                            Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.transactions_select_all))
                        }
                        IconButton(onClick = { pendingDelete = selected }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!selecting) {
                FloatingActionButton(onClick = { viewModel.showAddSheet() }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            TransactionSearchField(
                query = state.criteria.query,
                onQueryChange = viewModel::setSearch,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            TransactionFilterRow(
                state = state,
                onWallet = viewModel::setWallet,
                onCategory = viewModel::setCategory,
                onIncomeSource = viewModel::setIncomeSource,
                onPeriod = viewModel::setPeriod
            )

            if (state.transactions.isEmpty()) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        stringResource(R.string.transactions_none),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.criteria.isActive && !state.isLoading) {
                        TextButton(onClick = viewModel::clearFilters) {
                            Text(stringResource(R.string.transactions_clear_filters))
                        }
                    }
                }
            } else {
                val entries = remember(state.transactions) { groupByDay(state.transactions) }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        entries,
                        key = { _, entry -> if (entry is TransactionListEntry.Day) "day-${entry.date}" else "tx-${(entry as TransactionListEntry.Item).transaction.id}" }
                    ) { index, entry ->
                        if (entry is TransactionListEntry.Day) {
                            Text(
                                dayTitle(entry.date),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.animateItem().padding(top = if (index == 0) 0.dp else 8.dp)
                            )
                            return@itemsIndexed
                        }
                        val tx = (entry as TransactionListEntry.Item).transaction
                        StaggeredItem(index = index, modifier = Modifier.animateItem()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (selecting) {
                                    Checkbox(checked = tx.id in selectedIds, onCheckedChange = { toggle(tx.id) })
                                }
                                TransactionRow(
                                    tx,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(MaterialTheme.shapes.large)
                                        .combinedClickable(
                                            onClick = { if (selecting) toggle(tx.id) else viewModel.startEditTransaction(tx) },
                                            onLongClick = { toggle(tx.id) }
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showAddSheet) {
        AddTransactionSheet(
            wallets = state.wallets,
            expenseCategories = state.expenseCategories,
            incomeCategories = state.incomeCategories,
            onDismiss = { viewModel.hideAddSheet() },
            title = stringResource(R.string.transactions_add),
            initialTransaction = null,
            onConfirm = { walletId, categoryId, amount, type, note, expenseMode, _ ->
                viewModel.addTransaction(
                    walletId = walletId,
                    categoryId = categoryId,
                    amount = amount,
                    type = type,
                    note = note,
                    date = System.currentTimeMillis(),
                    toWalletId = null,
                    expenseMode = expenseMode
                )
            }
        )
    }

    state.editingTransaction?.let { editing ->
        EditMovementScreen(
            transaction = editing,
            wallets = state.wallets,
            onDismiss = { viewModel.stopEditTransaction() },
            onDelete = { pendingDelete = listOf(editing) },
            onSave = { amount, note, expenseMode, date ->
                viewModel.updateTransaction(
                    original = editing,
                    walletId = editing.walletId,
                    categoryId = editing.categoryId,
                    amount = amount,
                    type = editing.type,
                    note = note,
                    expenseMode = expenseMode,
                    toWalletId = editing.toWalletId,
                    date = date
                )
            }
        )
    }

    if (pendingDelete.isNotEmpty()) {
        DeleteTransactionsDialog(
            count = pendingDelete.size,
            onDismiss = { pendingDelete = emptyList() },
            onConfirm = { revertBalance ->
                viewModel.deleteTransactions(pendingDelete, revertBalance)
                pendingDelete = emptyList()
                selectedIds = emptySet()
            }
        )
    }
}

@Composable
internal fun DeleteTransactionsDialog(
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: (revertBalance: Boolean) -> Unit,
    warning: String? = null
) {
    var revertBalance by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transactions_delete_title)) },
        text = {
            androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.transactions_delete_message, count))
                warning?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { revertBalance = !revertBalance },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = revertBalance, onCheckedChange = { revertBalance = it })
                    Text(stringResource(R.string.transactions_revert_balance))
                }
                Text(
                    stringResource(R.string.transactions_revert_balance_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(revertBalance) }) {
                Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddTransactionSheet(
    wallets: List<Wallet>,
    expenseCategories: List<Category>,
    incomeCategories: List<Category>,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    title: String,
    initialTransaction: com.example.finance.domain.model.Transaction?,
    onConfirm: (walletId: Long, categoryId: Long?, amount: Double, type: TransactionType, note: String, expenseMode: ExpenseMode, toWalletId: Long?) -> Unit
) {
    val parsedInitialMode = remember(initialTransaction) {
        ExpenseMode.parseFromStoredNote(
            com.example.finance.domain.model.SettlementTag.strip(initialTransaction?.note.orEmpty())
        )
    }
    var type by remember(initialTransaction) { mutableStateOf(initialTransaction?.type ?: TransactionType.EXPENSE) }
    var walletId by remember(initialTransaction, wallets) { mutableLongStateOf(initialTransaction?.walletId ?: wallets.firstOrNull()?.id ?: 0L) }
    var categoryId by remember(initialTransaction) { mutableLongStateOf(initialTransaction?.categoryId ?: 0L) }
    var toWalletId by remember(initialTransaction) { mutableStateOf(initialTransaction?.toWalletId) }
    val isTransfer = type == TransactionType.TRANSFER
    var amount by remember(initialTransaction) { mutableStateOf(initialTransaction?.amount?.toString().orEmpty()) }
    var note by remember(initialTransaction) { mutableStateOf(parsedInitialMode.second) }
    var expenseMode by remember(initialTransaction) { mutableStateOf(parsedInitialMode.first) }

    val categories = if (type == TransactionType.INCOME) incomeCategories else expenseCategories
    if (categoryId == 0L && categories.isNotEmpty()) {
        categoryId = categories.first().id
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            if (!isTransfer) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(8.dp)) {
                        RowWithRadio(selected = type == TransactionType.EXPENSE, text = stringResource(R.string.label_expense)) {
                            type = TransactionType.EXPENSE
                            categoryId = 0L
                        }
                        RowWithRadio(selected = type == TransactionType.INCOME, text = stringResource(R.string.label_income)) {
                            type = TransactionType.INCOME
                            categoryId = 0L
                        }
                    }
                }
            }

            SimpleSelector(
                label = stringResource(if (isTransfer) R.string.transactions_from_wallet else R.string.label_wallet),
                selected = wallets.find { it.id == walletId }?.name ?: stringResource(R.string.transactions_select_wallet),
                options = wallets.map { it.id to it.name },
                onSelected = { walletId = it }
            )

            if (isTransfer) {
                SimpleSelector(
                    label = stringResource(R.string.transactions_to_wallet),
                    selected = wallets.find { it.id == toWalletId }?.name ?: stringResource(R.string.transactions_select_destination),
                    options = wallets.filter { it.id != walletId }.map { it.id to it.name },
                    onSelected = { toWalletId = it }
                )
            } else {
                SimpleSelector(
                    label = stringResource(R.string.label_category),
                    selected = categories.find { it.id == categoryId }?.name ?: stringResource(R.string.transactions_select_category),
                    options = categories.map { it.id to it.name },
                    onSelected = { categoryId = it }
                )
            }

            OutlinedTextField(value = amount, onValueChange = { amount = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text(stringResource(R.string.label_amount)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(stringResource(R.string.label_note_optional)) }, modifier = Modifier.fillMaxWidth())

            if (type == TransactionType.EXPENSE) {
                Text(stringResource(R.string.label_expense_mode), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                RowWithRadio(
                    selected = expenseMode == ExpenseMode.PERSONAL,
                    text = stringResource(R.string.expense_mode_personal)
                ) { expenseMode = ExpenseMode.PERSONAL }
                RowWithRadio(
                    selected = expenseMode == ExpenseMode.PERCENTAGES,
                    text = stringResource(R.string.expense_mode_percentages)
                ) { expenseMode = ExpenseMode.PERCENTAGES }
                RowWithRadio(
                    selected = expenseMode == ExpenseMode.FIFTY_FIFTY,
                    text = stringResource(R.string.expense_mode_5050)
                ) { expenseMode = ExpenseMode.FIFTY_FIFTY }
                RowWithRadio(
                    selected = expenseMode == ExpenseMode.ZERO_PERCENT,
                    text = stringResource(R.string.expense_mode_zero)
                ) { expenseMode = ExpenseMode.ZERO_PERCENT }
            }

            Button(onClick = {
                onConfirm(walletId, categoryId.takeIf { it != 0L }, amount.toDoubleOrNull() ?: 0.0, type, note, expenseMode, toWalletId)
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_save))
            }
            if (onDelete != null) {
                TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun RowWithRadio(selected: Boolean, text: String, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text, modifier = Modifier.padding(top = 12.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleSelector(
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
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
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

private sealed interface TransactionListEntry {
    data class Day(val date: java.time.LocalDate) : TransactionListEntry
    data class Item(val transaction: com.example.finance.domain.model.Transaction) : TransactionListEntry
}

/** Intercala un encabezado por cada día; las transacciones ya vienen de la más reciente a la más antigua. */
private fun groupByDay(transactions: List<com.example.finance.domain.model.Transaction>): List<TransactionListEntry> {
    val zone = java.time.ZoneId.systemDefault()
    val result = mutableListOf<TransactionListEntry>()
    var current: java.time.LocalDate? = null
    transactions.forEach { tx ->
        val day = java.time.Instant.ofEpochMilli(tx.date).atZone(zone).toLocalDate()
        if (day != current) {
            result += TransactionListEntry.Day(day)
            current = day
        }
        result += TransactionListEntry.Item(tx)
    }
    return result
}

@Composable
private fun dayTitle(date: java.time.LocalDate): String {
    val today = java.time.LocalDate.now()
    return when (date) {
        today -> stringResource(R.string.date_today)
        today.minusDays(1) -> stringResource(R.string.date_yesterday)
        else -> {
            val pattern = if (date.year == today.year) "EEEE, d MMM" else "EEEE, d MMM yyyy"
            date.format(java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.getDefault()))
                .replaceFirstChar { it.titlecase(java.util.Locale.getDefault()) }
        }
    }
}
