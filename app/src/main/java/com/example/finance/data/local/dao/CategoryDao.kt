package com.example.finance.data.local.dao

import androidx.room.*
import com.example.finance.data.local.entity.CategoryEntity
import com.example.finance.data.local.entity.CategoryType
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE syncStatus != 'DELETED' ORDER BY name ASC")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE type = :type AND syncStatus != 'DELETED' ORDER BY name ASC")
    fun getCategoriesByType(type: CategoryType): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getCategoryById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE remoteId = :remoteId")
    suspend fun getByRemoteId(remoteId: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE syncStatus != 'SYNCED'")
    suspend fun getPending(): List<CategoryEntity>

    // No usar REPLACE: borra la fila, lo que deja sus transacciones sin categoría y elimina sus presupuestos.
    @Upsert
    suspend fun upsertCategory(category: CategoryEntity): Long

    @Query("UPDATE categories SET syncStatus = 'DELETED' WHERE id = :id")
    suspend fun markDeleted(id: Long)

    @Delete
    suspend fun deleteCategory(category: CategoryEntity)

    @Query("SELECT COUNT(*) FROM categories WHERE syncStatus != 'DELETED'")
    suspend fun getCategoryCount(): Int

    @Query("DELETE FROM categories WHERE remoteId IS NOT NULL AND remoteId NOT IN (:remoteIds)")
    suspend fun deleteNotIn(remoteIds: List<String>)
}
