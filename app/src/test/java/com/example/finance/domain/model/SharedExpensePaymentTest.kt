package com.example.finance.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedExpensePaymentTest {

    @Test
    fun descriptionRoundTrip() {
        val original = SharedDescription("Cena [viernes]", "Comida", "abc-123")
        assertEquals(original, SharedDescription.parse(original.encode()))
    }

    @Test
    fun bracketsInCategoryNameDoNotBreakTheMark() {
        val parsed = SharedDescription.parse(SharedDescription("x", "Casa [2]").encode())
        assertEquals("Casa (2)", parsed.categoryName)
        assertEquals("x", parsed.comment)
    }

    @Test
    fun legacyDescriptions() {
        assertEquals(SharedDescription("Despensa"), SharedDescription.parse("Despensa"))
        assertEquals("", SharedDescription.parse("50_50").comment)
        assertNull(SharedDescription.parse("50_50").categoryName)
    }

    @Test
    fun paymentTag() {
        assertEquals("abc", ExpensePaymentTag.refOf(ExpensePaymentTag.of("abc")))
        assertNull(ExpensePaymentTag.refOf(null))
        assertNull(ExpensePaymentTag.refOf("pago"))
    }

    @Test
    fun paidStateDependsOnWhoIsLooking() {
        val expense = item(ExpenseShare("a", 50.0, paid = 50.0), ExpenseShare("b", 30.0, paid = 0.0))
        assertTrue(expense.isPaidFor("a"))
        assertFalse(expense.isPaidFor("b"))
        assertFalse(expense.isPaidFor("payer"))
        assertEquals(30.0, expense.pendingFor("b"), 0.0)
        assertEquals(0.0, expense.pendingFor("payer"), 0.0)
    }

    @Test
    fun raisedShareLeavesOnlyTheDifferencePending() {
        assertEquals(10.1, ExpenseShare("a", 60.1, paid = 50.0).pending, 0.0)
    }

    @Test
    fun expenseWithoutSharesIsNotPaid() {
        assertFalse(item().isPaidFor("payer"))
    }

    private fun item(vararg shares: ExpenseShare) = SharedExpenseItem(
        id = "1", paymentRef = "1", payerId = "payer", payerName = "P", amount = 100.0,
        createdAt = "", tag = "", comment = "", categoryName = null, shares = shares.toList()
    )
}
