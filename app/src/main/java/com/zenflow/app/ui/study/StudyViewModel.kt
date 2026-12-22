package com.zenflow.app.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.StudyDao
import com.zenflow.app.data.local.entity.StudySessionEntity
import com.zenflow.app.data.local.entity.StudyTopicEntity
import com.zenflow.app.domain.study.HeatmapGridData
import com.zenflow.app.domain.study.HeatmapMode
import com.zenflow.app.domain.study.StudyActivityCalculator
import com.zenflow.app.domain.study.StudyDateDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject

data class TopicActivitySummary(
    val topic: StudyTopicEntity,
    val sessionCount: Int,
    val totalMinutes: Int
)

data class StudyUiState(
    val topics: List<TopicActivitySummary> = emptyList(),
    val allTopics: List<StudyTopicEntity> = emptyList(),
    val statusFilter: String = "all",
    val totalTopics: Int = 0,
    val inProgressCount: Int = 0,
    val masteredCount: Int = 0,
    val totalStudyMinutes: Int = 0,
    val studyStreakDays: Int = 0,
    val heatmapMode: HeatmapMode = HeatmapMode.MONTHLY,
    val periodOffset: Int = 0,
    val canGoNextPeriod: Boolean = false,
    val heatmapGrid: HeatmapGridData = HeatmapGridData("", emptyList()),
    val selectedDateDetail: StudyDateDetail? = null
)

@HiltViewModel
class StudyViewModel @Inject constructor(
    private val studyDao: StudyDao
) : ViewModel() {

    private val filterFlow = MutableStateFlow("all")
    private val heatmapModeFlow = MutableStateFlow(HeatmapMode.MONTHLY)
    private val periodOffsetFlow = MutableStateFlow(0)
    private val selectedDateFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<StudyUiState> = combine(
        studyDao.observeAllTopics(),
        studyDao.observeAllSessions(),
        filterFlow,
        heatmapModeFlow,
        periodOffsetFlow,
        selectedDateFlow,
        com.zenflow.app.core.util.localDates
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allTopics = values[0] as List<StudyTopicEntity>
        @Suppress("UNCHECKED_CAST")
        val allSessions = values[1] as List<StudySessionEntity>
        val filter = values[2] as String
        val mode = values[3] as HeatmapMode
        val offset = values[4] as Int
        val selectedDate = (values[5] as String?) ?: (values[6] as String)

        val sessionsByTopic = allSessions.groupBy { it.topicId }
        val visibleTopics = (if (filter == "all") allTopics else allTopics.filter { it.status == filter })
            .map { t ->
                val tSessions = sessionsByTopic[t.id].orEmpty()
                TopicActivitySummary(
                    topic = t,
                    sessionCount = tSessions.size,
                    totalMinutes = tSessions.sumOf { it.durationMinutes }
                )
            }

        val heatmap = when (mode) {
            HeatmapMode.MONTHLY -> {
                val ym = YearMonth.now().plusMonths(offset.toLong())
                StudyActivityCalculator.buildMonthlyHeatmap(ym, allSessions)
            }
            HeatmapMode.YEARLY -> {
                val year = LocalDate.now().year + offset
                StudyActivityCalculator.buildYearlyHeatmap(year, allSessions)
            }
        }

        val topicsById = allTopics.associateBy { it.id }
        val dateDetail = selectedDate?.let {
            StudyActivityCalculator.buildDateDetail(it, allSessions, topicsById)
        }

        StudyUiState(
            topics = visibleTopics,
            allTopics = allTopics,
            statusFilter = filter,
            totalTopics = allTopics.size,
            inProgressCount = allTopics.count { it.status == "in_progress" },
            masteredCount = allTopics.count { it.status == "mastered" },
            totalStudyMinutes = allSessions.sumOf { it.durationMinutes },
            studyStreakDays = StudyActivityCalculator.calculateStudyStreak(allSessions),
            heatmapMode = mode,
            periodOffset = offset,
            canGoNextPeriod = offset < 0,
            heatmapGrid = heatmap,
            selectedDateDetail = dateDetail
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StudyUiState())

    fun setFilter(filter: String) {
        filterFlow.value = filter
    }

    fun setHeatmapMode(mode: HeatmapMode) {
        heatmapModeFlow.value = mode
        periodOffsetFlow.value = 0
    }

    fun shiftPeriod(delta: Int) {
        val next = (periodOffsetFlow.value + delta).coerceAtMost(0)
        periodOffsetFlow.value = next
    }

    fun selectDate(dateIso: String) {
        selectedDateFlow.value = dateIso
    }

    fun saveTopic(
        editingId: String?,
        topic: String,
        subject: String,
        status: String
    ) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) return
        val cleanStatus = if (status in setOf("not_started", "in_progress", "mastered")) status else "in_progress"
        val today = DateUtils.todayIso()

        viewModelScope.launch {
            val existing = if (editingId != null) {
                studyDao.getTopicByIdOnce(editingId)
            } else null

            val entity = existing?.copy(
                topic = cleanTopic,
                subject = subject.trim(),
                status = cleanStatus,
                updatedAtMillis = System.currentTimeMillis()
            ) ?: StudyTopicEntity(
                id = "st_${UUID.randomUUID()}",
                topic = cleanTopic,
                subject = subject.trim(),
                status = cleanStatus,
                lastStudiedIso = today,
                createdAtIso = today
            )
            studyDao.upsertTopic(entity)
        }
    }

    fun deleteTopic(id: String) {
        viewModelScope.launch {
            studyDao.deleteTopicById(id)
        }
    }

    fun logStudySession(
        topicId: String,
        dateIso: String,
        startTime: String,
        durationMinutes: Int,
        summary: String,
        notes: String
    ) {
        if (topicId.isBlank() || durationMinutes <= 0) return
        viewModelScope.launch {
            val session = StudySessionEntity(
                id = "ss_${UUID.randomUUID()}",
                topicId = topicId,
                dateIso = dateIso.ifBlank { DateUtils.todayIso() },
                startTime = startTime.trim(),
                durationMinutes = durationMinutes,
                summary = summary.trim(),
                notes = notes.trim()
            )
            studyDao.saveSessionAndUpdateTopic(session)
        }
    }
}
