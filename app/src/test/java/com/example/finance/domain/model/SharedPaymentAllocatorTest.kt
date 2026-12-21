package com.example.finance.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SharedPaymentAllocatorTest {

    // Los gastos van del más nuevo al más viejo, como en la pantalla.
    private fun expense(id: String, payer: String, debtor: String, amount: Double, paid: Double = 0.0) =
        SharedExpenseItem(
            id = id, paymentRef = id, payerId = payer, payerName = payer, amount = amount * 2,
            createdAt = "", tag = "", comment = "", categoryName = null,
            shares = listOf(ExpenseShare(debtor, amount, paid))
        )

    private fun pending(items: List<SharedExpenseItem>, id: String, user: String) =
        items.first { it.id == id }.pendingFor(user)

    @Test
    fun generalPaymentFillsTheOldestFirst() {
        val items = listOf(
            expense("new", "b", "a", 500.0),
            expense("mid", "b", "a", 300.0),
            expense("old", "b", "a", 200.0)
        )
        val result = SharedPaymentAllocator.allocate(items, listOf(PaymentRecord("a", "b", 350.0)))

        assertEquals(0.0, pending(result, "old", "a"), 0.0)
        assertEquals(150.0, pending(result, "mid", "a"), 0.0) // Parcial: faltan 150.
        assertEquals(500.0, pending(result, "new", "a"), 0.0)
    }

    @Test
    fun expenseThatReducesTheDebtAlsoPaysTheOldest() {
        // A debe 1000 (500 + 500); B le debe a A 300 de un gasto que pagó A.
        val items = listOf(
            expense("favor", "a", "b", 300.0),
            expense("new", "b", "a", 500.0),
            expense("old", "b", "a", 500.0)
        )
        val result = SharedPaymentAllocator.allocate(items, emptyList())

        assertEquals(200.0, pending(result, "old", "a"), 0.0)
        assertEquals(500.0, pending(result, "new", "a"), 0.0)
        // Lo que debía B queda compensado.
        assertEquals(0.0, pending(result, "favor", "b"), 0.0)
    }

    @Test
    fun explicitPaymentsAreKeptAndNotCountedTwice() {
        val items = listOf(
            expense("new", "b", "a", 500.0, paid = 500.0), // Pagado expresamente.
            expense("old", "b", "a", 500.0)
        )
        val payments = listOf(PaymentRecord("a", "b", 500.0), PaymentRecord("a", "b", 100.0))
        val result = SharedPaymentAllocator.allocate(items, payments)

        assertEquals(0.0, pending(result, "new", "a"), 0.0)
        assertEquals(400.0, pending(result, "old", "a"), 0.0)
    }

    @Test
    fun nothingPaidLeavesEverythingPending() {
        val items = listOf(expense("x", "b", "a", 100.0))
        assertEquals(100.0, pending(SharedPaymentAllocator.allocate(items, emptyList()), "x", "a"), 0.0)
    }

    @Test
    fun overpaymentLeavesNoNegativePending() {
        val items = listOf(expense("x", "b", "a", 100.0))
        val result = SharedPaymentAllocator.allocate(items, listOf(PaymentRecord("a", "b", 250.0)))
        assertEquals(0.0, pending(result, "x", "a"), 0.0)
    }
}
