package com.example.finance.presentation.statistics

import com.example.finance.data.local.entity.CategoryType
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class StatisticsCalculatorTest {
    private fun millis(year: Int, month: Int, day: Int) =
        Calendar.getInstance().apply { clear(); set(year, month - 1, day, 12, 0, 0) }.timeInMillis

    private fun tx(date: Long, amount: Double, type: TransactionType, categoryId: Long? = null) =
        Transaction(walletId = 1, categoryId = categoryId, amount = amount, type = type, date = date)

    private val later = millis(2027, 1, 1) // los meses de las pruebas ya pasaron

    private val food = Category(id = 1, name = "Food", type = CategoryType.EXPENSE, colorHex = "#F44336")
    private val car = Category(id = 2, name = "Car", type = CategoryType.EXPENSE, colorHex = "#2196F3")

    @Test
    fun `los meses terminan en el elegido y cruzan el cambio de ano`() {
        val result = buildStatistics(emptyList(), emptyList(), month = 2, year = 2026, months = 6, now = later)
        assertEquals(
            listOf(9 to 2025, 10 to 2025, 11 to 2025, 12 to 2025, 1 to 2026, 2 to 2026),
            result.monthly.map { it.month to it.year }
        )
    }

    @Test
    fun `suma ingresos y gastos por mes e ignora transferencias`() {
        val txs = listOf(
            tx(millis(2026, 12, 3), 1000.0, TransactionType.INCOME),
            tx(millis(2026, 12, 5), 200.0, TransactionType.EXPENSE, 1),
            tx(millis(2026, 11, 20), 50.0, TransactionType.EXPENSE, 1),
            tx(millis(2026, 12, 6), 999.0, TransactionType.TRANSFER)
        )
        val result = buildStatistics(txs, listOf(food), 12, 2026, now = later)
        assertEquals(1000.0, result.totalIncome, 0.0)
        assertEquals(200.0, result.totalExpense, 0.0)
        assertEquals(50.0, result.monthly[4].expense, 0.0) // noviembre
        assertEquals(6, result.monthly.size)
    }

    @Test
    fun `desglose por categoria ordenado y con gasto sin categoria aparte`() {
        val txs = listOf(
            tx(millis(2026, 12, 1), 30.0, TransactionType.EXPENSE, 1),
            tx(millis(2026, 12, 2), 70.0, TransactionType.EXPENSE, 2),
            tx(millis(2026, 12, 3), 5.0, TransactionType.EXPENSE, null),
            tx(millis(2026, 12, 4), 7.0, TransactionType.EXPENSE, 99), // categoría eliminada
            tx(millis(2026, 11, 4), 500.0, TransactionType.EXPENSE, 1) // otro mes
        )
        val result = buildStatistics(txs, listOf(food, car), 12, 2026, now = later)
        assertEquals(listOf("Car", "Food"), result.categoryBreakdown.map { it.name })
        assertEquals(30.0, result.categoryBreakdown[1].amount, 0.0)
        assertEquals(12.0, result.uncategorizedExpense, 0.0)
        assertEquals(result.totalExpense, result.categoryBreakdown.sumOf { it.amount } + result.uncategorizedExpense, 0.0)
    }

    @Test
    fun `gasto acumulado por dia`() {
        val txs = listOf(
            tx(millis(2026, 12, 1), 10.0, TransactionType.EXPENSE),
            tx(millis(2026, 12, 1), 5.0, TransactionType.EXPENSE),
            tx(millis(2026, 12, 3), 20.0, TransactionType.EXPENSE)
        )
        val result = buildStatistics(txs, emptyList(), 12, 2026, now = later)
        assertEquals(31, result.cumulativeExpense.size)
        assertEquals(15.0, result.cumulativeExpense[0], 0.0)
        assertEquals(15.0, result.cumulativeExpense[1], 0.0)
        assertEquals(35.0, result.cumulativeExpense[2], 0.0)
        assertEquals(35.0, result.cumulativeExpense.last(), 0.0)
    }

    @Test
    fun `en el mes en curso el acumulado llega solo hasta hoy`() {
        val txs = listOf(tx(millis(2026, 12, 2), 10.0, TransactionType.EXPENSE))
        val result = buildStatistics(txs, emptyList(), 12, 2026, now = millis(2026, 12, 9))
        assertEquals(9, result.cumulativeExpense.size)
        assertEquals(10.0, result.cumulativeExpense.last(), 0.0)
        // Un mes pasado o futuro se muestra completo.
        assertEquals(30, buildStatistics(txs, emptyList(), 11, 2026, now = millis(2026, 12, 9)).cumulativeExpense.size)
    }

    @Test
    fun `febrero tiene 28 o 29 dias`() {
        assertEquals(28, buildStatistics(emptyList(), emptyList(), 2, 2026, now = later).cumulativeExpense.size)
        assertEquals(29, buildStatistics(emptyList(), emptyList(), 2, 2028, now = later).cumulativeExpense.size)
    }

    @Test
    fun `rangeStart retrocede meses completos`() {
        val expected = Calendar.getInstance().apply { clear(); set(2026, 6, 1, 0, 0, 0) }.timeInMillis // 1 jul 2026
        assertEquals(expected, rangeStartMillis(12, 2026, 5))
    }
}
