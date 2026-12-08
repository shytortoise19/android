package com.zenflow.app.ui.study

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.StudyDao
import com.zenflow.app.data.local.entity.StudyResourceEntity
import com.zenflow.app.data.local.entity.StudySessionEntity
import com.zenflow.app.data.local.entity.StudyTopicEntity
import com.zenflow.app.data.local.entity.TopicNoteEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class TopicDetailUiState(
    val topic: StudyTopicEntity? = null,
    val sessions: List<StudySessionEntity> = emptyList(),
    val notes: List<TopicNoteEntity> = emptyList(),
    val resources: List<StudyResourceEntity> = emptyList(),
    val totalSessions: Int = 0,
    val totalMinutes: Int = 0,
    val lastSessionDate: String? = null
)

@HiltViewModel
class TopicDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val studyDao: StudyDao
) : ViewModel() {

    private val topicId: String = checkNotNull(savedStateHandle["topicId"])

    val uiState: StateFlow<TopicDetailUiState> = combine(
        studyDao.observeTopicById(topicId),
        studyDao.observeSessionsForTopic(topicId),
        studyDao.observeNotesForTopic(topicId),
        studyDao.observeResourcesForTopic(topicId)
    ) { topic, sessions, notes, resources ->
        TopicDetailUiState(
            topic = topic,
            sessions = sessions,
            notes = notes,
            resources = resources,
            totalSessions = sessions.size,
            totalMinutes = sessions.sumOf { it.durationMinutes },
            lastSessionDate = sessions.maxOfOrNull { it.dateIso }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TopicDetailUiState())

    fun updateStatus(status: String) {
        val current = uiState.value.topic ?: return
        if (status !in setOf("not_started", "in_progress", "mastered")) return
        viewModelScope.launch {
            studyDao.upsertTopic(
                current.copy(status = status, updatedAtMillis = System.currentTimeMillis())
            )
        }
    }

    fun updateTopicInfo(name: String, subject: String, status: String) {
        val current = uiState.value.topic ?: return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            studyDao.upsertTopic(
                current.copy(
                    topic = cleanName,
                    subject = subject.trim(),
                    status = status,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteTopic(onDeleted: () -> Unit) {
        viewModelScope.launch {
            studyDao.deleteTopicById(topicId)
            onDeleted()
        }
    }

    // Sessions
    fun saveSession(
        editingId: String?,
        dateIso: String,
        startTime: String,
        durationMinutes: Int,
        summary: String,
        notes: String
    ) {
        if (durationMinutes <= 0) return
        viewModelScope.launch {
            val existing = if (editingId != null) {
                uiState.value.sessions.firstOrNull { it.id == editingId }
            } else null

            val session = existing?.copy(
                dateIso = dateIso.ifBlank { DateUtils.todayIso() },
                startTime = startTime.trim(),
                durationMinutes = durationMinutes,
                summary = summary.trim(),
                notes = notes.trim()
            ) ?: StudySessionEntity(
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

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            studyDao.deleteSessionAndRefreshTopic(sessionId, topicId)
        }
    }

    // Notes
    fun saveNote(editingId: String?, title: String, content: String) {
        val cleanContent = content.trim()
        val cleanTitle = title.trim().ifEmpty { "Study Note" }
        if (cleanContent.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val existing = if (editingId != null) {
                uiState.value.notes.firstOrNull { it.id == editingId }
            } else null

            val entity = existing?.copy(
                title = cleanTitle,
                content = cleanContent,
                updatedAtMillis = now
            ) ?: TopicNoteEntity(
                id = "tn_${UUID.randomUUID()}",
                topicId = topicId,
                title = cleanTitle,
                content = cleanContent,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            studyDao.upsertNote(entity)
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            studyDao.deleteNoteById(noteId)
        }
    }

    // Resources
    fun saveResource(
        editingId: String?,
        title: String,
        url: String,
        resourceType: String,
        description: String
    ) {
        val cleanTitle = title.trim()
        val cleanUrl = url.trim()
        if (cleanTitle.isEmpty() || cleanUrl.isEmpty()) return
        val normalizedUrl = if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            cleanUrl
        } else {
            "https://$cleanUrl"
        }
        viewModelScope.launch {
            val existing = if (editingId != null) {
                uiState.value.resources.firstOrNull { it.id == editingId }
            } else null

            val entity = existing?.copy(
                title = cleanTitle,
                url = normalizedUrl,
                resourceType = resourceType,
                description = description.trim()
            ) ?: StudyResourceEntity(
                id = "sr_${UUID.randomUUID()}",
                topicId = topicId,
                title = cleanTitle,
                url = normalizedUrl,
                resourceType = resourceType,
                description = description.trim(),
                createdAtIso = DateUtils.todayIso()
            )
            studyDao.upsertResource(entity)
        }
    }

    fun deleteResource(resourceId: String) {
        viewModelScope.launch {
            studyDao.deleteResourceById(resourceId)
        }
    }
}
