package com.example.finance.domain.repository

import com.example.finance.data.local.entity.TransactionType
import com.example.finance.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    fun getAllTransactions(): Flow<List<Transaction>>
    fun getTransactionsByDateRange(startMillis: Long, endMillis: Long): Flow<List<Transaction>>
    fun getRecentTransactions(limit: Int = 20): Flow<List<Transaction>>
    fun getSumByTypeAndDateRange(type: TransactionType, startMillis: Long, endMillis: Long): Flow<Double>
    suspend fun getSpentByCategoryAndMonth(categoryId: Long, startMillis: Long, endMillis: Long): Double
    suspend fun addTransaction(transaction: Transaction)
    suspend fun updateTransaction(transaction: Transaction)
    suspend fun getTransactionById(id: Long): Transaction?
    /** [revertBalance] en false borra el movimiento sin modificar el saldo de la billetera. */
    suspend fun deleteTransaction(transaction: Transaction, revertBalance: Boolean = true)
}
