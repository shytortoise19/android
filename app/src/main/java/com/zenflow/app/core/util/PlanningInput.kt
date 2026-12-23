package com.zenflow.app.core.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

internal fun validDeadline(value: String): Boolean =
    value.isBlank() || (value.length == 10 && runCatching { LocalDate.parse(value) }.isSuccess)

internal fun validTimeBlock(start: String, end: String): Boolean =
    runCatching { LocalTime.parse(start).isBefore(LocalTime.parse(end)) }.getOrDefault(false)

internal fun priorityRank(priority: String): Int = when (priority.lowercase()) {
    "high" -> 0
    "medium" -> 1
    "low" -> 2
    else -> 3
}

internal fun validTaskSchedule(schedule: String): Boolean = when {
    schedule == "once" || schedule == "daily" -> true
    schedule.startsWith("monthly:") -> schedule.substringAfter(':').toIntOrNull() in 1..31
    schedule.startsWith("weekly:") -> {
        val parts = schedule.substringAfter(':').split(',')
        parts.isNotEmpty() && parts.all { it.toIntOrNull() in 1..7 }
    }
    else -> false
}

internal fun taskDueOn(schedule: String, date: LocalDate): Boolean = when {
    schedule == "daily" -> true
    schedule.startsWith("weekly:") -> date.dayOfWeek.value.toString() in schedule.substringAfter(':').split(',')
    schedule.startsWith("monthly:") -> {
        val day = schedule.substringAfter(':').toIntOrNull() ?: return false
        date.dayOfMonth == day.coerceAtMost(date.lengthOfMonth())
    }
    else -> false
}

internal fun formatTaskSchedule(schedule: String): String = when {
    schedule == "daily" -> "Daily"
    schedule.startsWith("weekly:") -> {
        val keys = schedule.substringAfter(':').split(',').toSet()
        DayOfWeek.values().filter { it.value.toString() in keys }
            .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
            .ifBlank { "Weekly" }
    }
    schedule.startsWith("monthly:") -> "Monthly · ${schedule.substringAfter(':')}"
    else -> ""
}

// Wrap the window around midnight for both early and late bedtimes.
internal fun inJournalWindow(nowMinutes: Int, bedtimeMinutes: Int): Boolean {
    val sinceStart = Math.floorMod(nowMinutes - bedtimeMinutes + 180, 1440)
    return sinceStart < 240
}
