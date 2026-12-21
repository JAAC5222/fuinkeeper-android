package com.example.finance.domain.model

/**
 * Marca "[SETTLEMENT:id]" al inicio de la nota de una transacción que refleja el pago de una deuda.
 * Viaja con la nota al sincronizar, así que otros dispositivos saben que ya se registró.
 */
object SettlementTag {
    private val prefix = Regex("^\\[SETTLEMENT:([^\\]]+)]\\s*")

    fun apply(settlementId: String, note: String): String =
        "[SETTLEMENT:$settlementId] ${strip(note).trim()}".trim()

    fun idOf(note: String): String? = prefix.find(note)?.groupValues?.get(1)

    fun strip(note: String): String = note.replaceFirst(prefix, "")
}

/**
 * Un ingreso con marca de pago de deuda es dinero que te devuelven de un gasto compartido: es como un
 * préstamo que te pagan, así que no cuenta como ingreso del mes.
 */
val Transaction.isDebtReimbursement: Boolean
    get() = type == com.example.finance.data.local.entity.TransactionType.INCOME && SettlementTag.idOf(note) != null
