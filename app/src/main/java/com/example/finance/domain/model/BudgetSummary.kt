package com.example.finance.domain.model

data class BudgetSummary(
    val categoryId: Long, val categoryName: String, val categoryColor: String,
    val categoryIcon: String, val limitAmount: Double, val spentAmount: Double
) {
    val remaining: Double get() = limitAmount - spentAmount
    val progress: Float get() = if (limitAmount > 0) (spentAmount / limitAmount).toFloat().coerceIn(0f, 1f) else 0f
    val isOverBudget: Boolean get() = spentAmount > limitAmount
}
