package com.example.finance.data.repository

import com.example.finance.data.local.dao.CategoryDao
import com.example.finance.data.local.entity.CategoryEntity
import com.example.finance.data.local.entity.CategoryType
import com.example.finance.data.local.entity.SyncStatus
import com.example.finance.data.sync.SyncScheduler
import com.example.finance.domain.model.Category
import com.example.finance.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class CategoryRepositoryImpl @Inject constructor(
    private val dao: CategoryDao,
    private val syncScheduler: SyncScheduler
) : CategoryRepository {
    override fun getAllCategories(): Flow<List<Category>> = dao.getAllCategories().map { it.map { e -> e.toDomain() } }
    override fun getCategoriesByType(type: CategoryType): Flow<List<Category>> = dao.getCategoriesByType(type).map { it.map { e -> e.toDomain() } }
    override suspend fun getCategoryById(id: Long): Category? = dao.getCategoryById(id)?.toDomain()
    override suspend fun upsertCategory(category: Category): Long {
        val existing = if (category.id != 0L) dao.getCategoryById(category.id) else null
        val entity = CategoryEntity(
            id = category.id,
            remoteId = category.remoteId ?: existing?.remoteId,
            name = category.name,
            type = category.type,
            colorHex = category.colorHex,
            iconName = category.iconName,
            budgetLimit = category.budgetLimit,
            isDefault = category.isDefault || (existing?.isDefault ?: false),
            syncStatus = SyncStatus.PENDING,
            updatedAt = System.currentTimeMillis()
        )
        val result = dao.upsertCategory(entity)
        syncScheduler.requestSync()
        return result
    }
    override suspend fun deleteCategory(category: Category) {
        val stored = dao.getCategoryById(category.id) ?: return
        if (stored.remoteId != null) {
            dao.markDeleted(stored.id)
        } else {
            dao.deleteCategory(stored)
        }
        syncScheduler.requestSync()
    }
    override suspend fun getCategoryCount(): Int = dao.getCategoryCount()
    private fun CategoryEntity.toDomain() = Category(id, remoteId, name, type, colorHex, iconName, budgetLimit, isDefault)
}
