package com.zenflow.app.domain.analytics

import com.zenflow.app.core.util.dueOn
import com.zenflow.app.core.util.streaks
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.HabitCompletionEntity
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.JournalEntryEntity
import com.zenflow.app.data.local.entity.PomodoroSessionEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

data class HabitAnalyticsRow(
    val habit: HabitEntity,
    val completedDates: Set<String>,
    val periodCompletions: Int,
    val periodPct: Int,
    val currentStreak: Int,
    val longestStreak: Int
)

data class DailyMetricPoint(
    val dateIso: String,
    val shortLabel: String,
    val value: Float,
    val count: Int = 0,
    val total: Int = 0
)

data class AnalyticsSummary(
    val rangeDays: Int,
    val periodDays: List<String>,
    val habitRows: List<HabitAnalyticsRow>,
    val overallHabitPct: Int,
    val bestStreak: Int,
    val moodPoints: List<DailyMetricPoint>,
    val averageMood: Float?,
    val goalPoints: List<DailyMetricPoint>,
    val avgGoalPct: Int,
    val mostProductiveDay: DailyMetricPoint?,
    val focusPoints: List<DailyMetricPoint>,
    val totalFocusMinutes: Int,
    val totalFocusSessions: Int
)

/**
 * Pure Kotlin analytics calculator shared by Dashboard, Habits, and Analytics screens.
 */
object AnalyticsCalculator {

    fun calculateCurrentStreak(
        completedDates: Set<String>,
        todayIso: String = DateUtils.todayIso()
    ): Int {
        if (completedDates.isEmpty()) return 0
        val today = DateUtils.parseIso(todayIso)
        // If today is not yet completed, start checking from yesterday so active streaks don't vanish mid-day.
        var cursor = if (completedDates.contains(todayIso)) today else today.minusDays(1)
        var streak = 0
        while (streak < 36500 && completedDates.contains(cursor.format(DateTimeFormatter.ISO_LOCAL_DATE))) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun calculateLongestStreak(completedDates: Set<String>): Int {
        if (completedDates.isEmpty()) return 0
        val sortedDays = completedDates.mapNotNull {
            runCatching { LocalDate.parse(it, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        }.distinct().sorted()
        if (sortedDays.isEmpty()) return 0

        var best = 1
        var current = 1
        for (i in 1 until sortedDays.size) {
            if (sortedDays[i - 1].plusDays(1) == sortedDays[i]) {
                current++
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }

    fun computeAnalytics(
        rangeDays: Int,
        habits: List<HabitEntity>,
        habitCompletions: List<HabitCompletionEntity>,
        goals: List<DailyGoalEntity>,
        journalEntries: List<JournalEntryEntity>,
        pomodoroSessions: List<PomodoroSessionEntity>,
        todayIso: String = DateUtils.todayIso()
    ): AnalyticsSummary {
        val periodDays = DateUtils.lastNDaysIso(rangeDays, todayIso)
        val periodSet = periodDays.toSet()
        val completionsByHabit = habitCompletions.groupBy { it.habitId }
            .mapValues { (_, list) -> list.map { it.dateIso }.toSet() }

        val habitRows = habits.map { habit ->
            val dates = completionsByHabit[habit.id].orEmpty()
            val scheduled = periodDays.filter { habit.dueOn(java.time.LocalDate.parse(it)) }
            val inPeriod = scheduled.count { it in dates }
            val pct = if (scheduled.isEmpty()) 0 else (100f * inPeriod / scheduled.size).roundToInt()
            val streaks = habit.streaks(dates, java.time.LocalDate.parse(todayIso))
            HabitAnalyticsRow(
                habit = habit,
                completedDates = dates,
                periodCompletions = inPeriod,
                periodPct = pct,
                currentStreak = streaks.first,
                longestStreak = streaks.second
            )
        }

        val totalHabitPossible = habits.sumOf { h -> periodDays.count { h.dueOn(java.time.LocalDate.parse(it)) } }
        val totalHabitDone = habitRows.sumOf { it.periodCompletions }
        val overallHabitPct = if (totalHabitPossible > 0) {
            ((totalHabitDone.toFloat() / totalHabitPossible) * 100f).roundToInt()
        } else 0
        val bestStreak = habitRows.maxOfOrNull { it.longestStreak } ?: 0

        val journalByDay = journalEntries.filter { it.dateIso in periodSet }.groupBy { it.dateIso }
        val moodPoints = periodDays.map { day ->
            val dayEntries = journalByDay[day].orEmpty()
            val avg = if (dayEntries.isNotEmpty()) {
                dayEntries.map { it.mood.coerceIn(1, 5) }.average().toFloat()
            } else 0f
            DailyMetricPoint(
                dateIso = day,
                shortLabel = DateUtils.formatShortDate(day),
                value = avg,
                count = dayEntries.size
            )
        }
        val allPeriodMoods = journalEntries.filter { it.dateIso in periodSet }.map { it.mood.coerceIn(1, 5) }
        val averageMood = if (allPeriodMoods.isNotEmpty()) {
            ((allPeriodMoods.average() * 10.0).roundToInt() / 10.0f)
        } else null

        val goalsByDay = goals.filter { it.dateIso in periodSet }.groupBy { it.dateIso }
        val goalPoints = periodDays.map { day ->
            val dayGoals = goalsByDay[day].orEmpty()
            val completed = dayGoals.count { it.completed }
            val pct = if (dayGoals.isNotEmpty()) ((completed.toFloat() / dayGoals.size) * 100f).roundToInt().toFloat() else 0f
            DailyMetricPoint(
                dateIso = day,
                shortLabel = DateUtils.formatShortDate(day),
                value = pct,
                count = completed,
                total = dayGoals.size
            )
        }
        val periodGoals = goals.filter { it.dateIso in periodSet }
        val avgGoalPct = if (periodGoals.isNotEmpty()) {
            ((periodGoals.count { it.completed }.toFloat() / periodGoals.size) * 100f).roundToInt()
        } else 0
        val mostProductiveDay = goalPoints.filter { it.count > 0 }.maxByOrNull { it.count }

        val sessionsByDay = pomodoroSessions.filter { it.dateIso in periodSet }.groupBy { it.dateIso }
        val focusPoints = periodDays.map { day ->
            val daySessions = sessionsByDay[day].orEmpty()
            val mins = daySessions.sumOf { it.durationMinutes }
            DailyMetricPoint(
                dateIso = day,
                shortLabel = DateUtils.formatShortDate(day),
                value = daySessions.size.toFloat(),
                count = mins,
                total = daySessions.size
            )
        }
        val periodSessions = pomodoroSessions.filter { it.dateIso in periodSet }
        val totalFocusMinutes = periodSessions.sumOf { it.durationMinutes }

        return AnalyticsSummary(
            rangeDays = rangeDays,
            periodDays = periodDays,
            habitRows = habitRows,
            overallHabitPct = overallHabitPct,
            bestStreak = bestStreak,
            moodPoints = moodPoints,
            averageMood = averageMood,
            goalPoints = goalPoints,
            avgGoalPct = avgGoalPct,
            mostProductiveDay = mostProductiveDay,
            focusPoints = focusPoints,
            totalFocusMinutes = totalFocusMinutes,
            totalFocusSessions = periodSessions.size
        )
    }
}
