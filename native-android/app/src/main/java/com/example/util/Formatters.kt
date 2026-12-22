package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val inrLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

    fun formatInr(amount: Double, showDecimals: Boolean = false): String {
        val nf = NumberFormat.getCurrencyInstance(inrLocale).apply {
            minimumFractionDigits = if (showDecimals) 2 else 0
            maximumFractionDigits = if (showDecimals) 2 else if (abs(amount - amount.toLong()) > 0.005) 2 else 0
        }
        return nf.format(amount).replace("INR", "₹")
    }

    fun formatCompactInr(amount: Double): String {
        val absAmt = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absAmt >= 10_000_000 -> "${sign}₹${"%.1f".format(Locale.US, absAmt / 10_000_000)}Cr"
            absAmt >= 100_000 -> "${sign}₹${"%.1f".format(Locale.US, absAmt / 100_000)}L"
            absAmt >= 1_000 -> "${sign}₹${"%.1f".format(Locale.US, absAmt / 1_000)}k"
            else -> "${sign}₹${"%.0f".format(Locale.US, absAmt)}"
        }
    }

    fun formatDateTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
        return sdf.format(Date(timestamp))
    }

    fun formatShortDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yy", Locale.US)
        return sdf.format(Date(timestamp))
    }

    fun formatDayHeader(timestamp: Long): String {
        val nowCal = Calendar.getInstance()
        val txCal = Calendar.getInstance().apply { timeInMillis = timestamp }
        return when {
            isSameDay(nowCal, txCal) -> "Today"
            isYesterday(nowCal, txCal) -> "Yesterday"
            nowCal.get(Calendar.YEAR) == txCal.get(Calendar.YEAR) ->
                SimpleDateFormat("EEE, dd MMM", Locale.US).format(Date(timestamp))
            else -> SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(timestamp))
        }
    }

    fun currentMonthKey(timestamp: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM", Locale.US).format(Date(timestamp))
    }

    fun monthLabel(timestamp: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(timestamp))
    }

    fun formatMonthKeyLabel(monthKey: String): String {
        return runCatching {
            val sdfIn = SimpleDateFormat("yyyy-MM", Locale.US)
            val sdfOut = SimpleDateFormat("MMMM yyyy", Locale.US)
            sdfOut.format(sdfIn.parse(monthKey) ?: return monthKey)
        }.getOrDefault(monthKey)
    }

    fun startOfMonth(timestamp: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfMonth(timestamp: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfMonth(timestamp)
            add(Calendar.MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return cal.timeInMillis
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    private fun isYesterday(now: Calendar, target: Calendar): Boolean {
        val yest = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        return isSameDay(yest, target)
    }
}
