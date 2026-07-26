package com.screenbuddy.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtil {
    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val weekFormat = SimpleDateFormat("yyyy-'W'ww", Locale.US)

    fun today(): String = dayFormat.format(Date())

    fun format(date: Date): String = dayFormat.format(date)

    /** ISO-ish year-week key (e.g. "2026-W30"), used to dedupe the weekly digest. */
    fun currentWeekKey(): String = weekFormat.format(Date())

    fun startOfDayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** Minutes since midnight for the current local time, e.g. 9:30am -> 570. */
    fun currentMinuteOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /** Dates (yyyy-MM-dd) for the last [days] days including today, oldest first. */
    fun lastNDays(days: Int): List<String> {
        val cal = Calendar.getInstance()
        val result = mutableListOf<String>()
        repeat(days) {
            result.add(0, dayFormat.format(cal.time))
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return result
    }

    fun formatDuration(ms: Long): String {
        val totalMinutes = ms / 60000
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }
}
