package com.zenflow.app.core.util

import com.zenflow.app.data.repository.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class HabitMeasureTest {
    @Test fun acceptsVariableAmountsAndDecimalComma() {
        assertEquals("5", parseAmount("5")!!.displayAmount())
        assertEquals("7.25", parseAmount("7,25")!!.displayAmount())
        assertEquals("10", parseAmount("10.0")!!.displayAmount())
        listOf("", "-2", "NaN", "Infinity", "0", "1000000").forEach { assertNull(parseAmount(it)) }
    }

    @Test fun checkOffAndTrackingHaveSeparateRules() {
        assertTrue(validTracking(CHECK, "", 0.0))
        assertTrue(validTracking(AMOUNT, "pages", 0.0))
        assertFalse(validTracking(AMOUNT, "", 10.0))
        assertTrue(validTracking(TIMER, "min", 10.0))
        assertFalse(validTracking(TIMER, "km", 10.0))
        assertFalse(validTracking(TIMER, "min", 0.0))
    }

    @Test fun countdownSurvivesPauseAndReopen() {
        assertEquals(420000L, remainingHabitTime(600000, 600000, null, 180000))
        assertEquals(420000L, remainingHabitTime(600000, 600000, 420000, 700000))
        assertEquals(0L, remainingHabitTime(600000, 600000, null, 700000))
    }

    @Test fun keepsActualValuesAndUnitsPerDate() {
        val logs = mapOf("2026-01-01" to MeasurementDto(5.0,"km"),
            "2026-01-02" to MeasurementDto(10.0,"km"), "2026-01-03" to MeasurementDto(7.0,"km"))
        val habit = HabitBackupDto("run", "Run", tracking = AMOUNT, target = 10.0,
            unit = "km", completions = logs.keys.toList(), measurements = logs)
        val json = BackupFormat.json
        val backup = ZenFlowBackupDto(11, habits = listOf(habit))
        assertEquals(backup, BackupFormat.validate(json.encodeToString(backup)))
        for (bad in listOf(habit.copy(completions = emptyList()), habit.copy(target = -1.0),
            habit.copy(measurements = mapOf("2026-01-02" to MeasurementDto(-1.0, "km"))))) {
            assertTrue(runCatching { BackupFormat.validate(json.encodeToString(backup.copy(habits = listOf(bad)))) }.isFailure)
        }
    }
}
