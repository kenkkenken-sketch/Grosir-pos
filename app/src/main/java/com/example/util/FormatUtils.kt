package com.example.util

import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object FormatUtils {
    private val indonesiaLocale = Locale.forLanguageTag("id-ID")
    private val currencyFormat: NumberFormat = NumberFormat.getNumberInstance(indonesiaLocale)

    fun formatRupiah(amount: Long): String {
        val prefix = if (amount < 0L) "-Rp " else "Rp "
        val absVal = kotlin.math.abs(amount)
        return "$prefix${currencyFormat.format(absVal)}"
    }

    fun formatNumber(value: Long): String = currencyFormat.format(value)

    fun todayDayKey(date: Date = Date()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    fun currentMonthKey(date: Date = Date()): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(date)

    fun shiftDayKey(dayKey: String, deltaDays: Int): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = sdf.parse(dayKey) ?: Date()
            val cal = Calendar.getInstance().apply {
                time = parsed
                add(Calendar.DAY_OF_YEAR, deltaDays)
            }
            sdf.format(cal.time)
        } catch (_: Exception) {
            todayDayKey()
        }
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
            val parsed = sdf.parse(monthKey) ?: Date()
            val cal = Calendar.getInstance().apply {
                time = parsed
                add(Calendar.MONTH, deltaMonths)
            }
            sdf.format(cal.time)
        } catch (_: Exception) {
            currentMonthKey()
        }
    }

    fun formatDayLabel(dayKey: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dayKey) ?: return dayKey
            SimpleDateFormat("dd MMM yyyy", indonesiaLocale).format(parsed)
        } catch (_: Exception) {
            dayKey
        }
    }

    fun formatMonthLabel(monthKey: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey) ?: return monthKey
            SimpleDateFormat("MMMM yyyy", indonesiaLocale).format(parsed)
        } catch (_: Exception) {
            monthKey
        }
    }

    fun formatReceiptDateTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: Date()
        return SimpleDateFormat("dd/MM/yyyy HH:mm", indonesiaLocale).format(date)
    }

    fun formatTimeOnly(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: Date()
        return SimpleDateFormat("HH:mm", indonesiaLocale).format(date)
    }

    fun generateReceiptNumber(now: Date = Date()): String {
        val datePart = SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(now)
        return "GP-$datePart"
    }
}

suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exception ->
        if (cont.isActive) cont.resumeWithException(exception)
    }
    addOnCanceledListener {
        if (cont.isActive) cont.cancel()
    }
}
