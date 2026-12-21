package com.example.finance.presentation.statistics

import com.example.finance.domain.model.isDebtReimbursement
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.Transaction
import java.util.Calendar

data class MonthTotals(val month: Int, val year: Int, val income: Double, val expense: Double)

/** Datos ya calculados para las gráficas de un mes. */
data class StatisticsData(
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    /** Gasto por categoría del mes, de mayor a menor. */
    val categoryBreakdown: List<CategorySpend> = emptyList(),
    /** Gasto del mes sin categoría (o con una categoría eliminada). */
    val uncategorizedExpense: Double = 0.0,
    /** Ingresos y gastos de los últimos meses, el último es el mes elegido. */
    val monthly: List<MonthTotals> = emptyList(),
    /** Gasto acumulado al cierre de cada día del mes elegido; en el mes en curso llega hasta hoy. */
    val cumulativeExpense: List<Double> = emptyList()
)

/** Primer instante del mes que queda [monthsBack] meses antes de [month]/[year]. */
fun rangeStartMillis(month: Int, year: Int, monthsBack: Int): Long =
    Calendar.getInstance().apply {
        clear()
        set(year, month - 1, 1, 0, 0, 0)
        add(Calendar.MONTH, -monthsBack)
    }.timeInMillis

/**
 * Calcula los datos de las gráficas. [transactions] debe cubrir al menos [months] meses que
 * terminan en [month]/[year]; las transferencias no cuentan como ingreso ni gasto. [now] decide
 * hasta qué día se acumula el gasto del mes en curso.
 */
fun buildStatistics(
    transactions: List<Transaction>,
    expenseCategories: List<Category>,
    month: Int,
    year: Int,
    months: Int = 6,
    now: Long = System.currentTimeMillis()
): StatisticsData {
    val keys = (months - 1 downTo 0).map { back ->
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
            add(Calendar.MONTH, -back)
        }.let { (it.get(Calendar.MONTH) + 1) to it.get(Calendar.YEAR) }
    }
    val income = HashMap<Pair<Int, Int>, Double>()
    val expense = HashMap<Pair<Int, Int>, Double>()
    val daysInMonth = Calendar.getInstance().apply { clear(); set(year, month - 1, 1) }
        .getActualMaximum(Calendar.DAY_OF_MONTH)
    val dailyExpense = DoubleArray(daysInMonth)
    val spentByCategory = HashMap<Long, Double>()
    var uncategorized = 0.0
    val knownIds = expenseCategories.map { it.id }.toSet()
    val cal = Calendar.getInstance()

    for (tx in transactions) {
        if (tx.type == TransactionType.TRANSFER || tx.isDebtReimbursement) continue
        cal.timeInMillis = tx.date
        val key = (cal.get(Calendar.MONTH) + 1) to cal.get(Calendar.YEAR)
        if (key !in keys) continue
        val target = if (tx.type == TransactionType.INCOME) income else expense
        target[key] = (target[key] ?: 0.0) + tx.amount
        if (tx.type == TransactionType.EXPENSE && key == (month to year)) {
            dailyExpense[cal.get(Calendar.DAY_OF_MONTH) - 1] += tx.amount
            val id = tx.categoryId
            if (id != null && id in knownIds) spentByCategory[id] = (spentByCategory[id] ?: 0.0) + tx.amount
            else uncategorized += tx.amount
        }
    }

    val monthly = keys.map { (m, y) -> MonthTotals(m, y, income[m to y] ?: 0.0, expense[m to y] ?: 0.0) }
    val breakdown = expenseCategories
        .mapNotNull { cat -> spentByCategory[cat.id]?.takeIf { it > 0 }?.let { CategorySpend(cat.name, it, cat.colorHex) } }
        .sortedByDescending { it.amount }
    val today = Calendar.getInstance().apply { timeInMillis = now }
    val isCurrentMonth = today.get(Calendar.MONTH) + 1 == month && today.get(Calendar.YEAR) == year
    val lastDay = if (isCurrentMonth) today.get(Calendar.DAY_OF_MONTH) else daysInMonth
    var running = 0.0
    val cumulative = dailyExpense.take(lastDay).map { running += it; running }

    return StatisticsData(
        totalIncome = monthly.last().income,
        totalExpense = monthly.last().expense,
        categoryBreakdown = breakdown,
        uncategorizedExpense = uncategorized,
        monthly = monthly,
        cumulativeExpense = cumulative
    )
}
