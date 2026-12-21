package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Formatters {
    private val wireDateFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
        }

    private val displayDateFormat: SimpleDateFormat
        get() = SimpleDateFormat("d MMMM yyyy", Locale("ar"))

    private val amountFormat: DecimalFormat
        get() = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))

    fun todayIso(): String = wireDateFormat.format(Date())

    fun currentMonthPrefix(): String = todayIso().take(7)

    fun millisToIso(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(millis))
    }

    fun isoToMillis(iso: String): Long? {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            fmt.parse(iso)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun formatDisplayDate(iso: String): String {
        return try {
            val parsed = wireDateFormat.parse(iso)
            if (parsed != null) displayDateFormat.format(parsed) else iso
        } catch (_: Exception) {
            iso
        }
    }

    fun formatAmount(amount: Double): String = amountFormat.format(amount)

    fun isValidIsoDate(iso: String): Boolean {
        return Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(iso) && isoToMillis(iso) != null
    }
}
