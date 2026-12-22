package com.zenflow.app.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.data.local.dao.GoalDao
import com.zenflow.app.data.local.dao.PomodoroDao
import com.zenflow.app.data.local.dao.StudyDao
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.StudyRecord
import com.zenflow.app.data.local.entity.StudyTopicEntity
import com.zenflow.app.domain.study.StudyLog
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class StudyPlanViewModel @Inject constructor(
    private val study: StudyDao,
    private val goals: GoalDao,
    timer: PomodoroDao
) : ViewModel() {
    private val sharing = SharingStarted.WhileSubscribed(5000)
    val log = combine(study.observeAllTopics(), study.observeAllSessions(),
        timer.observeAllSessions(), study.observeRecords()) { topics, sessions, timers, records ->
        StudyLog(topics, sessions, timers, records)
    }
        .stateIn(viewModelScope, sharing, StudyLog())

    val now = flow {
        while (true) {
            emit(LocalDateTime.now())
            delay(60000L)
        }
    }.stateIn(viewModelScope, sharing, LocalDateTime.now())

    val todayGoals = combine(goals.observeAllGoals(), now) { rows, time ->
        rows.filter { it.dateIso == time.toLocalDate().toString() }
    }.stateIn(viewModelScope, sharing, emptyList())

    fun setTarget(date: LocalDate, topicId: String?, subject: String, count: Int) {
        viewModelScope.launch {
            val id = topicId ?: "st_${UUID.randomUUID()}"
            if (topicId == null) {
                val today = LocalDate.now().toString()
                study.upsertTopic(StudyTopicEntity(id, subject.trim(), subject.trim(), "in_progress",
                    lastStudiedIso = today, createdAtIso = today))
            }
            val key = "plan-$date-$id"
            if (count == 0) study.deleteRecord(key)
            else study.saveRecord(StudyRecord(key, date.toString(), "plan", id, count.toString()))
        }
    }

    fun saveReview(monday: LocalDate, text: String) {
        viewModelScope.launch {
            study.saveRecord(StudyRecord("review-$monday", monday.toString(), "review", "", text.trim()))
        }
    }

    fun addGoals(tasks: List<String>) {
        viewModelScope.launch {
            val date = LocalDate.now().toString()
            val existing = goals.getAllGoalsOnce().filter { it.dateIso == date }
            val names = existing.map { it.text.lowercase() }.toSet()
            val newTasks = tasks.map { it.trim() }.filter { it.isNotEmpty() && it.lowercase() !in names }
                .distinctBy { it.lowercase() }.take((3 - existing.size).coerceAtLeast(0))
            goals.upsertGoals(newTasks.map {
                DailyGoalEntity("goal_${UUID.randomUUID()}", date, it, "medium", false)
            })
        }
    }
}
