package com.example.finance.data.repository

import com.example.finance.data.local.dao.CategoryDao
import com.example.finance.data.local.dao.TransactionDao
import com.example.finance.data.local.dao.WalletDao
import com.example.finance.data.local.entity.SyncStatus
import com.example.finance.data.local.entity.TransactionEntity
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.data.sync.SyncScheduler
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class TransactionRepositoryImpl @Inject constructor(
    private val transactionDao: TransactionDao,
    private val walletDao: WalletDao,
    private val categoryDao: CategoryDao,
    private val syncScheduler: SyncScheduler
) : TransactionRepository {

    override fun getAllTransactions(): Flow<List<Transaction>> =
        transactionDao.getAllTransactions().map { list -> list.map { it.toDomain() } }

    override fun getTransactionsByDateRange(startMillis: Long, endMillis: Long): Flow<List<Transaction>> =
        transactionDao.getTransactionsByDateRange(startMillis, endMillis).map { it.map { e -> e.toDomain() } }

    override fun getRecentTransactions(limit: Int): Flow<List<Transaction>> =
        transactionDao.getRecentTransactions(limit).map { it.map { e -> e.toDomain() } }

    override fun getSumByTypeAndDateRange(type: TransactionType, startMillis: Long, endMillis: Long): Flow<Double> =
        transactionDao.getSumByTypeAndDateRange(type, startMillis, endMillis)

    override suspend fun getSpentByCategoryAndMonth(categoryId: Long, startMillis: Long, endMillis: Long): Double =
        transactionDao.getSpentByCategoryAndMonth(categoryId, startMillis, endMillis)

    override suspend fun addTransaction(transaction: Transaction) {
        transactionDao.insertTransaction(transaction.toEntity())
        applyEffect(transaction, reverse = false)
        syncScheduler.requestSync()
    }

    override suspend fun updateTransaction(transaction: Transaction) {
        val oldEntity = transactionDao.getTransactionById(transaction.id)
        if (oldEntity == null) {
            addTransaction(transaction)
            return
        }

        // Revert old balance impact, then apply the new one.
        applyEffect(oldEntity.toDomain(), reverse = true)
        // Los ids remotos salen de la base: la pantalla pudo abrirse antes de sincronizar.
        transactionDao.insertTransaction(
            transaction.toEntity().copy(remoteId = oldEntity.remoteId, sharedRemoteId = oldEntity.sharedRemoteId)
        )
        applyEffect(transaction, reverse = false)
        syncScheduler.requestSync()
    }

    override suspend fun getTransactionById(id: Long): Transaction? {
        return transactionDao.getTransactionById(id)?.toDomain()
    }

    override suspend fun deleteTransaction(transaction: Transaction, revertBalance: Boolean) {
        val stored = transactionDao.getTransactionById(transaction.id) ?: return
        if (stored.syncStatus == SyncStatus.DELETED) return

        // Si ya existe en el backend, se conserva marcada hasta que la sincronización la borre allí.
        if (stored.remoteId != null || stored.sharedRemoteId != null) {
            transactionDao.markDeleted(stored.id)
        } else {
            transactionDao.deleteTransaction(stored)
        }
        if (revertBalance) applyEffect(stored.toDomain(), reverse = true)
        syncScheduler.requestSync()
    }

    private suspend fun applyEffect(transaction: Transaction, reverse: Boolean) {
        val sign = if (reverse) -1 else 1
        when (transaction.type) {
            TransactionType.INCOME -> walletDao.addToBalance(transaction.walletId, transaction.amount * sign)
            TransactionType.EXPENSE -> walletDao.addToBalance(transaction.walletId, -transaction.amount * sign)
            TransactionType.TRANSFER -> {
                walletDao.addToBalance(transaction.walletId, -transaction.amount * sign)
                transaction.toWalletId?.let { walletDao.addToBalance(it, transaction.amount * sign) }
            }
        }
    }

    private suspend fun TransactionEntity.toDomain(): Transaction {
        val wallet = walletDao.getWalletById(walletId)
        val category = categoryId?.let { categoryDao.getCategoryById(it) }
        return Transaction(id, remoteId, walletId, categoryId, amount, type, note, date, toWalletId,
            wallet?.name ?: "", category?.name ?: "", category?.colorHex ?: "#2196F3", category?.iconName ?: "category",
            toWalletId?.let { walletDao.getWalletById(it)?.name }.orEmpty())
    }

    private fun Transaction.toEntity() = TransactionEntity(
        id = id,
        remoteId = remoteId,
        walletId = walletId,
        categoryId = categoryId,
        amount = amount,
        type = type,
        note = note,
        date = date,
        toWalletId = toWalletId
    )
}
