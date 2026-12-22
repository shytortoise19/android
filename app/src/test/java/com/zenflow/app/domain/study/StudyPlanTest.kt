package com.zenflow.app.domain.study

import com.zenflow.app.data.local.entity.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class StudyPlanTest {
    private val start = LocalDate.parse("2026-01-05")
    private val physics = StudyTopicEntity("p","Gravity","Physics","in_progress",lastStudiedIso="",createdAtIso="")
    private val maths = physics.copy(id="m",subject="Maths")
    private fun session(offset: Long) = StudySessionEntity("s$offset","p",start.plusDays(offset).toString(),durationMinutes=2)
    private val target = StudyRecord("a",start.toString(),"plan","p","3")

    @Test fun fallbackKeepsStreakButDoesNotCompleteTarget() {
        val timer = PomodoroSessionEntity("x",start.toString(),25,"Gravity","12:00",true,"p")
        val log = StudyLog(listOf(physics),listOf(session(0)),listOf(timer,timer.copy(id="y",durationMinutes=2)),
            listOf(target))
        assertEquals(Target(physics,3,1),log.plan(start).single())
        assertEquals(1, StudyActivityCalculator.calculateStudyStreak(log.sessions,start.toString()))
        assertTrue(log.plan(start.plusDays(1)).isEmpty())
    }

    @Test fun reviewsStayDueUntilStudied() {
        var log = StudyLog(listOf(physics),listOf(session(0)))
        for (day in listOf(1L,3L,7L,21L)) {
            assertTrue(log.revisions(start.plusDays(day-1)).isEmpty())
            assertEquals(start.plusDays(day),log.revisions(start.plusDays(day+1)).single().due)
            log = log.copy(sessions = log.sessions + session(day))
        }
        assertTrue(log.revisions(start.plusDays(30)).isEmpty())
    }

    @Test fun extraBlocksDoNotCoverOtherSubjects() {
        val timer = PomodoroSessionEntity("x",start.toString(),25,"Gravity","12:00",true,"p")
        val log = StudyLog(listOf(physics, maths), timers = listOf(timer, timer.copy(id = "y")),
            records = listOf(target.copy(value = "1"), target.copy(id = "b", topicId = "m", value = "1")))
        val week = log.review(start)
        assertEquals(1, week.completed)
        assertEquals(1, week.extra)
        assertEquals(2, week.planned)
    }

    @Test fun weeklySummaryIncludesUnstartedSubjects() {
        val log = StudyLog(listOf(physics,maths), listOf(session(0),session(7)), records=listOf(
            target,target.copy(id="b",topicId="m"),StudyRecord("z",start.toString(),"stop","p","Phone")))
        val week = log.review(start.plusDays(6))
        assertEquals(6,week.planned)
        assertEquals("Maths",week.leastStudied)
        assertEquals(start.toString(),week.bestDay)
        assertEquals(1,week.distractions["Phone"])
        assertEquals(0,log.review(start.plusDays(7)).planned)
    }
}
