package com.zenflow.app.domain.analytics

import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.HabitCompletionEntity
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.JournalEntryEntity
import com.zenflow.app.data.local.entity.PomodoroSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class AnalyticsCalculatorTest {

    @Test
    fun `current streak counts consecutive days including yesterday grace`() {
        val dates = setOf("2026-11-28", "2026-11-29")
        // Today is 2026-11-30 and not yet checked off; streak should still be 2.
        assertEquals(2, AnalyticsCalculator.calculateCurrentStreak(dates, "2026-11-30"))
    }

    @Test
    fun `longest streak finds max consecutive run`() {
        val dates = setOf("2026-11-01", "2026-11-02", "2026-11-05", "2026-11-06", "2026-11-07")
        assertEquals(3, AnalyticsCalculator.calculateLongestStreak(dates))
    }

    @Test
    fun `computeAnalytics aggregates mood, goals, habits, and focus`() {
        val habits = listOf(HabitEntity("h1", "Read", "📚", "#8FAE8B", "2026-11-01"))
        val completions = listOf(
            HabitCompletionEntity("h1", "2026-11-29"),
            HabitCompletionEntity("h1", "2026-11-30")
        )
        val goals = listOf(
            DailyGoalEntity("g1", "2026-11-30", "Ship app", "high", completed = true),
            DailyGoalEntity("g2", "2026-11-30", "Walk", "low", completed = false)
        )
        val journal = listOf(
            JournalEntryEntity("j1", "2026-11-30", mood = 5, content = "Great", gratitude = "Coffee")
        )
        val pomodoro = listOf(
            PomodoroSessionEntity("p1", "2026-11-30", durationMinutes = 25, label = "Code", completedAtLabel = "10:00 AM")
        )

        val summary = AnalyticsCalculator.computeAnalytics(
            rangeDays = 7,
            habits = habits,
            habitCompletions = completions,
            goals = goals,
            journalEntries = journal,
            pomodoroSessions = pomodoro,
            todayIso = "2026-11-30"
        )

        assertEquals(2, summary.bestStreak)
        assertEquals(5.0f, summary.averageMood)
        assertEquals(50, summary.avgGoalPct)
        assertEquals(25, summary.totalFocusMinutes)
        assertEquals(1, summary.totalFocusSessions)
    }
}
