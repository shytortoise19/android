package com.zenflow.app.core.util

import com.zenflow.app.data.local.entity.HabitEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

fun HabitEntity.dueOn(date: LocalDate): Boolean {
    if (isArchived || date.toString() < createdAt.take(10)) return false
    val values = schedule.substringAfter(':')
    return when (schedule.substringBefore(':')) {
        "weekly" -> date.dayOfWeek.value.toString() in values.split(',')
        "monthly" -> date.dayOfMonth == minOf(values.toIntOrNull() ?: 1, date.lengthOfMonth())
        else -> true
    }
}

fun HabitEntity.nextDue(from: LocalDate): LocalDate? =
    (0L..31L).asSequence().map { from.plusDays(it) }.firstOrNull { dueOn(it) }

fun HabitEntity.nextAlert(now: ZonedDateTime): ZonedDateTime? {
    val time = reminderTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: return null
    val first = now.toLocalDate().let { if (now.toLocalTime() < time) it else it.plusDays(1) }
    return nextDue(first)?.atTime(time)?.atZone(now.zone)
}

fun HabitEntity.tags() = routineTags.split('|').map { it.trim() }.filter { it.isNotEmpty() }
    .distinctBy { it.lowercase() }

// Streaks count consecutive scheduled check-ins. Today is allowed to remain pending.
fun HabitEntity.streaks(dates: Set<String>, today: LocalDate): Pair<Int, Int> {
    var current = 0
    var best = 0
    var previous: LocalDate? = null
    for (iso in dates.sorted()) {
        val date = runCatching { LocalDate.parse(iso) }.getOrNull() ?: continue
        if (date > today || !dueOn(date)) continue
        current = if (previous != null && nextDue(previous.plusDays(1)) == date) current + 1 else 1
        best = maxOf(current, best)
        previous = date
    }
    if (previous?.let { nextDue(it.plusDays(1)) }?.isBefore(today) == true) current = 0
    return current to best
}
