package com.example.finance.presentation.shared

import com.example.finance.presentation.components.TranslatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.finance.R
import com.example.finance.domain.model.MemberIncomeShare
import com.example.finance.domain.model.SharedDebt
import com.example.finance.domain.model.SharedExpenseItem
import com.example.finance.presentation.components.AnimatedAmountText
import com.example.finance.presentation.components.AnimatedProgressBar
import com.example.finance.presentation.components.GradientHeroCard
import com.example.finance.presentation.components.ModernCard
import com.example.finance.presentation.components.StaggeredItem
import com.example.finance.presentation.theme.FinTheme
import com.example.finance.presentation.theme.MoneyDisplay
import com.example.finance.presentation.register.EditMovementScreen
import com.example.finance.presentation.transactions.DeleteTransactionsDialog
import com.example.finance.util.formatMoney
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SharedBalanceScreen(viewModel: SharedBalanceViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    val announcementText = state.incomeReadyAnnouncementPeriod?.let { period ->
        stringResource(R.string.shared_income_ready_announcement, formatPeriod(period))
    }
    LaunchedEffect(announcementText) {
        if (announcementText != null) {
            snackbarHostState.showSnackbar(announcementText)
            viewModel.onIncomeReadyAnnouncementDismissed()
        }
    }

    val paymentMessage = stringResource(R.string.shared_payment_registered)
    LaunchedEffect(state.paymentRegistered) {
        if (state.paymentRegistered) {
            viewModel.onPaymentMessageShown()
            // El host sobrevive a este efecto, que se reinicia al limpiar la marca.
            scope.launch { snackbarHostState.showSnackbar(paymentMessage) }
        }
    }

    state.debtBeingPaid?.let { debt ->
        PayDebtDialog(
            debt = debt,
            wallets = state.wallets,
            isPaying = state.isPaying,
            failed = state.paymentFailed,
            onDismiss = viewModel::cancelPayment,
            onConfirm = viewModel::payDebt
        )
    }

    state.expenseBeingPaid?.let { expense ->
        val pending = expense.pendingFor(state.currentUserId)
        val netOwed = state.debtsToPay.firstOrNull { it.toUserId == expense.payerId }?.amount ?: 0.0
        PayDebtDialog(
            debt = SharedDebt(
                fromUserId = state.currentUserId.orEmpty(),
                fromUserName = "",
                toUserId = expense.payerId,
                toUserName = expense.payerName,
                amount = pending
            ),
            wallets = state.wallets,
            isPaying = state.isPaying,
            failed = state.paymentFailed,
            onDismiss = viewModel::cancelExpensePayment,
            onConfirm = { _, walletId, note -> viewModel.payExpense(walletId, note) },
            title = stringResource(R.string.shared_expense_pay_title),
            summary = if (pending < expense.owedBy(state.currentUserId) - 0.005) {
                stringResource(
                    R.string.shared_expense_pay_summary_partial,
                    expense.payerName,
                    formatMoney(pending),
                    formatMoney(expense.owedBy(state.currentUserId) - pending),
                    formatMoney(expense.owedBy(state.currentUserId))
                )
            } else {
                stringResource(R.string.shared_expense_pay_summary, expense.payerName, formatMoney(pending))
            },
            note = stringResource(
                R.string.shared_expense_pay_note,
                expense.payerName,
                expense.comment.ifBlank { expense.categoryName ?: expense.createdAt }
            ),
            allowPartial = false,
            warning = if (pending > netOwed + 0.005) {
                stringResource(R.string.shared_expense_pay_over_net, expense.payerName, formatMoney(netOwed))
            } else {
                null
            }
        )
    }

    state.expenseBeingDeleted?.let { expense ->
        DeleteExpenseDialog(
            expense = expense,
            isDeleting = state.isDeleting,
            failed = state.deleteFailed,
            onDismiss = viewModel::cancelDeletingExpense,
            onConfirm = viewModel::deleteExpense
        )
    }

    state.editingTransaction?.let { editing ->
        EditMovementScreen(
            transaction = editing,
            wallets = state.wallets,
            onDismiss = viewModel::cancelTransactionChange,
            onDelete = { viewModel.startDeletingEdited() },
            onSave = { amount, note, expenseMode, date ->
                viewModel.saveTransaction(
                    editing.walletId, editing.categoryId, amount, editing.type, note, expenseMode, date
                )
            }
        )
    }

    if (state.deletingTransaction != null) {
        DeleteTransactionsDialog(
            count = 1,
            onDismiss = viewModel::cancelTransactionChange,
            onConfirm = viewModel::deleteOriginalTransaction,
            warning = if (state.deletingHasPayments) {
                stringResource(R.string.shared_expense_delete_has_payments)
            } else {
                null
            }
        )
    }

    val noticeMessage = state.expenseNotice?.let { notice ->
        stringResource(
            when (notice) {
                ExpenseNotice.AWAITING_PAYMENT -> R.string.shared_expense_awaiting
                ExpenseNotice.NOTHING_DUE -> R.string.shared_expense_nothing_due
                ExpenseNotice.PAYMENTS_UNAVAILABLE -> R.string.shared_expense_payments_unavailable
                ExpenseNotice.DELETED -> R.string.shared_expense_deleted
                ExpenseNotice.UPDATED -> R.string.msg_transaction_updated
                ExpenseNotice.SYNC_PENDING -> R.string.shared_expense_sync_pending
                ExpenseNotice.NOT_PAYER -> R.string.shared_expense_not_payer
                ExpenseNotice.NO_ORIGINAL -> R.string.shared_expense_no_original
                ExpenseNotice.CHANGE_FAILED -> R.string.shared_expense_change_failed
                ExpenseNotice.INVALID_AMOUNT -> R.string.err_amount_positive
            }
        )
    }
    LaunchedEffect(noticeMessage) {
        if (noticeMessage != null) {
            viewModel.onExpenseNoticeShown()
            scope.launch { snackbarHostState.showSnackbar(noticeMessage) }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StaggeredItem(index = 0) {
                    Column {
                        Text(
                            text = stringResource(R.string.shared_title),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = stringResource(R.string.shared_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                StaggeredItem(index = 1) {
                    GradientHeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        brush = if (state.signedNetBalance >= 0.0) {
                            FinTheme.gradients.income
                        } else {
                            FinTheme.gradients.expense
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.shared_net_balance_title).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            AnimatedAmountText(
                                amount = state.signedNetBalance,
                                style = MoneyDisplay,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            itemsIndexed(state.debtsToPay, key = { _, debt -> "debt-${debt.toUserId}" }) { _, debt ->
                Button(
                    onClick = { viewModel.startPayment(debt) },
                    enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.shared_pay_button, debt.toUserName, formatMoney(debt.amount)))
                }
            }

            val monthlyPeriod = state.monthlyIncomePeriod
            if (monthlyPeriod != null && (state.showMonthlyIncomePrompt || state.isEditingMonthlyIncome)) {
                item {
                    StaggeredItem(index = 2) {
                        MonthlyIncomePromptCard(
                            period = monthlyPeriod,
                            suggestion = state.monthlyIncomeSuggestion,
                            input = state.monthlyIncomeInput,
                            isSaving = state.isSavingMonthlyIncome,
                            error = state.monthlyIncomeError,
                            onInputChange = viewModel::onMonthlyIncomeInputChanged,
                            onSubmit = viewModel::submitMonthlyIncome,
                            onCancel = if (state.isEditingMonthlyIncome) {
                                viewModel::cancelEditingMonthlyIncome
                            } else {
                                null
                            }
                        )
                    }
                }
            } else if (monthlyPeriod != null && state.monthlyIncomeError != null) {
                item {
                    Text(
                        text = monthlyIncomeErrorText(state.monthlyIncomeError!!),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (monthlyPeriod != null && state.memberShares.isNotEmpty()) {
                item {
                    StaggeredItem(index = 3) {
                        MemberSharesCard(period = monthlyPeriod, shares = state.memberShares)
                    }
                }
            }

            if (monthlyPeriod != null && state.ownMonthlyIncome != null &&
                !state.showMonthlyIncomePrompt && !state.isEditingMonthlyIncome
            ) {
                item {
                    OutlinedButton(
                        onClick = viewModel::startEditingMonthlyIncome,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(
                                R.string.shared_monthly_income_edit,
                                formatMoney(state.ownMonthlyIncome!!)
                            )
                        )
                    }
                }
            }

            item {
                StaggeredItem(index = 4) {
                    Text(
                        text = stringResource(R.string.shared_expenses_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            if (state.isLoading || state.isApplyingChange) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            state.error?.let { error ->
                item {
                    Text(
                        text = when (error) {
                            "NO_GROUP" -> stringResource(R.string.shared_err_no_group)
                            else -> stringResource(R.string.shared_err_balance)
                        },
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (!state.isLoading && state.error == null && state.sharedExpenses.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.shared_no_shared_expenses),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!state.paymentsAvailable && state.sharedExpenses.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.shared_expense_payments_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            itemsIndexed(state.sharedExpenses, key = { _, e -> e.id }) { index, expense ->
                StaggeredItem(index = 5 + index, modifier = Modifier.animateItem()) {
                    SharedExpenseRow(
                        expense = expense,
                        dimmed = state.paymentsAvailable && expense.isPaidFor(state.currentUserId) &&
                            expense.id !in state.revealedExpenseIds,
                        progress = if (state.paymentsAvailable) expense.progressFor(state.currentUserId) else 0f,
                        onClick = { viewModel.onExpenseTapped(expense) },
                        canModify = expense.payerId == state.currentUserId,
                        onEdit = { viewModel.editExpense(expense) },
                        onDelete = { viewModel.startDeletingExpense(expense) }
                    )
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun MonthlyIncomePromptCard(
    period: String,
    suggestion: Double,
    input: String,
    isSaving: Boolean,
    error: String?,
    onInputChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onCancel: (() -> Unit)? = null
) {
    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.shared_monthly_income_title, formatPeriod(period)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.shared_monthly_income_message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (suggestion > 0.0) {
                Text(
                    text = stringResource(R.string.shared_monthly_income_suggestion, formatMoney(suggestion)),
                    style = MaterialTheme.typography.bodySmall,
                    color = FinTheme.colors.income
                )
            }
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                prefix = { Text("$") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = error != null,
                shape = MaterialTheme.shapes.medium
            )
            error?.let {
                Text(
                    text = monthlyIncomeErrorText(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Button(
                onClick = onSubmit,
                enabled = !isSaving && input.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(stringResource(R.string.action_save))
            }
            if (onCancel != null) {
                TextButton(onClick = onCancel, enabled = !isSaving, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
}

@Composable
private fun MemberSharesCard(period: String, shares: List<MemberIncomeShare>) {
    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.shared_monthly_share_title, formatPeriod(period)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            shares.forEachIndexed { index, share ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(
                            R.string.shared_monthly_share_line,
                            share.userName,
                            formatMoney(share.income),
                            share.percentage
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    AnimatedProgressBar(
                        progress = (share.percentage / 100.0).toFloat(),
                        brush = if (index % 2 == 0) {
                            FinTheme.gradients.memberA
                        } else {
                            FinTheme.gradients.memberB
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun monthlyIncomeErrorText(error: String): String = when (error) {
    "MONTHLY_INCOME_INVALID" -> stringResource(R.string.shared_monthly_income_invalid)
    "MONTHLY_INCOME_SAVE" -> stringResource(R.string.shared_monthly_income_save_error)
    "MONTHLY_INCOME_CONTEXT" -> stringResource(R.string.shared_monthly_income_context_error)
    else -> stringResource(R.string.shared_monthly_income_load_error)
}

private fun formatPeriod(period: String): String = runCatching {
    YearMonth.parse(period)
        .format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
}.getOrDefault(period)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SharedExpenseRow(
    expense: SharedExpenseItem,
    dimmed: Boolean,
    progress: Float,
    onClick: () -> Unit,
    canModify: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(
                onClick = onClick,
                // En gastos de otra persona se explica por qué no se pueden cambiar.
                onLongClick = { if (canModify) showMenu = true else onEdit() }
            )
    ) {
        // El filtro de pagada no debe cubrir el distintivo: debajo va el original.
        SharedExpenseCard(expense, translate = !dimmed)
        // El fondo se va llenando de abajo hacia arriba conforme se paga; al llegar al 100 % queda la marca.
        if (progress > 0f && !dimmed) {
            val animated by animateFloatAsState(progress, label = "paidProgress")
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(MaterialTheme.shapes.large),
                contentAlignment = Alignment.BottomStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(animated)
                        .background(FinTheme.colors.income.copy(alpha = 0.22f))
                )
            }
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shared_expense_menu_edit)) },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                onClick = {
                    showMenu = false
                    onEdit()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                onClick = {
                    showMenu = false
                    onDelete()
                }
            )
        }
        if (dimmed) {
            val paidLabel = stringResource(R.string.shared_expense_paid)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(MaterialTheme.shapes.large)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .semantics { contentDescription = paidLabel },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✔️", style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
    }
}

@Composable
private fun SharedExpenseCard(expense: SharedExpenseItem, translate: Boolean) {
    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.shared_expense_row_payer, expense.payerName),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.shared_expense_row_amount, formatMoney(expense.amount)),
                    style = MaterialTheme.typography.titleSmall,
                    color = FinTheme.colors.expense
                )
            }
            TranslatedContent(
                texts = listOf(expense.comment, expense.categoryName.orEmpty()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                enabled = translate
            ) { (comment, category) ->
                Text(
                    text = stringResource(
                        R.string.shared_expense_row_comment,
                        comment.ifBlank { stringResource(R.string.shared_expense_no_comment) }
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(
                        R.string.shared_expense_row_category,
                        category.ifBlank { stringResource(R.string.shared_expense_no_category) }
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Text(
                text = stringResource(R.string.shared_expense_row_date, expense.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.shared_expense_row_tag, expense.tag),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
