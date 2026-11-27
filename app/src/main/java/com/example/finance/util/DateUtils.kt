package com.example.finance.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun monthStartMillis(month: Int, year: Int): Long {
    val cal = Calendar.getInstance()
    cal.set(year, month - 1, 1, 0, 0, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

fun monthEndMillis(month: Int, year: Int): Long {
    val cal = Calendar.getInstance()
    cal.set(year, month - 1, 1, 23, 59, 59)
    cal.set(Calendar.MILLISECOND, 999)
    cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    return cal.timeInMillis
}

fun currentMonth(): Int = Calendar.getInstance().get(Calendar.MONTH) + 1
fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

fun Long.toFormattedDate(): String =
    SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(this))

fun monthName(month: Int): String {
    val cal = Calendar.getInstance()
    cal.set(Calendar.MONTH, month - 1)
    return SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.time)
}
