package com.example.finance.presentation.shared

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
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
import com.example.finance.domain.model.SharedExpenseItem
import com.example.finance.presentation.components.AnimatedAmountText
import com.example.finance.presentation.components.AnimatedProgressBar
import com.example.finance.presentation.components.GradientHeroCard
import com.example.finance.presentation.components.ModernCard
import com.example.finance.presentation.components.StaggeredItem
import com.example.finance.presentation.theme.FinTheme
import com.example.finance.presentation.theme.MoneyDisplay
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

            if (state.isLoading) {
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

            itemsIndexed(state.sharedExpenses, key = { _, e -> e.id }) { index, expense ->
                StaggeredItem(index = 5 + index, modifier = Modifier.animateItem()) {
                    SharedExpenseRow(expense)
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

@Composable
private fun SharedExpenseRow(expense: SharedExpenseItem) {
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
