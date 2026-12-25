package com.example.finance.presentation.home

import com.example.finance.presentation.components.TranslatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.finance.R
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.model.Wallet
import com.example.finance.presentation.components.walletBalanceText
import com.example.finance.presentation.components.AnimatedAmountText
import com.example.finance.presentation.components.AnimatedProgressBar
import com.example.finance.presentation.components.GradientHeroCard
import com.example.finance.presentation.components.ModernCard
import com.example.finance.presentation.components.StaggeredItem
import com.example.finance.presentation.components.bouncyClickable
import com.example.finance.presentation.shared.SharedBalanceViewModel
import com.example.finance.presentation.theme.FinTheme
import com.example.finance.presentation.theme.MoneyDisplay
import com.example.finance.util.formatMoney
import com.example.finance.util.toFormattedDate

// ── Main screen ──────────────────────────────────────────────────────

@Composable
fun HomeScreen(
    onNavigateToTransactions: () -> Unit = {},
    onNavigateToBudget: () -> Unit = {},
    onNavigateToStatistics: () -> Unit = {},
    onNavigateToBalance: () -> Unit = {},
    onNavigateToPending: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
    sharedBalanceViewModel: SharedBalanceViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingBank by viewModel.pendingBankMovements.collectAsStateWithLifecycle()
    val sharedState by sharedBalanceViewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        sharedBalanceViewModel.refresh()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                sharedBalanceViewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (sharedState.showMonthlyIncomePrompt) {
        MonthlyIncomeHomeDialog(
            period = sharedState.monthlyIncomePeriod.orEmpty(),
            suggestedAmount = sharedState.monthlyIncomeSuggestion,
            input = sharedState.monthlyIncomeInput,
            errorCode = sharedState.monthlyIncomeError,
            isSaving = sharedState.isSavingMonthlyIncome,
            onInputChanged = sharedBalanceViewModel::onMonthlyIncomeInputChanged,
            onSave = sharedBalanceViewModel::submitMonthlyIncome
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (sharedState.monthlyIncomeError == "MONTHLY_INCOME_CONTEXT" || sharedState.monthlyIncomeError == "MONTHLY_INCOME_LOAD") {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(
                        text = if (sharedState.monthlyIncomeError == "MONTHLY_INCOME_CONTEXT") {
                            stringResource(R.string.shared_monthly_income_context_error)
                        } else {
                            stringResource(R.string.shared_monthly_income_load_error)
                        },
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (pendingBank > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onNavigateToPending),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Text(
                        text = pluralStringResource(R.plurals.bank_pending_banner, pendingBank, pendingBank),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // ── Balance header ───────────────────────────
        item {
            StaggeredItem(index = 0) {
                BalanceHeader(
                    total = state.totalBalance,
                    income = state.monthlyIncome,
                    expense = state.monthlyExpense
                )
            }
        }

        // ── Quick actions ───────────────────────────
        item {
            StaggeredItem(index = 1) {
                QuickActionsRow(
                    onTransactionsClick = onNavigateToTransactions,
                    onBudgetClick = onNavigateToBudget,
                    onStatisticsClick = onNavigateToStatistics,
                    onBalanceClick = onNavigateToBalance
                )
            }
        }

        // ── Income vs Expense bar ───────────────────
        item {
            StaggeredItem(index = 2) {
                IncomeExpenseComparison(
                    income = state.monthlyIncome,
                    expense = state.monthlyExpense
                )
            }
        }

        // ── Wallets overview ────────────────────────
        if (state.wallets.isNotEmpty()) {
            item {
                StaggeredItem(index = 3) {
                    WalletsOverview(wallets = state.wallets)
                }
            }
        }

        // ── Recent transactions ─────────────────────
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.home_section_recent),
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = onNavigateToTransactions) {
                    Text(stringResource(R.string.action_see_all))
                }
            }
        }

        if (state.recentTransactions.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.home_no_transactions),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            itemsIndexed(state.recentTransactions, key = { _, tx -> tx.id }) { index, tx ->
                StaggeredItem(index = 4 + index, modifier = Modifier.animateItem()) {
                    TransactionRow(tx)
                }
            }
        }
    }
}

// ── Income vs Expense comparison ────────────────────────────────────

@Composable
private fun IncomeExpenseComparison(income: Double, expense: Double) {
    val net = income - expense
    val maxVal = maxOf(income, expense, 1.0)
    val incomeColor = FinTheme.colors.income
    val expenseColor = FinTheme.colors.expense

    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.home_income_label), style = MaterialTheme.typography.bodyMedium)
                Text(formatMoney(income), fontWeight = FontWeight.SemiBold, color = incomeColor)
            }
            AnimatedProgressBar(
                progress = (income / maxVal).toFloat(),
                brush = FinTheme.gradients.income,
                trackColor = incomeColor.copy(alpha = 0.12f),
                height = 8.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.home_expense_label), style = MaterialTheme.typography.bodyMedium)
                Text(formatMoney(expense), fontWeight = FontWeight.SemiBold, color = expenseColor)
            }
            AnimatedProgressBar(
                progress = (expense / maxVal).toFloat(),
                brush = FinTheme.gradients.expense,
                trackColor = expenseColor.copy(alpha = 0.12f),
                height = 8.dp
            )

            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.home_net_savings),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                AnimatedAmountText(
                    amount = net,
                    prefix = if (net >= 0) "+" else "",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (net >= 0) incomeColor else expenseColor
                )
            }
        }
    }
}

