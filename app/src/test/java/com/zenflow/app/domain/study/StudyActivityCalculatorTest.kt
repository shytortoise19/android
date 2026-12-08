package com.zenflow.app.domain.study

import com.zenflow.app.data.local.entity.StudySessionEntity
import com.zenflow.app.data.local.entity.StudyTopicEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class StudyActivityCalculatorTest {

    @Test
    fun `intensityLevel maps minutes to expected 0-4 scale`() {
        assertEquals(0, StudyActivityCalculator.intensityLevel(0))
        assertEquals(1, StudyActivityCalculator.intensityLevel(15))
        assertEquals(1, StudyActivityCalculator.intensityLevel(30))
        assertEquals(2, StudyActivityCalculator.intensityLevel(45))
        assertEquals(2, StudyActivityCalculator.intensityLevel(60))
        assertEquals(3, StudyActivityCalculator.intensityLevel(90))
        assertEquals(3, StudyActivityCalculator.intensityLevel(120))
        assertEquals(4, StudyActivityCalculator.intensityLevel(150))
    }

    @Test
    fun `formatDuration formats minutes and hours cleanly`() {
        assertEquals("0m", StudyActivityCalculator.formatDuration(0))
        assertEquals("45m", StudyActivityCalculator.formatDuration(45))
        assertEquals("1h 30m", StudyActivityCalculator.formatDuration(90))
        assertEquals("2h", StudyActivityCalculator.formatDuration(120))
    }

    @Test
    fun `monthly heatmap and date detail aggregate session minutes accurately`() {
        val topics = mapOf(
            "t1" to StudyTopicEntity("t1", "Kotlin Coroutines", "Android", "in_progress", "", "2026-11-15", "2026-11-01")
        )
        val sessions = listOf(
            StudySessionEntity("s1", "t1", "2026-11-15", "09:00", 40, "Flows", "Reviewed StateFlow"),
            StudySessionEntity("s2", "t1", "2026-11-15", "14:00", 35, "Channels", "Practiced fan-out")
        )

        val grid = StudyActivityCalculator.buildMonthlyHeatmap(YearMonth.of(2026, 11), sessions)
        val nov15 = grid.weeks.flatten().filterNotNull().first { it.dateIso == "2026-11-15" }
        assertEquals(75, nov15.totalMinutes)
        assertEquals(3, nov15.intensityLevel)

        val detail = StudyActivityCalculator.buildDateDetail("2026-11-15", sessions, topics)
        assertEquals(75, detail.totalMinutes)
        assertEquals(2, detail.sessionCount)
        assertEquals(listOf("Kotlin Coroutines"), detail.topicsStudied)
    }
}
