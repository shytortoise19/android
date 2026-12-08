package com.zenflow.app.core.util

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Timezone-safe local date helpers, replacing the mixed UTC/local date logic from the web app.
 */
object DateUtils {
    private val ISO_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val DISPLAY_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)
    private val SHORT_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d", Locale.US)

    fun todayIso(): String = LocalDate.now().format(ISO_FORMATTER)

    fun yesterdayIso(fromIso: String = todayIso()): String =
        parseIso(fromIso).minusDays(1).format(ISO_FORMATTER)

    fun parseIso(isoDate: String): LocalDate =
        runCatching { LocalDate.parse(isoDate, ISO_FORMATTER) }.getOrElse { LocalDate.now() }

    fun formatDisplayDate(isoDate: String): String =
        parseIso(isoDate).format(DISPLAY_FORMATTER)

    fun formatShortDate(isoDate: String): String =
        parseIso(isoDate).format(SHORT_FORMATTER)

    fun lastNDaysIso(days: Int, endIso: String = todayIso()): List<String> {
        val end = parseIso(endIso)
        return (days - 1 downTo 0).map { offset ->
            end.minusDays(offset.toLong()).format(ISO_FORMATTER)
        }
    }

    fun weekdayInitial(isoDate: String): String {
        val day = parseIso(isoDate).dayOfWeek
        return day.name.take(1)
    }

    fun timeOfDayGreeting(userName: String = ""): String {
        val hour = LocalTime.now().hour
        val period = when {
            hour < 12 -> "morning"
            hour < 17 -> "afternoon"
            else -> "evening"
        }
        val cleanName = userName.trim()
        return if (cleanName.isNotEmpty()) "Good $period, $cleanName!" else "Good $period!"
    }
}
