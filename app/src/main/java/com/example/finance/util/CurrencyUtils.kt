package com.example.finance.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val symbols = DecimalFormatSymbols(Locale.US).apply { groupingSeparator = ',' }
private val fmtDecimals = DecimalFormat("#,##0.00", symbols)
private val fmtWhole = DecimalFormat("#,##0", symbols)

fun formatMoney(value: Double): String = withCurrencySign(fmtDecimals.format(value))

fun formatMoneyWhole(value: Double): String = withCurrencySign(fmtWhole.format(value))

/** Coloca el signo negativo antes del "$" y lo omite si el importe redondea a cero. */
private fun withCurrencySign(number: String): String {
    val digits = number.removePrefix("-")
    val isNegative = number.startsWith("-") && digits.any { it in '1'..'9' }
    return if (isNegative) "-$$digits" else "$$digits"
}

fun formatCompact(value: Double): String = when {
    value >= 1_000_000 -> "${fmtWhole.format((value / 1_000_000 * 10).toLong() / 10.0)}M"
    value >= 10_000 -> "${fmtWhole.format((value / 1_000).toLong())}K"
    value >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000)
    value == value.toLong().toDouble() -> value.toLong().toString()
    else -> String.format(Locale.US, "%.0f", value)
}
