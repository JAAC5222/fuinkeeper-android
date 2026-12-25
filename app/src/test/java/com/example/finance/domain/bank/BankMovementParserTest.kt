package com.example.finance.domain.bank

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Los textos son inventados con el estilo habitual; hay que afinarlos con notificaciones reales. */
class BankMovementParserTest {

    @Test
    fun purchaseWithMerchantAndCard() {
        val parsed = BankMovementParser.parse(
            "Compra con tu tarjeta",
            "Compra por $1,250.50 en OXXO REFORMA con tu tarjeta terminación 4321."
        )!!
        assertEquals(BankMovementKind.PURCHASE, parsed.kind)
        assertEquals(1250.50, parsed.amount, 0.0)
        assertEquals("OXXO REFORMA", parsed.merchant)
        assertEquals("4321", parsed.last4)
    }

    @Test
    fun depositIsIncome() {
        val parsed = BankMovementParser.parse("Depósito", "Recibiste un depósito de $3,000.00 en tu cuenta ****9876.")!!
        assertEquals(BankMovementKind.DEPOSIT, parsed.kind)
        assertEquals(3000.0, parsed.amount, 0.0)
        assertEquals("9876", parsed.last4)
    }

    @Test
    fun transferSentAndReceived() {
        val sent = BankMovementParser.parse("Transferencia", "Enviaste $500.00 a Juan Pérez.")!!
        assertEquals(BankMovementKind.TRANSFER_OUT, sent.kind)
        assertEquals("Juan Pérez", sent.merchant)

        val received = BankMovementParser.parse("Transferencia", "Te transfirió $750 María López.")!!
        assertEquals(BankMovementKind.TRANSFER_IN, received.kind)
        assertEquals(750.0, received.amount, 0.0)
    }

    @Test
    fun balanceMentionIsNotTheAmount() {
        val parsed = BankMovementParser.parse("Compra", "Compra de $89.90 en Spotify. Saldo disponible $4,000.00")!!
        assertEquals(89.90, parsed.amount, 0.0)
    }

    @Test
    fun rejectedPurchaseAndNoiseAreIgnored() {
        assertNull(BankMovementParser.parse("Compra rechazada", "Tu compra por $100 en Tienda fue rechazada."))
        assertNull(BankMovementParser.parse("Promoción", "Aprovecha meses sin intereses este fin de semana."))
        assertNull(BankMovementParser.parse("Aviso", "Tu estado de cuenta ya está disponible."))
    }

    @Test
    fun merchantKeyIgnoresCaseAccentsAndPunctuation() {
        assertEquals(BankMovementParser.merchantKey("Café  Ñandú #5"), BankMovementParser.merchantKey("cafe nandu 5"))
    }
}
