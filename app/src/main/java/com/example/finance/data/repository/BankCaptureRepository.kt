package com.example.finance.data.repository

import com.example.finance.data.local.dao.PendingMovementDao
import com.example.finance.data.local.entity.BankLinkEntity
import com.example.finance.data.local.entity.MerchantCategoryEntity
import com.example.finance.data.local.entity.PendingMovementEntity
import com.example.finance.data.local.entity.PendingStatus
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.domain.bank.Bank
import com.example.finance.domain.bank.BankMovementKind
import com.example.finance.domain.bank.BankMovementParser
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** Movimientos leídos de las notificaciones de los bancos, a la espera de que el usuario los confirme. */
@Singleton
class BankCaptureRepository @Inject constructor(
    private val dao: PendingMovementDao,
    private val transactions: TransactionRepository
) {
    fun observePending(): Flow<List<PendingMovementEntity>> = dao.observePending()

    fun observePendingCount(): Flow<Int> = dao.observePendingCount()

    /** Guarda el movimiento de una notificación. Devuelve false si no es un movimiento o ya estaba. */
    suspend fun ingest(bank: Bank, title: String, text: String, postedAt: Long): Boolean {
        val parsed = BankMovementParser.parse(title, text) ?: return false
        val fingerprint = listOf(
            bank.name, parsed.kind.name, Math.round(parsed.amount * 100),
            parsed.merchant?.let(BankMovementParser::merchantKey).orEmpty(), parsed.last4.orEmpty()
        ).joinToString("|")

        // El banco puede publicar o actualizar la misma notificación varias veces.
        if (dao.countSimilar(fingerprint, postedAt - DUPLICATE_WINDOW, postedAt + DUPLICATE_WINDOW) > 0) return false

        dao.insert(
            PendingMovementEntity(
                bank = bank,
                kind = parsed.kind,
                amount = parsed.amount,
                merchant = parsed.merchant,
                last4 = parsed.last4,
                sourceText = "$title\n$text".trim(),
                postedAt = postedAt,
                fingerprint = fingerprint
            )
        )
        dao.deleteResolvedBefore(postedAt - RETENTION)
        return true
    }

    suspend fun suggestedWalletId(movement: PendingMovementEntity): Long? =
        movement.last4?.let { dao.getLinkedWallet(movement.bank, it) }

    suspend fun suggestedCategoryId(movement: PendingMovementEntity): Long? =
        movement.merchant?.let { dao.getMerchantCategory(BankMovementParser.merchantKey(it), movement.kind.isIncome) }

    /** Ya hay un movimiento igual (mismo importe y tipo, mismo día) registrado a mano o por otra vía. */
    suspend fun hasSimilarTransaction(movement: PendingMovementEntity): Boolean {
        val type = if (movement.kind.isIncome) TransactionType.INCOME else TransactionType.EXPENSE
        return transactions.getTransactionsByDateRange(movement.postedAt - DAY, movement.postedAt + DAY).first()
            .any { it.type == type && Math.abs(it.amount - movement.amount) < 0.005 }
    }

    /** Crea la transacción, recuerda billetera y categoría para la próxima vez y cierra el pendiente. */
    suspend fun confirm(
        movement: PendingMovementEntity,
        walletId: Long,
        categoryId: Long?,
        expenseMode: ExpenseMode,
        note: String
    ): Boolean {
        // Reclama el pendiente primero: si dos toques llegan juntos, solo uno crea la transacción.
        if (dao.resolve(movement.id, PendingStatus.CONFIRMED) == 0) return false

        val income = movement.kind.isIncome
        transactions.addTransaction(
            Transaction(
                walletId = walletId,
                categoryId = categoryId,
                amount = movement.amount,
                type = if (income) TransactionType.INCOME else TransactionType.EXPENSE,
                note = if (income) note.trim() else expenseMode.applyTo(note),
                date = movement.postedAt
            )
        )
        movement.last4?.let { dao.upsertLink(BankLinkEntity(movement.bank, it, walletId)) }
        if (categoryId != null) {
            movement.merchant?.let {
                dao.upsertMerchantCategory(MerchantCategoryEntity(BankMovementParser.merchantKey(it), income, categoryId))
            }
        }
        return true
    }

    suspend fun dismiss(movement: PendingMovementEntity) {
        dao.resolve(movement.id, PendingStatus.DISMISSED)
    }

    private companion object {
        const val DUPLICATE_WINDOW = 2 * 60 * 1000L
        const val DAY = 24 * 60 * 60 * 1000L
        const val RETENTION = 30 * DAY
    }
}
