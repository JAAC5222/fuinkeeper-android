package com.example.finance.domain.repository

import com.example.finance.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

interface BudgetRepository {
    fun getBudgetsByMonth(month: Int, year: Int): Flow<List<BudgetEntity>>
    suspend fun getBudgetForCategory(categoryId: Long, month: Int, year: Int): BudgetEntity?
    suspend fun upsertBudget(budget: BudgetEntity): Long
    suspend fun deleteBudget(budget: BudgetEntity)
}
