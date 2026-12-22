package com.zenflow.app.domain.study

import com.zenflow.app.data.local.entity.*
import java.time.DayOfWeek
import java.time.LocalDate

const val BLOCK_MINUTES = 25

fun StudyTopicEntity.title() = listOf(subject, topic).filter { it.isNotBlank() }.distinct().joinToString(" · ")

data class Target(val topic: StudyTopicEntity, val goal: Int, val done: Int)
data class Revision(val topic: StudyTopicEntity, val due: LocalDate)
data class WeekReview(
    val monday: LocalDate, val bestDay: String?, val leastStudied: String?,
    val planned: Int, val completed: Int, val extra: Int, val distractions: Map<String, Int>, val change: String
)

data class StudyLog(
    val topics: List<StudyTopicEntity> = emptyList(),
    val sessions: List<StudySessionEntity> = emptyList(),
    val timers: List<PomodoroSessionEntity> = emptyList(),
    val records: List<StudyRecord> = emptyList()
) {
    private val byId = topics.associateBy { it.id }
    private val blocks = timers.filter { it.isStudyTagged && it.durationMinutes >= BLOCK_MINUTES }
        .groupingBy { it.dateIso to it.studyTopicId }.eachCount()

    fun plan(day: LocalDate): List<Target> = records.filter {
        it.kind == "plan" && it.dateIso == day.toString()
    }.mapNotNull { r ->
        val topic = byId[r.topicId] ?: return@mapNotNull null
        val count = r.value.toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        Target(topic, count, blocks[r.dateIso to topic.id] ?: 0)
    }

    fun revisions(day: LocalDate): List<Revision> {
        val dates = sessions.filter { it.durationMinutes > 0 }.groupBy { it.topicId }
        return topics.filter { it.status != "mastered" }.mapNotNull { topic ->
            val studied = dates[topic.id].orEmpty().mapNotNull {
                runCatching { LocalDate.parse(it.dateIso) }.getOrNull()
            }.filter { it <= day }
            val first = studied.minOrNull() ?: return@mapNotNull null
            val latest = studied.maxOrNull()!!
            val due = listOf(1L, 3L, 7L, 21L).map { first.plusDays(it) }
                .firstOrNull { it > latest && it <= day } ?: return@mapNotNull null
            Revision(topic, due)
        }.sortedBy { it.due }
    }

    fun review(day: LocalDate): WeekReview {
        val monday = day.with(DayOfWeek.MONDAY)
        val days = (0L..6L).map { monday.plusDays(it) }
        val dates = days.map { it.toString() }.toSet()
        val week = sessions.filter { it.dateIso in dates && it.durationMinutes > 0 }
        val best = week.groupBy { it.dateIso }.maxByOrNull { (_, rows) -> rows.sumOf { it.durationMinutes } }?.key
        val targets = days.flatMap { plan(it) }
        val ids = targets.map { it.topic.id } + week.map { it.topicId }
        val minutes = week.groupBy { it.topicId }.mapValues { (_, rows) -> rows.sumOf { it.durationMinutes } }
        val least = ids.distinct().mapNotNull { byId[it] }.groupBy { it.subject.ifBlank { it.topic } }
            .minByOrNull { (_, subjects) -> subjects.sumOf { minutes[it.id] ?: 0 } }?.key
        val stops = records.filter { it.kind == "stop" && it.dateIso in dates }.groupingBy { it.value }.eachCount()
        return WeekReview(monday, best, least, targets.sumOf { it.goal }, targets.sumOf { minOf(it.done, it.goal) },
            targets.sumOf { (it.done - it.goal).coerceAtLeast(0) }, stops,
            records.firstOrNull { it.id == "review-$monday" }?.value.orEmpty())
    }
}
