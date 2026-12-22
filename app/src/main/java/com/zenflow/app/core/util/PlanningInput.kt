package com.zenflow.app.core.util

import java.time.LocalDate
import java.time.LocalTime

internal fun validDeadline(value: String): Boolean =
    value.isBlank() || (value.length == 10 && runCatching { LocalDate.parse(value) }.isSuccess)

internal fun validTimeBlock(start: String, end: String): Boolean =
    runCatching { LocalTime.parse(start).isBefore(LocalTime.parse(end)) }.getOrDefault(false)

// Wrap the window around midnight for both early and late bedtimes.
internal fun inJournalWindow(nowMinutes: Int, bedtimeMinutes: Int): Boolean {
    val sinceStart = Math.floorMod(nowMinutes - bedtimeMinutes + 180, 1440)
    return sinceStart < 240
}
