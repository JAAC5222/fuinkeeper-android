package com.example.finance.data.local.dao

import androidx.room.*
import com.example.finance.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE month = :month AND year = :year")
    fun getBudgetsByMonth(month: Int, year: Int): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId AND month = :month AND year = :year")
    suspend fun getBudgetForCategory(categoryId: Long, month: Int, year: Int): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE id = :id")
    suspend fun getBudgetById(id: Long): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE remoteId = :remoteId")
    suspend fun getByRemoteId(remoteId: String): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE syncStatus != 'SYNCED'")
    suspend fun getPending(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity): Long

    @Delete
    suspend fun deleteBudget(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE remoteId IS NOT NULL AND remoteId NOT IN (:remoteIds)")
    suspend fun deleteNotIn(remoteIds: List<String>)
}
