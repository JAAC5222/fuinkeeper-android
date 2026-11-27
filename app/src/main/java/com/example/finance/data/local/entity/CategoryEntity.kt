package com.example.finance.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CategoryType { INCOME, EXPENSE }

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val remoteId: String? = null,
    val name: String,
    val type: CategoryType,
    val colorHex: String = "#2196F3",
    val iconName: String = "category",
    val budgetLimit: Double = 0.0,
    val isDefault: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING
)
