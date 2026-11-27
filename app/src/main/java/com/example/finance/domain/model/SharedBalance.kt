package com.example.finance.domain.model

data class SharedDebt(
    val fromUserId: String,
    val fromUserName: String,
    val toUserId: String,
    val toUserName: String,
    val amount: Double
)

data class SharedExpenseSummary(
    val groupId: String,
    val debts: List<SharedDebt>
)

data class GroupMonthlyIncome(
    val incomeId: String,
    val userId: String,
    val userName: String,
    val amount: Double,
    val period: String
)

data class MemberIncomeShare(
    val userId: String,
    val userName: String,
    val income: Double,
    val percentage: Double
)

data class SharedExpenseItem(
    val id: String,
    val payerName: String,
    val amount: Double,
    val createdAt: String,
    val tag: String
)

enum class SharedSplitMode {
    ALL,
    TAG_50_50,
    TAG_PERCENTAGES,
    TAG_0_PERCENT
}

