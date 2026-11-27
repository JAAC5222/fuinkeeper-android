package com.example.finance.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Lógica de la calculadora de importes. La expresión es texto como "1200+35.5×2":
 * dígitos, "." y los operadores [OPERATORS]. × y ÷ tienen prioridad sobre + y −.
 */
object AmountExpression {
    const val OPERATORS = "×÷+−"
    private const val MAX_INTEGER_DIGITS = 10
    private const val MAX_DECIMALS = 2
    private const val MAX_LENGTH = 40
    private val tokenRegex = Regex("[0-9.]+|[$OPERATORS]")

    /** Devuelve la expresión tras pulsar [key]; si la tecla no es válida ahí, no cambia. */
    fun press(expression: String, key: Char): String {
        if (key in OPERATORS) {
            val base = expression.trimEnd { it in OPERATORS || it == '.' }
            return if (base.isEmpty() || base.length >= MAX_LENGTH) expression else base + key
        }
        if (expression.length >= MAX_LENGTH) return expression

        val number = expression.takeLastWhile { it !in OPERATORS }
        return when {
            key == '.' -> when {
                '.' in number -> expression
                number.isEmpty() -> expression + "0."
                else -> "$expression."
            }
            !key.isDigit() -> expression
            number == "0" -> expression.dropLast(1) + key
            '.' in number ->
                if (number.substringAfter('.').length < MAX_DECIMALS) expression + key else expression
            number.length < MAX_INTEGER_DIGITS -> expression + key
            else -> expression
        }
    }

    /** Resultado con 2 decimales, o null si está vacía o divide entre cero. */
    fun evaluate(expression: String): BigDecimal? {
        val tokens = tokenRegex.findAll(expression.trimEnd { it in OPERATORS }).map { it.value }.toList()
        if (tokens.isEmpty()) return null

        var total = BigDecimal.ZERO
        var term = tokens[0].toBigDecimalOrNull() ?: return null
        var sign = BigDecimal.ONE
        for (i in 1 until tokens.size step 2) {
            val next = tokens.getOrNull(i + 1)?.toBigDecimalOrNull() ?: return null
            when (tokens[i]) {
                "×" -> term = term.multiply(next)
                "÷" -> {
                    if (next.signum() == 0) return null
                    term = term.divide(next, 10, RoundingMode.HALF_UP)
                }
                else -> {
                    total += term.multiply(sign)
                    sign = if (tokens[i] == "−") BigDecimal.ONE.negate() else BigDecimal.ONE
                    term = next
                }
            }
        }
        return (total + term.multiply(sign)).setScale(MAX_DECIMALS, RoundingMode.HALF_UP)
    }

    /** Resultado listo para seguir operando (sin ceros sobrantes); vacío si no es positivo. */
    fun resolve(expression: String): String {
        val result = evaluate(expression) ?: return expression
        return if (result.signum() > 0) result.stripTrailingZeros().toPlainString() else ""
    }

    /** Agrega separadores de miles a cada número para mostrarla. */
    fun display(expression: String): String =
        Regex("[0-9]+(\\.[0-9]*)?").replace(expression) { match ->
            val integer = match.value.substringBefore('.')
            val grouped = integer.reversed().chunked(3).joinToString(",").reversed()
            grouped + match.value.removePrefix(integer)
        }
}
