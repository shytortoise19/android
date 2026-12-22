package com.zenflow.app.core.util

import com.zenflow.app.data.local.entity.HabitEntity
import java.time.LocalDate
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class HabitScheduleTest {
    private val habit = HabitEntity("1", "Read", "📚", "#ffffff", "2024-01-01")
    @Test fun legacyDaily() {
        assertTrue(habit.dueOn(LocalDate.parse("2024-01-02")))
        assertFalse(habit.dueOn(LocalDate.parse("2023-12-31")))
        assertNull(habit.nextAlert(ZonedDateTime.now()))
    }
    @Test fun weekdaysAndStreak() {
        val weekly = habit.copy(schedule = "weekly:1,3")
        val dates = setOf("2024-01-01", "2024-01-03")
        assertFalse(weekly.dueOn(LocalDate.parse("2024-01-02")))
        assertEquals(2 to 2, weekly.streaks(dates, LocalDate.parse("2024-01-08")))
        assertEquals(0 to 2, weekly.streaks(dates, LocalDate.parse("2024-01-09")))
    }
    @Test fun monthEnds() {
        val monthly = habit.copy(schedule = "monthly:31")
        assertTrue(monthly.dueOn(LocalDate.parse("2024-02-29")))
        assertTrue(monthly.dueOn(LocalDate.parse("2025-02-28")))
        assertFalse(monthly.dueOn(LocalDate.parse("2025-03-30")))
    }
    @Test fun nextReminder() {
        val weekly = habit.copy(schedule = "weekly:1", reminderTime = "09:00")
        val monday = ZonedDateTime.parse("2024-01-01T09:00:00Z")
        assertEquals(monday, weekly.nextAlert(monday.minusMinutes(1)))
        assertEquals(monday.plusWeeks(1), weekly.nextAlert(monday))
        assertNull(weekly.copy(isArchived = true).nextAlert(monday))
    }
    @Test fun tagsIgnoreCaseAndBlanks() {
        assertEquals(listOf("Morning", "Gym"), habit.copy(routineTags = "Morning||Gym|morning").tags())
    }
}
