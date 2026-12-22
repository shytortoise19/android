package com.zenflow.app.core.util

import java.time.LocalDate
import java.time.LocalTime

internal fun validDeadline(value: String): Boolean =
    value.isBlank() || (value.length == 10 && runCatching { LocalDate.parse(value) }.isSuccess)

internal fun validTimeBlock(start: String, end: String): Boolean =
    runCatching { LocalTime.parse(start).isBefore(LocalTime.parse(end)) }.getOrDefault(false)
