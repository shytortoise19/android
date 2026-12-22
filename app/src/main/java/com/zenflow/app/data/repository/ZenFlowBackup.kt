package com.zenflow.app.data.repository

import kotlinx.serialization.Serializable

object BackupSchema {
    /** Web backups and earlier Android exports omit schemaVersion and are treated as this. */
    const val LEGACY_VERSION = 1

    /** Complete snapshot, including reminders, time blocks, and fields added on Android. */
    const val CURRENT_VERSION = 2
}

enum class BackupSection(val key: String) {
    HABITS("habits"),
    GOALS("goals"),
    MAJOR_TODOS("majorTodos"),
    ROUTINES("routines"),
    STUDY_TOPICS("studyTopics"),
    STUDY_SESSIONS("studySessions"),
    TOPIC_NOTES("topicNotes"),
    STUDY_RESOURCES("studyResources"),
    JOURNAL("journal"),
    POMODORO("pomodoro"),
    TIME_BLOCKS("timeBlocks"),
    REMINDERS("reminders")
}

data class BackupImportPlan(
    val backup: ZenFlowBackupDto,
    val schemaVersion: Int,
    val sections: Set<BackupSection>
)

class BackupValidationException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

@Serializable
data class ZenFlowBackupDto(
    val schemaVersion: Int = BackupSchema.LEGACY_VERSION,
    val habits: List<HabitBackupDto> = emptyList(),
    val goals: List<GoalBackupDto> = emptyList(),
    val majorTodos: List<MajorTodoBackupDto> = emptyList(),
    val routines: RoutinesBackupDto = RoutinesBackupDto(),
    val studyTopics: List<StudyTopicBackupDto> = emptyList(),
    val studySessions: List<StudySessionBackupDto> = emptyList(),
    val topicNotes: List<TopicNoteBackupDto> = emptyList(),
    val studyResources: List<StudyResourceBackupDto> = emptyList(),
    val journal: List<JournalBackupDto> = emptyList(),
    val pomodoro: List<PomodoroBackupDto> = emptyList(),
    val timeBlocks: List<TimeBlockBackupDto> = emptyList(),
    val reminders: List<ReminderBackupDto> = emptyList()
)

@Serializable
data class HabitBackupDto(
    val id: String,
    val name: String,
    val icon: String = "🌿",
    val color: String = "#8FAE8B",
    val createdAt: String = "",
    val completions: List<String> = emptyList(),
    val isArchived: Boolean = false
)

@Serializable
data class GoalBackupDto(
    val id: String,
    val date: String,
    val text: String,
    val priority: String = "medium",
    val completed: Boolean = false,
    val createdAtMillis: Long = 0L
)

@Serializable
data class MajorTodoBackupDto(
    val id: String,
    val text: String,
    val priority: String = "high",
    val dueDate: String = "",
    val category: String = "",
    val completed: Boolean = false,
    val createdAt: String = ""
)

@Serializable
data class RoutinesBackupDto(
    val morning: List<RoutineStepBackupDto> = emptyList(),
    val night: List<RoutineStepBackupDto> = emptyList()
)

@Serializable
data class RoutineStepBackupDto(
    val id: String,
    val title: String,
    val icon: String = "☀️",
    val completions: List<String> = emptyList(),
    val sortOrder: Int = -1
)

@Serializable
data class StudyTopicBackupDto(
    val id: String,
    val topic: String,
    val subject: String = "",
    val status: String = "in_progress",
    val notes: String = "",
    val lastStudied: String = "",
    val createdAt: String = "",
    val updatedAtMillis: Long = 0L
)

@Serializable
data class StudySessionBackupDto(
    val id: String,
    val topicId: String,
    val dateIso: String,
    val startTime: String = "",
    val durationMinutes: Int,
    val summary: String = "",
    val notes: String = "",
    val createdAtMillis: Long = 0L
)

@Serializable
data class TopicNoteBackupDto(
    val id: String,
    val topicId: String,
    val title: String,
    val content: String,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

@Serializable
data class StudyResourceBackupDto(
    val id: String,
    val topicId: String,
    val title: String,
    val url: String,
    val resourceType: String = "Article",
    val description: String = "",
    val createdAtIso: String = ""
)

@Serializable
data class JournalBackupDto(
    val id: String,
    val date: String,
    val mood: Int = 3,
    val content: String = "",
    val gratitude: String = "",
    val productivityLevel: Int = 5,
    val win: String = "",
    val improve: String = "",
    val tomorrowPriority: String = "",
    val dayRating: Int = 3,
    val happyMoment: String = "",
    val updatedAtMillis: Long = 0L
)

@Serializable
data class PomodoroBackupDto(
    val id: String,
    val date: String,
    val duration: Int = 25,
    val label: String = "Focus session",
    val completedAt: String = "",
    val isStudyTagged: Boolean = false,
    val studyTopicId: String? = null,
    val completedAtMillis: Long = 0L
)

@Serializable
data class TimeBlockBackupDto(
    val id: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val title: String = "",
    val color: String = "#1B4D42",
    val completed: Boolean = false,
    val createdAtMillis: Long = 0L
)

@Serializable
data class ReminderBackupDto(
    val id: String,
    val title: String = "",
    val time: String,
    val repeatDaily: Boolean = true,
    val enabled: Boolean = true,
    val createdAtMillis: Long = 0L
)
