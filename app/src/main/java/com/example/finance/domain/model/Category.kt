package com.example.finance.domain.model

import com.example.finance.data.local.entity.CategoryType

data class Category(
    val id: Long = 0, val remoteId: String? = null, val name: String,
    val type: CategoryType,
    val colorHex: String = "#2196F3", val iconName: String = "category",
    val budgetLimit: Double = 0.0, val isDefault: Boolean = false
)
