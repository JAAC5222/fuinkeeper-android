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
    /** Referencia de sus pagos; igual a [id] salvo que el gasto se haya vuelto a crear. */
    val paymentRef: String,
    val payerId: String,
    val payerName: String,
    val amount: Double,
    val createdAt: String,
    val tag: String,
    val comment: String,
    val categoryName: String?,
    /** Partes de quienes le deben a quien pagó. */
    val shares: List<ExpenseShare>
) {
    /** Lo que [userId] todavía debe de este gasto. */
    fun pendingFor(userId: String?): Double =
        shares.firstOrNull { it.userId == userId }?.pending ?: 0.0

    /** Cuánto de su parte lleva pagado [userId] (0 a 1); para los demás, el avance de todas las partes. */
    fun progressFor(userId: String?): Float {
        val relevant = shares.filter { it.userId == userId }.ifEmpty { shares }
        val total = relevant.sumOf { it.amount }
        if (total <= 0.0) return 0f
        val pending = relevant.sumOf { it.pending }
        return ((total - pending) / total).toFloat().coerceIn(0f, 1f)
    }

    /** Parte de [userId] en este gasto, o 0. */
    fun owedBy(userId: String?): Double = shares.firstOrNull { it.userId == userId }?.amount ?: 0.0

    /** Para quien debe, si ya pagó su parte; para los demás, si ya pagaron todos. */
    fun isPaidFor(userId: String?): Boolean {
        val relevant = shares.filter { it.userId == userId }.ifEmpty { shares }
        return relevant.isNotEmpty() && relevant.all { it.pending == 0.0 }
    }
}

data class ExpenseShare(
    val userId: String,
    val amount: Double,
    val paid: Double,
    val isSettled: Boolean = false
) {
    val pending: Double
        get() {
            val cents = Math.round((amount - paid) * 100)
            return if (isSettled || cents <= 0) 0.0 else cents / 100.0
        }
}

data class SharedExpenses(
    val items: List<SharedExpenseItem>,
    /** En false no se sabe qué está pagado y no se debe permitir pagar por transacción. */
    val paymentsAvailable: Boolean
)

data class ExpensePayment(val settlementId: String, val amount: Double)

enum class SharedSplitMode {
    ALL,
    TAG_50_50,
    TAG_PERCENTAGES,
    TAG_0_PERCENT
}

