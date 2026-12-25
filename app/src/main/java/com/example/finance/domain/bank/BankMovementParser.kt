package com.example.finance.domain.bank

import java.text.Normalizer

/** Bancos cuyas notificaciones se leen, con el paquete de su app. */
enum class Bank(val displayName: String, val packageName: String) {
    BBVA("BBVA", "com.bancomer.mbanking"),
    NU("Nu", "com.nu.production");

    companion object {
        fun fromPackage(packageName: String): Bank? = entries.firstOrNull { it.packageName == packageName }
    }
}

enum class BankMovementKind { PURCHASE, DEPOSIT, TRANSFER_OUT, TRANSFER_IN;

    val isIncome: Boolean get() = this == DEPOSIT || this == TRANSFER_IN
}

data class ParsedMovement(
    val kind: BankMovementKind,
    val amount: Double,
    val merchant: String?,
    /** Últimos 4 dígitos de la tarjeta o cuenta, si la notificación los trae. */
    val last4: String?
)

/**
 * Interpreta el texto de una notificación bancaria. Es genérico (palabras clave en español); cada banco
 * puede afinarse después con ejemplos reales. Devuelve null si no parece un movimiento (promociones,
 * avisos, compras rechazadas) para no llenar la bandeja de ruido.
 */
object BankMovementParser {

    private val amountPattern = Regex("""\$\s?((?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d{1,2})?)""")
    private val last4Pattern = Regex("""(?:terminacion|terminada en|termina en|\*{2,}|x{2,}|\.{3})\s*(\d{4})\b""")
    private val rejected = listOf("rechazad", "declinad", "no se pudo", "no fue posible", "fallid", "cancelad")
    private val balanceWords = listOf("saldo", "disponible", "limite")

    // Se revisan en orden: lo más específico primero.
    private val kindKeywords: List<Pair<BankMovementKind, List<String>>> = listOf(
        BankMovementKind.TRANSFER_IN to listOf(
            "te transfirio", "te enviaron", "te envio", "recibiste una transferencia", "transferencia recibida",
            "llego una transferencia", "te mando", "spei recibido"
        ),
        BankMovementKind.TRANSFER_OUT to listOf(
            "enviaste", "transferiste", "transferencia enviada", "realizaste una transferencia", "spei enviado",
            "transferencia exitosa"
        ),
        BankMovementKind.DEPOSIT to listOf("deposito", "depositaron", "abono", "recibiste un pago", "recibiste"),
        BankMovementKind.PURCHASE to listOf("compra", "cargo", "pagaste", "consumo", "retiro", "pago de servicio", "pago")
    )

    fun parse(title: String, text: String): ParsedMovement? {
        val original = "$title. $text".trim()
        val normalized = normalize(original)
        if (rejected.any { it in normalized }) return null

        val amount = findAmount(normalized) ?: return null
        val kind = kindKeywords.firstOrNull { (_, words) -> words.any { it in normalized } }?.first ?: return null

        return ParsedMovement(
            kind = kind,
            amount = amount,
            merchant = findMerchant(original, kind),
            last4 = last4Pattern.find(normalized)?.groupValues?.get(1)
        )
    }

    /** Clave estable de un comercio para recordar su categoría. */
    fun merchantKey(merchant: String): String =
        normalize(merchant).replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun findAmount(normalized: String): Double? =
        amountPattern.findAll(normalized).firstNotNullOfOrNull { match ->
            val before = normalized.substring((match.range.first - 20).coerceAtLeast(0), match.range.first)
            if (balanceWords.any { it in before }) {
                null
            } else {
                match.groupValues[1].replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 }
            }
        }

    private fun findMerchant(original: String, kind: BankMovementKind): String? {
        val pattern = when (kind) {
            BankMovementKind.PURCHASE -> Regex("""\b[Ee]n\s+(.+?)(?=\s+(?:con|el|la|a las|por|tarjeta|terminaci)\b|[.,;]|$)""")
            BankMovementKind.TRANSFER_IN -> Regex("""\b(?:de|por parte de)\s+([A-ZÁÉÍÓÚÑ][^.,;]*?)(?=\s+(?:por|con|a tu|a su)\b|[.,;]|$)""")
            BankMovementKind.TRANSFER_OUT -> Regex("""\b(?:a|para)\s+([A-ZÁÉÍÓÚÑ][^.,;]*?)(?=\s+(?:por|con|desde)\b|[.,;]|$)""")
            BankMovementKind.DEPOSIT -> Regex("""\b(?:de|por parte de)\s+([A-ZÁÉÍÓÚÑ][^.,;]*?)(?=\s+(?:por|con|a tu)\b|[.,;]|$)""")
        }
        return pattern.find(original)?.groupValues?.get(1)?.trim()?.takeIf { it.length in 2..60 }
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
}
