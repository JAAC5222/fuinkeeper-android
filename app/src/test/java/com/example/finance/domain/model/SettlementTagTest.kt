package com.example.finance.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettlementTagTest {
    @Test
    fun `tag keeps the settlement id and is hidden from the visible note`() {
        val stored = SettlementTag.apply("abc-123", "Pago de deuda")

        assertEquals("abc-123", SettlementTag.idOf(stored))
        assertEquals("Pago de deuda", ExpenseMode.stripPrefix(stored))
    }

    @Test
    fun `reapplying the tag does not duplicate it`() {
        val stored = SettlementTag.apply("abc", SettlementTag.apply("abc", "nota"))

        assertEquals("[SETTLEMENT:abc] nota", stored)
    }

    @Test
    fun `notes without tag are untouched`() {
        assertNull(SettlementTag.idOf("[MODE:50_50] cena"))
        assertEquals("cena", ExpenseMode.stripPrefix("[MODE:50_50] cena"))
    }
}
