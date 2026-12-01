package com.example.finance.data.local.dao

import androidx.room.*
import com.example.finance.data.local.entity.TransactionEntity
import com.example.finance.data.local.entity.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE syncStatus != 'DELETED' ORDER BY date DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE syncStatus != 'DELETED' AND date BETWEEN :startMillis AND :endMillis ORDER BY date DESC")
    fun getTransactionsByDateRange(startMillis: Long, endMillis: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE syncStatus != 'DELETED' ORDER BY date DESC LIMIT :limit")
    fun getRecentTransactions(limit: Int = 20): Flow<List<TransactionEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE syncStatus != 'DELETED' AND type = :type AND date BETWEEN :startMillis AND :endMillis")
    fun getSumByTypeAndDateRange(type: TransactionType, startMillis: Long, endMillis: Long): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE syncStatus != 'DELETED' AND categoryId = :categoryId AND type = 'EXPENSE' AND date BETWEEN :startMillis AND :endMillis")
    suspend fun getSpentByCategoryAndMonth(categoryId: Long, startMillis: Long, endMillis: Long): Double

    @Query("SELECT * FROM transactions WHERE remoteId = :remoteId")
    suspend fun getByRemoteId(remoteId: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE sharedRemoteId = :sharedRemoteId LIMIT 1")
    suspend fun getBySharedRemoteId(sharedRemoteId: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE syncStatus != 'SYNCED'")
    suspend fun getPending(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Query("UPDATE transactions SET syncStatus = 'DELETED' WHERE id = :id")
    suspend fun markDeleted(id: Long)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE remoteId IS NOT NULL AND remoteId NOT IN (:remoteIds)")
    suspend fun deleteNotIn(remoteIds: List<String>)
}
