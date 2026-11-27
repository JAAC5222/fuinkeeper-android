package com.example.finance.data.repository

import com.example.finance.data.local.dao.BudgetDao
import com.example.finance.data.local.entity.BudgetEntity
import com.example.finance.data.sync.SyncScheduler
import com.example.finance.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class BudgetRepositoryImpl @Inject constructor(
    private val dao: BudgetDao,
    private val syncScheduler: SyncScheduler
) : BudgetRepository {
    override fun getBudgetsByMonth(month: Int, year: Int): Flow<List<BudgetEntity>> = dao.getBudgetsByMonth(month, year)
    override suspend fun getBudgetForCategory(categoryId: Long, month: Int, year: Int): BudgetEntity? = dao.getBudgetForCategory(categoryId, month, year)
    override suspend fun upsertBudget(budget: BudgetEntity): Long =
        dao.upsertBudget(budget).also { syncScheduler.requestSync() }
    override suspend fun deleteBudget(budget: BudgetEntity) {
        dao.deleteBudget(budget)
        syncScheduler.requestSync()
    }
}
