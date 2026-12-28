package com.zenflow.app.core.util

const val CHECK = "check"
const val AMOUNT = "amount"
const val TIMER = "timer"

fun validTracking(mode: String, unit: String, target: Double): Boolean = when (mode) {
    CHECK -> unit.isEmpty() && target == 0.0
    AMOUNT -> unit.isNotBlank() && unit.length <= 16 && target.isFinite() && target in 0.0..999999.0
    TIMER -> unit == "min" && target in (1.0 / 60)..1440.0
    else -> false
}

fun parseAmount(text: String) = text.trim().replace(',', '.').toDoubleOrNull()
    ?.takeIf { it.isFinite() && it in 0.001..999999.0 }

fun Double.displayAmount(): String = java.math.BigDecimal.valueOf(this)
    .setScale(3, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

fun remainingHabitTime(end: Long, duration: Long, paused: Long?, now: Long) =
    (paused ?: (end - now)).coerceIn(0L, duration)