// ── Wallets overview ────────────────────────────────────────────────

@Composable
private fun WalletsOverview(wallets: List<Wallet>) {
    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .padding(20.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(R.string.home_wallets_overview),
                style = MaterialTheme.typography.titleMedium
            )
            wallets.forEach { wallet ->
                val walletColor = safeParseColor(wallet.colorHex)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(walletColor)
                    )
                    Text(
                        wallet.name,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        walletBalanceText(wallet),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

// ── Balance header ───────────────────────────────────────────────────

@Composable
private fun BalanceHeader(total: Double, income: Double, expense: Double) {
    GradientHeroCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.home_total_balance).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.7f)
            )
            AnimatedAmountText(
                amount = total,
                style = MoneyDisplay,
                color = Color.White
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroPill(
                    label = stringResource(R.string.home_income_label),
                    amount = income,
                    icon = Icons.Filled.ArrowUpward,
                    positive = true
                )
                HeroPill(
                    label = stringResource(R.string.home_expense_label),
                    amount = expense,
                    icon = Icons.Filled.ArrowUpward,
                    positive = false
                )
            }
        }
    }
}

@Composable
private fun HeroPill(label: String, amount: Double, icon: ImageVector, positive: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.15f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier
                .size(14.dp)
                .rotate(if (positive) 0f else 180f)
        )
        Text(
            formatMoney(amount),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White
        )
    }
}

// ── Quick actions row ────────────────────────────────────────────────

@Composable
private fun QuickActionsRow(
    onTransactionsClick: () -> Unit,
    onBudgetClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    onBalanceClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        QuickActionButton(
            icon = Icons.AutoMirrored.Filled.List,
            label = stringResource(R.string.nav_transactions),
            color = FinTheme.colors.accentBlue,
            onClick = onTransactionsClick
        )
        QuickActionButton(
            icon = Icons.Filled.AccountBalanceWallet,
            label = stringResource(R.string.nav_budget),
            color = FinTheme.colors.income,
            onClick = onBudgetClick
        )
        QuickActionButton(
            icon = Icons.Filled.ArrowUpward,
            label = stringResource(R.string.nav_statistics),
            color = FinTheme.colors.warning,
            onClick = onStatisticsClick
        )
        QuickActionButton(
            icon = Icons.Filled.AccountBalanceWallet,
            label = stringResource(R.string.shared_title),
            color = FinTheme.colors.accentPurple,
            onClick = onBalanceClick
        )
    }
}

@Composable
private fun MonthlyIncomeHomeDialog(
    period: String,
    suggestedAmount: Double,
    input: String,
    errorCode: String?,
    isSaving: Boolean,
    onInputChanged: (String) -> Unit,
    onSave: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.shared_monthly_income_title, period)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.shared_monthly_income_message))
                Text(
                    text = stringResource(R.string.shared_monthly_income_suggestion, formatMoney(suggestedAmount)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChanged,
                    singleLine = true,
                    label = { Text(stringResource(R.string.label_amount)) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorCode == "MONTHLY_INCOME_INVALID" || errorCode == "MONTHLY_INCOME_SAVE") {
                    Text(
                        text = if (errorCode == "MONTHLY_INCOME_INVALID") {
                            stringResource(R.string.shared_monthly_income_invalid)
                        } else {
                            stringResource(R.string.shared_monthly_income_save_error)
                        },
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onSave, enabled = !isSaving) {
                Text(stringResource(R.string.action_save))
            }
        }
    )
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .bouncyClickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(color.copy(alpha = 0.15f))
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

// ── Transaction row ──────────────────────────────────────────────────

@Composable
fun TransactionRow(transaction: Transaction, modifier: Modifier = Modifier) {
    val noNote = stringResource(R.string.home_no_note)
    val cleanNote = ExpenseMode.stripPrefix(transaction.note)
    ModernCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            val isTransfer = transaction.type.name == "TRANSFER"
            TranslatedContent(listOf(transaction.categoryName, cleanNote)) { (category, note) ->
                Text(
                    if (isTransfer) {
                        stringResource(
                            R.string.transfer_row_title,
                            transaction.walletName,
                            transaction.toWalletName
                        )
                    } else {
                        category.ifBlank { transaction.type.name }
                    },
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    note.ifBlank { noNote },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    transaction.date.toFormattedDate(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val isExpense = transaction.type.name == "EXPENSE"
                val sign = when {
                    isTransfer -> ""
                    isExpense -> "-"
                    else -> "+"
                }
                Text(
                    "$sign${formatMoney(transaction.amount)}",
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isTransfer -> MaterialTheme.colorScheme.primary
                        isExpense -> FinTheme.colors.expense
                        else -> FinTheme.colors.income
                    }
                )
            }
        }
    }
}

// ── Helpers ──────────────────────────────────────────────────────────

private fun safeParseColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF3B82F6)
    }
}
