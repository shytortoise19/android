package com.zenflow.app.domain.study

import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.entity.StudySessionEntity
import com.zenflow.app.data.local.entity.StudyTopicEntity
import com.zenflow.app.domain.analytics.AnalyticsCalculator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class HeatmapMode { MONTHLY, YEARLY }

data class HeatmapCell(
    val dateIso: String,
    val totalMinutes: Int,
    val intensityLevel: Int // 0..4
)

data class StudySessionItemUi(
    val session: StudySessionEntity,
    val topicName: String
)

data class StudyDateDetail(
    val dateIso: String,
    val formattedDate: String,
    val totalMinutes: Int,
    val sessionCount: Int,
    val topicsStudied: List<String>,
    val sessions: List<StudySessionItemUi>
)

data class HeatmapGridData(
    val periodLabel: String,
    val weeks: List<List<HeatmapCell?>> // each column has 7 rows (Mon..Sun)
)

/**
 * Pure Kotlin calculator for activity-based study metrics and calendar heatmaps.
 */
object StudyActivityCalculator {

    private val ISO = DateTimeFormatter.ISO_LOCAL_DATE

    fun intensityLevel(minutes: Int): Int = when {
        minutes <= 0 -> 0
        minutes <= 30 -> 1
        minutes <= 60 -> 2
        minutes <= 120 -> 3
        else -> 4
    }

    fun formatDuration(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun calculateStudyStreak(
        sessions: List<StudySessionEntity>,
        todayIso: String = DateUtils.todayIso()
    ): Int {
        val dates = sessions.filter { it.durationMinutes > 0 }.map { it.dateIso }.toSet()
        return AnalyticsCalculator.calculateCurrentStreak(dates, todayIso)
    }

    fun buildMonthlyHeatmap(
        yearMonth: YearMonth,
        sessions: List<StudySessionEntity>
    ): HeatmapGridData {
        val minutesByDate = sessions.groupBy { it.dateIso }
            .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }

        val firstDay = yearMonth.atDay(1)
        val lastDay = yearMonth.atEndOfMonth()
        val leadingBlanks = (firstDay.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7

        val flatCells = mutableListOf<HeatmapCell?>()
        repeat(leadingBlanks) { flatCells.add(null) }

        var cursor = firstDay
        while (!cursor.isAfter(lastDay)) {
            val iso = cursor.format(ISO)
            val mins = minutesByDate[iso] ?: 0
            flatCells.add(HeatmapCell(iso, mins, intensityLevel(mins)))
            cursor = cursor.plusDays(1)
        }
        while (flatCells.size % 7 != 0) {
            flatCells.add(null)
        }

        val label = "${yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${yearMonth.year}"
        return HeatmapGridData(periodLabel = label, weeks = flatCells.chunked(7))
    }

    fun buildYearlyHeatmap(
        year: Int,
        sessions: List<StudySessionEntity>
    ): HeatmapGridData {
        val minutesByDate = sessions.groupBy { it.dateIso }
            .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }

        val firstDay = LocalDate.of(year, 1, 1)
        val lastDay = LocalDate.of(year, 12, 31)
        val leadingBlanks = (firstDay.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7

        val flatCells = mutableListOf<HeatmapCell?>()
        repeat(leadingBlanks) { flatCells.add(null) }

        var cursor = firstDay
        while (!cursor.isAfter(lastDay)) {
            val iso = cursor.format(ISO)
            val mins = minutesByDate[iso] ?: 0
            flatCells.add(HeatmapCell(iso, mins, intensityLevel(mins)))
            cursor = cursor.plusDays(1)
        }
        while (flatCells.size % 7 != 0) {
            flatCells.add(null)
        }

        return HeatmapGridData(periodLabel = year.toString(), weeks = flatCells.chunked(7))
    }

    fun buildDateDetail(
        dateIso: String,
        sessions: List<StudySessionEntity>,
        topicsById: Map<String, StudyTopicEntity>
    ): StudyDateDetail {
        val daySessions = sessions.filter { it.dateIso == dateIso }
            .sortedByDescending { it.createdAtMillis }
        val items = daySessions.map { s ->
            StudySessionItemUi(
                session = s,
                topicName = topicsById[s.topicId]?.topic ?: "Unknown Topic"
            )
        }
        return StudyDateDetail(
            dateIso = dateIso,
            formattedDate = DateUtils.formatDisplayDate(dateIso),
            totalMinutes = daySessions.sumOf { it.durationMinutes },
            sessionCount = daySessions.size,
            topicsStudied = items.map { it.topicName }.distinct(),
            sessions = items
        )
    }
}
