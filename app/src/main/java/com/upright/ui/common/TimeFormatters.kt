package com.upright.ui.common

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TimeFormatters {

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        val hour24 = normalized / 60
        val minute = normalized % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, amPm)
    }

    fun formatTimestampTime(timestampMillis: Long): String {
        return DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault())
            .format(Date(timestampMillis))
    }

    fun formatTimestampDateTime(timestampMillis: Long): String {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
            .format(Date(timestampMillis))
    }

    fun dayKeyFor(timestampMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return year * 10_000 + month * 100 + day
    }

    fun dayRangeFor(dayKey: Int): Pair<Long, Long> {
        val year = dayKey / 10_000
        val month = ((dayKey / 100) % 100) - 1
        val day = dayKey % 100
        val start = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return start to (start + 86_400_000L)
    }

    fun formatShortDayLabel(dayKey: Int): String {
        val (start, _) = dayRangeFor(dayKey)
        return SimpleDateFormat("EEE", Locale.getDefault()).format(Date(start))
    }

    fun formatDayHeaderLabel(dayKey: Int): String {
        if (dayKey == dayKeyFor()) return "Today"
        val (start, _) = dayRangeFor(dayKey)
        return SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(start))
    }

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
