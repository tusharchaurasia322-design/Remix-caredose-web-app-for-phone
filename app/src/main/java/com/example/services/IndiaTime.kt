package com.example.services

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Canonical India Standard Time (Asia/Kolkata, UTC+05:30) helpers so medicine scheduling,
 * day boundaries, and displayed dose times always match IST regardless of emulator/host timezone.
 */
object IndiaTime {
    val timeZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    fun calendar(nowMs: Long = System.currentTimeMillis()): Calendar =
        Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }

    fun format(
        pattern: String,
        timestampMs: Long = System.currentTimeMillis(),
        locale: Locale = Locale.US
    ): String = SimpleDateFormat(pattern, locale).apply {
        timeZone = this@IndiaTime.timeZone
    }.format(Date(timestampMs))

    fun dateKey(timestampMs: Long = System.currentTimeMillis()): String =
        format("yyyy-MM-dd", timestampMs, Locale.US)

    fun formatHHmm(timestampMs: Long = System.currentTimeMillis()): String =
        format("HH:mm", timestampMs, Locale.US)

    fun format12Hour(timestampMs: Long = System.currentTimeMillis()): String =
        format("h:mm a", timestampMs, Locale.US)

    fun format12HourPadded(timestampMs: Long = System.currentTimeMillis()): String =
        format("hh:mm a", timestampMs, Locale.US)

    fun format12HourWithSeconds(timestampMs: Long = System.currentTimeMillis()): String =
        format("hh:mm:ss a", timestampMs, Locale.US)

    fun dayBounds(timestampMs: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val cal = calendar(timestampMs).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val endOfDay = cal.timeInMillis
        return startOfDay to endOfDay
    }
}
