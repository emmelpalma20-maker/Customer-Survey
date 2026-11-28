package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateTimeUtils {
    private const val DATE_PATTERN = "MM-dd-yyyy"
    private val DATE_REGEX = Regex("^(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])-\\d{4}$")

    fun todayFormatted(): String {
        val sdf = SimpleDateFormat(DATE_PATTERN, Locale.US)
        return sdf.format(Date())
    }

    fun formatUtcMillisToDate(utcMillis: Long): String {
        val sdf = SimpleDateFormat(DATE_PATTERN, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(utcMillis))
    }

    fun parseDateToUtcMillis(dateString: String): Long? {
        if (!isValidDateFormat(dateString)) return null
        val sdf = SimpleDateFormat(DATE_PATTERN, Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return runCatching { sdf.parse(dateString)?.time }.getOrNull()
    }

    fun isValidDateFormat(dateString: String): Boolean {
        val trimmed = dateString.trim()
        if (!DATE_REGEX.matches(trimmed)) return false
        val sdf = SimpleDateFormat(DATE_PATTERN, Locale.US).apply {
            isLenient = false
        }
        return runCatching { sdf.parse(trimmed) != null }.getOrDefault(false)
    }

    fun formatTime12Hour(hourOfDay: Int, minute: Int): String {
        val amPm = if (hourOfDay < 12) "AM" else "PM"
        val displayHour = when {
            hourOfDay == 0 -> 12
            hourOfDay > 12 -> hourOfDay - 12
            else -> hourOfDay
        }
        return String.format(Locale.US, "%02d:%02d %s", displayHour, minute, amPm)
    }

    fun parseTime12Hour(timeStr: String): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("hh:mm a", Locale.US)
        val parsed = runCatching { sdf.parse(timeStr.trim()) }.getOrNull()
        if (parsed != null) {
            cal.time = parsed
            return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
        }
        return 8 to 0
    }

    fun formatTimestampShort(millis: Long): String {
        val sdf = SimpleDateFormat("MMM dd, hh:mm a", Locale.US)
        return sdf.format(Date(millis))
    }
}
