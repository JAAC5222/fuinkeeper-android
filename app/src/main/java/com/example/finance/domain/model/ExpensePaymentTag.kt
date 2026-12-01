package com.example.finance.domain.model

/** Marca "[EXPENSE:ref]" en la nota de una liquidación que paga un gasto compartido concreto. */
object ExpensePaymentTag {
    private val pattern = Regex("^\\[EXPENSE:([^\\]]+)]")

    fun of(expenseRef: String): String = "[EXPENSE:$expenseRef]"

    fun refOf(note: String?): String? = note?.let { pattern.find(it)?.groupValues?.get(1) }
}
