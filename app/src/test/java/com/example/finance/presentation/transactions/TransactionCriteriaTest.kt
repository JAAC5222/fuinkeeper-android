package com.example.finance.presentation.transactions

import com.example.finance.data.local.entity.TransactionType
import com.example.finance.domain.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TransactionCriteriaTest {
    private fun millis(year: Int, month: Int, day: Int) =
        Calendar.getInstance().apply { clear(); set(year, month - 1, day, 12, 0, 0) }.timeInMillis

    private val now = millis(2026, 12, 9)

    private fun tx(
        walletId: Long = 1,
        categoryId: Long? = null,
        type: TransactionType = TransactionType.EXPENSE,
        date: Long = now,
        note: String = "",
        categoryName: String = "",
        toWalletId: Long? = null
    ) = Transaction(
        walletId = walletId, categoryId = categoryId, amount = 10.0, type = type, note = note,
        date = date, toWalletId = toWalletId, categoryName = categoryName
    )

    @Test
    fun `sin criterios coincide con todo y no esta activo`() {
        val criteria = TransactionCriteria()
        assertTrue(criteria.matches(tx(), now))
        assertFalse(criteria.isActive)
    }

    @Test
    fun `la busqueda ignora mayusculas y espacios alrededor`() {
        val criteria = TransactionCriteria(query = "  CAFE ")
        assertFalse(criteria.matches(tx(note = "Café con leche"), now)) // el acento cuenta
        assertTrue(criteria.matches(tx(note = "cafe con leche"), now))
        assertTrue(criteria.matches(tx(categoryName = "Cafeteria"), now))
        assertFalse(criteria.matches(tx(note = "gasolina"), now))
    }

    @Test
    fun `filtra por cuenta de origen o destino`() {
        val criteria = TransactionCriteria(walletId = 2)
        assertTrue(criteria.matches(tx(walletId = 2), now))
        assertTrue(criteria.matches(tx(walletId = 1, type = TransactionType.TRANSFER, toWalletId = 2), now))
        assertFalse(criteria.matches(tx(walletId = 1), now))
    }

    @Test
    fun `categoria y fuente de ingreso se combinan con y`() {
        assertTrue(TransactionCriteria(categoryId = 5).matches(tx(categoryId = 5), now))
        assertFalse(TransactionCriteria(categoryId = 5).matches(tx(categoryId = 6), now))
        assertFalse(TransactionCriteria(categoryId = 5, incomeSourceId = 7).matches(tx(categoryId = 5), now))
    }

    @Test
    fun `periodo este mes y mes pasado`() {
        val thisMonth = TransactionCriteria(period = TransactionPeriod.THIS_MONTH)
        val lastMonth = TransactionCriteria(period = TransactionPeriod.LAST_MONTH)
        val dec1 = millis(2026, 12, 1)
        val nov30 = millis(2026, 11, 30)
        assertTrue(thisMonth.matches(tx(date = dec1), now))
        assertFalse(thisMonth.matches(tx(date = nov30), now))
        assertTrue(lastMonth.matches(tx(date = nov30), now))
        assertFalse(lastMonth.matches(tx(date = dec1), now))
    }

    @Test
    fun `periodo ultimos 30 dias y este ano`() {
        val last30 = TransactionCriteria(period = TransactionPeriod.LAST_30_DAYS)
        assertTrue(last30.matches(tx(date = millis(2026, 11, 20)), now))
        assertFalse(last30.matches(tx(date = millis(2026, 10, 20)), now))
        val year = TransactionCriteria(period = TransactionPeriod.THIS_YEAR)
        assertTrue(year.matches(tx(date = millis(2026, 1, 1)), now))
        assertFalse(year.matches(tx(date = millis(2025, 12, 31)), now))
    }

    @Test
    fun `hasFilters ignora la busqueda de texto`() {
        assertFalse(TransactionCriteria(query = "x").hasFilters)
        assertTrue(TransactionCriteria(walletId = 1).hasFilters)
        assertEquals(TransactionPeriod.ALL.range(now), null)
    }
}
