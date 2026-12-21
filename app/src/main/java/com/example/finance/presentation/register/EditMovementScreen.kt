package com.example.finance.presentation.register

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.SettlementTag
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.model.Wallet
import java.math.BigDecimal

/**
 * Edición de un movimiento con la misma pantalla con que se registran, más el botón para eliminarlo.
 * La billetera y la categoría se mantienen; para cambiarlas hay que registrar el movimiento de nuevo.
 */
@Composable
fun EditMovementScreen(
    transaction: Transaction,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (amount: Double, note: String, expenseMode: ExpenseMode, dateMillis: Long) -> Unit
) {
    val wallet = wallets.find { it.id == transaction.walletId } ?: return
    val (mode, note) = remember(transaction.id) {
        ExpenseMode.parseFromStoredNote(SettlementTag.strip(transaction.note))
    }
    val initial = MovementInitial(
        amountExpression = BigDecimal.valueOf(transaction.amount).stripTrailingZeros().toPlainString(),
        note = note,
        expenseMode = mode,
        dateMillis = transaction.date,
        countedAmount = if (transaction.type == TransactionType.INCOME) 0.0 else transaction.amount
    )

    when (transaction.type) {
        TransactionType.EXPENSE -> MovementEntryScreen(
            wallet = wallet,
            targetName = transaction.categoryName,
            targetIconName = transaction.categoryIcon,
            targetColorHex = transaction.categoryColor,
            showExpenseMode = true,
            onDismiss = onDismiss,
            onConfirm = onSave,
            initial = initial,
            onDelete = onDelete
        )
        TransactionType.INCOME -> MovementEntryScreen(
            wallet = wallet,
            sourceName = transaction.categoryName,
            targetName = wallet.name,
            targetIconName = wallet.iconName,
            targetColorHex = wallet.colorHex,
            showExpenseMode = false,
            requireFunds = false,
            onDismiss = onDismiss,
            onConfirm = onSave,
            initial = initial,
            onDelete = onDelete
        )
        TransactionType.TRANSFER -> {
            val target = wallets.find { it.id == transaction.toWalletId }
            MovementEntryScreen(
                wallet = wallet,
                targetName = target?.name ?: transaction.toWalletName,
                targetIconName = target?.iconName ?: "account_balance_wallet",
                targetColorHex = target?.colorHex ?: wallet.colorHex,
                showExpenseMode = false,
                onDismiss = onDismiss,
                onConfirm = onSave,
                initial = initial,
                onDelete = onDelete
            )
        }
    }
}
