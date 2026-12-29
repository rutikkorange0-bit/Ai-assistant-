package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Centralized India Standard Time (Asia/Kolkata, UTC+5:30) formatting and
 * day-boundary helpers so every timestamp, header clock, date chip, and AI
 * greeting matches live India time regardless of device or emulator timezone.
 */
object IndiaTime {
    val IST_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")
    private val LOCALE_IN = Locale("en", "IN")

    fun formatClockIst(timestampMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("h:mm a", LOCALE_IN).apply {
            timeZone = IST_ZONE
        }
        return fmt.format(Date(timestampMs)).uppercase(Locale.US)
    }

    fun formatClockWithTagIst(timestampMs: Long = System.currentTimeMillis()): String =
        "${formatClockIst(timestampMs)} IST"

    fun formatDayMonthIst(timestampMs: Long): String {
        val fmt = SimpleDateFormat("d/M", LOCALE_IN).apply {
            timeZone = IST_ZONE
        }
        return fmt.format(Date(timestampMs))
    }

    fun dayPartIst(timestampMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(IST_ZONE).apply { timeInMillis = timestampMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Subah (Morning in India)"
            in 12..16 -> "Dopahar (Afternoon in India)"
            in 17..20 -> "Shaam (Evening in India)"
            in 21..23 -> "Raat (Night in India)"
            else -> "Late night (Aadhi raat in India)"
        }
    }

    fun formatAiTimeContextIst(timestampMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("EEEE, d MMM yyyy, h:mm a", LOCALE_IN).apply {
            timeZone = IST_ZONE
        }
        val formatted = fmt.format(Date(timestampMs)).uppercase(Locale.US)
        return "$formatted IST — ${dayPartIst(timestampMs)}"
    }

    fun isSameIstDay(t1: Long, t2: Long): Boolean {
        val c1 = Calendar.getInstance(IST_ZONE).apply { timeInMillis = t1 }
        val c2 = Calendar.getInstance(IST_ZONE).apply { timeInMillis = t2 }
        return c1.get(Calendar.ERA) == c2.get(Calendar.ERA) &&
            c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }

    fun formatDateSeparatorIst(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (isSameIstDay(timestampMs, nowMs)) return "Aaj"
        val yesterday = Calendar.getInstance(IST_ZONE).apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis
        if (isSameIstDay(timestampMs, yesterday)) return "Kal"

        val fmt = SimpleDateFormat("d MMM yyyy", LOCALE_IN).apply {
            timeZone = IST_ZONE
        }
        return fmt.format(Date(timestampMs))
    }
}
