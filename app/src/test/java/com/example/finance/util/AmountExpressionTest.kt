package com.example.finance.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountExpressionTest {
    private fun type(keys: String) = keys.fold("", AmountExpression::press)

    private fun result(expression: String) = AmountExpression.evaluate(expression)?.toPlainString()

    @Test
    fun `respects operator precedence`() {
        assertEquals("16.00", result("10+3×2"))
        assertEquals("8.50", result("10−3÷2"))
        assertEquals("0.30", result("0.1+0.2"))
        assertEquals("33.33", result("100÷3"))
    }

    @Test
    fun `ignores a trailing operator and rejects invalid input`() {
        assertEquals("58.00", result("58+"))
        assertNull(result(""))
        assertNull(result("5÷0"))
    }

    @Test
    fun `keypad prevents malformed numbers`() {
        assertEquals("", type("+"))
        assertEquals("5−", type("5+−"))
        assertEquals("1.23", type("1..234"))
        assertEquals("0.5", type(".5"))
        assertEquals("7", type("07"))
    }

    @Test
    fun `resolve drops non positive results`() {
        assertEquals("20", AmountExpression.resolve("10×2"))
        assertEquals("", AmountExpression.resolve("1−5"))
        assertEquals("5÷0", AmountExpression.resolve("5÷0"))
    }

    @Test
    fun `display groups thousands`() {
        assertEquals("1,234,567.5+1,000", AmountExpression.display("1234567.5+1000"))
    }
}
