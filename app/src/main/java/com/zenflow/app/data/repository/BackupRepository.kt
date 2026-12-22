package com.zenflow.app.data.repository

import com.zenflow.app.data.local.entity.StudyRecord
import androidx.room.withTransaction
import com.zenflow.app.data.local.ZenFlowDatabase
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.HabitCompletionEntity
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.JournalEntryEntity
import com.zenflow.app.data.local.entity.MajorTodoEntity
import com.zenflow.app.data.local.entity.PomodoroSessionEntity
import com.zenflow.app.data.local.entity.RoutineCompletionEntity
import com.zenflow.app.data.local.entity.RoutineStepEntity
import com.zenflow.app.data.local.entity.StudyResourceEntity
import com.zenflow.app.data.local.entity.StudySessionEntity
import com.zenflow.app.data.local.entity.StudyTopicEntity
import com.zenflow.app.data.local.entity.TopicNoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ZenFlowBackupDto(
    val schemaVersion: Int = 1,
    val habits: List<HabitBackupDto> = emptyList(),
    val goals: List<GoalBackupDto> = emptyList(),
    val majorTodos: List<MajorTodoBackupDto> = emptyList(),
    val routines: RoutinesBackupDto = RoutinesBackupDto(),
    val studyTopics: List<StudyTopicBackupDto> = emptyList(),
    val studyRecords: List<StudyRecordDto> = emptyList(),
    val studySessions: List<StudySessionBackupDto> = emptyList(),
    val topicNotes: List<TopicNoteBackupDto> = emptyList(),
    val studyResources: List<StudyResourceBackupDto> = emptyList(),
    val journal: List<JournalBackupDto> = emptyList(),
    val pomodoro: List<PomodoroBackupDto> = emptyList()
)

@Serializable
data class StudyRecordDto(val id: String, val dateIso: String, val kind: String, val topicId: String, val value: String)

@Serializable
data class HabitBackupDto(
    val id: String,
    val name: String,
    val icon: String = "🌿",
    val color: String = "#8FAE8B",
    val createdAt: String = "",
    val schedule: String = "daily",
    val routineTags: String = "",
    val reminderTime: String? = null,
    val completions: List<String> = emptyList()
)

@Serializable
data class GoalBackupDto(
    val id: String,
    val date: String,
    val text: String,
    val priority: String = "medium",
    val completed: Boolean = false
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
    val completions: List<String> = emptyList()
)

@Serializable
data class StudyTopicBackupDto(
    val id: String,
    val topic: String,
    val subject: String = "",
    val status: String = "in_progress",
    val notes: String = "",
    val lastStudied: String = "",
    val createdAt: String = ""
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
    val happyMoment: String = ""
)

@Serializable
data class PomodoroBackupDto(
    val id: String,
    val date: String,
    val duration: Int = 25,
    val label: String = "Focus session",
    val completedAt: String = "",
    val isStudyTagged: Boolean = false,
    val studyTopicId: String? = null
)

/**
 * Exports and imports ZenFlow data in the same JSON schema as the original web app
 * so existing users can migrate their `zenflow-backup-*.json` directly into Android.
 */
@Singleton
class BackupRepository @Inject constructor(
    private val alerts: com.zenflow.app.worker.HabitAlerts,
    private val database: ZenFlowDatabase
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val habits = database.habitDao().getAllHabitsOnce()
        val habitCompletions = database.habitDao().getAllCompletionsOnce()
            .groupBy { it.habitId }
            .mapValues { (_, list) -> list.map { it.dateIso } }

        val goals = database.goalDao().getAllGoalsOnce()
        val todos = database.majorTodoDao().getAllTodosOnce()
        val routineSteps = database.routineDao().getAllStepsOnce()
        val routineCompletions = database.routineDao().getAllCompletionsOnce()
            .groupBy { it.stepId }
            .mapValues { (_, list) -> list.map { it.dateIso } }

        val studyTopics = database.studyDao().getAllTopicsOnce()
        val studySessions = database.studyDao().getAllSessionsOnce()
        val topicNotes = database.studyDao().getAllNotesOnce()
        val studyResources = database.studyDao().getAllResourcesOnce()
        val journal = database.journalDao().getAllEntriesOnce()
        val pomodoro = database.pomodoroDao().getAllSessionsOnce()

        val dto = ZenFlowBackupDto(
            schemaVersion = 3,
            studyRecords = database.studyDao().recordsOnce().map {
                StudyRecordDto(it.id, it.dateIso, it.kind, it.topicId, it.value)
            },
            habits = habits.map {
                HabitBackupDto(
                    id = it.id,
                    name = it.name,
                    icon = it.icon,
                    color = it.colorHex,
                    createdAt = it.createdAt,
                    schedule = it.schedule,
                    routineTags = it.routineTags,
                    reminderTime = it.reminderTime,
                    completions = habitCompletions[it.id].orEmpty()
                )
            },
            goals = goals.map {
                GoalBackupDto(
                    id = it.id,
                    date = it.dateIso,
                    text = it.text,
                    priority = it.priority,
                    completed = it.completed
                )
            },
            majorTodos = todos.map {
                MajorTodoBackupDto(
                    id = it.id,
                    text = it.text,
                    priority = it.priority,
                    dueDate = it.dueDateIso,
                    category = it.category,
                    completed = it.completed,
                    createdAt = it.createdAtIso
                )
            },
            routines = RoutinesBackupDto(
                morning = routineSteps.filter { it.period == "morning" }.map {
                    RoutineStepBackupDto(
                        id = it.id,
                        title = it.title,
                        icon = it.icon,
                        completions = routineCompletions[it.id].orEmpty()
                    )
                },
                night = routineSteps.filter { it.period == "night" }.map {
                    RoutineStepBackupDto(
                        id = it.id,
                        title = it.title,
                        icon = it.icon,
                        completions = routineCompletions[it.id].orEmpty()
                    )
                }
            ),
            studyTopics = studyTopics.map {
                StudyTopicBackupDto(
                    id = it.id,
                    topic = it.topic,
                    subject = it.subject,
                    status = it.status,
                    notes = it.notes,
                    lastStudied = it.lastStudiedIso,
                    createdAt = it.createdAtIso
                )
            },
            studySessions = studySessions.map {
                StudySessionBackupDto(
                    id = it.id,
                    topicId = it.topicId,
                    dateIso = it.dateIso,
                    startTime = it.startTime,
                    durationMinutes = it.durationMinutes,
                    summary = it.summary,
                    notes = it.notes,
                    createdAtMillis = it.createdAtMillis
                )
            },
            topicNotes = topicNotes.map {
                TopicNoteBackupDto(
                    id = it.id,
                    topicId = it.topicId,
                    title = it.title,
                    content = it.content,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            },
            studyResources = studyResources.map {
                StudyResourceBackupDto(
                    id = it.id,
                    topicId = it.topicId,
                    title = it.title,
                    url = it.url,
                    resourceType = it.resourceType,
                    description = it.description,
                    createdAtIso = it.createdAtIso
                )
            },
            journal = journal.map {
                JournalBackupDto(
                    id = it.id,
                    date = it.dateIso,
                    mood = it.mood.coerceIn(1, 5),
                    content = it.content,
                    gratitude = it.gratitude,
                    productivityLevel = it.productivityLevel.coerceIn(1, 10),
                    win = it.win,
                    improve = it.improve,
                    tomorrowPriority = it.tomorrowPriority,
                    dayRating = it.dayRating,
                    happyMoment = it.happyMoment
                )
            },
            pomodoro = pomodoro.map {
                PomodoroBackupDto(
                    id = it.id,
                    date = it.dateIso,
                    duration = it.durationMinutes,
                    label = it.label,
                    completedAt = it.completedAtLabel,
                    isStudyTagged = it.isStudyTagged,
                    studyTopicId = it.studyTopicId
                )
            }
        )
        json.encodeToString(dto)
    }

    suspend fun importJson(rawJson: String) = withContext(Dispatchers.IO) {
        val dto = json.decodeFromString<ZenFlowBackupDto>(rawJson)
        val oldHabits = database.habitDao().getAllHabitsOnce()
        database.withTransaction {
            database.habitDao().deleteAllHabits()
            database.goalDao().deleteAllGoals()
            database.majorTodoDao().deleteAllTodos()
            database.routineDao().deleteAllSteps()
            database.studyDao().deleteAllTopics()
            database.studyDao().clearRecords()
            dto.studyRecords.forEach {
                database.studyDao().saveRecord(StudyRecord(it.id, it.dateIso, it.kind, it.topicId, it.value))
            }
            database.journalDao().deleteAllEntries()
            database.pomodoroDao().deleteAllSessions()

            dto.habits.forEach { h ->
                database.habitDao().upsertHabit(
                    HabitEntity(
                        id = h.id,
                        name = h.name,
                        icon = h.icon,
                        colorHex = h.color,
                        schedule = h.schedule,
                        routineTags = h.routineTags,
                        reminderTime = h.reminderTime?.takeIf { value ->
                            value.length == 5 && runCatching { java.time.LocalTime.parse(value) }.isSuccess
                        },
                        createdAt = h.createdAt
                    )
                )
                h.completions.distinct().forEach { dateIso ->
                    database.habitDao().insertCompletion(HabitCompletionEntity(h.id, dateIso))
                }
            }

            database.goalDao().upsertGoals(
                dto.goals.map { g ->
                    DailyGoalEntity(
                        id = g.id,
                        dateIso = g.date,
                        text = g.text,
                        priority = g.priority,
                        completed = g.completed
                    )
                }
            )

            dto.majorTodos.forEach { t ->
                database.majorTodoDao().upsertTodo(
                    MajorTodoEntity(
                        id = t.id,
                        text = t.text,
                        priority = t.priority,
                        dueDateIso = t.dueDate,
                        category = t.category,
                        completed = t.completed,
                        createdAtIso = t.createdAt
                    )
                )
            }

            dto.routines.morning.forEachIndexed { idx, step ->
                database.routineDao().upsertStep(
                    RoutineStepEntity(
                        id = step.id,
                        period = "morning",
                        title = step.title,
                        icon = step.icon,
                        sortOrder = idx
                    )
                )
                step.completions.distinct().forEach { dateIso ->
                    database.routineDao().insertCompletion(RoutineCompletionEntity(step.id, dateIso))
                }
            }

            dto.routines.night.forEachIndexed { idx, step ->
                database.routineDao().upsertStep(
                    RoutineStepEntity(
                        id = step.id,
                        period = "night",
                        title = step.title,
                        icon = step.icon,
                        sortOrder = idx
                    )
                )
                step.completions.distinct().forEach { dateIso ->
                    database.routineDao().insertCompletion(RoutineCompletionEntity(step.id, dateIso))
                }
            }

            dto.studyTopics.forEach { s ->
                database.studyDao().upsertTopic(
                    StudyTopicEntity(
                        id = s.id,
                        topic = s.topic,
                        subject = s.subject,
                        status = s.status,
                        notes = s.notes,
                        lastStudiedIso = s.lastStudied,
                        createdAtIso = s.createdAt
                    )
                )
            }

            dto.studySessions.forEach { ss ->
                database.studyDao().upsertSession(
                    StudySessionEntity(
                        id = ss.id,
                        topicId = ss.topicId,
                        dateIso = ss.dateIso,
                        startTime = ss.startTime,
                        durationMinutes = ss.durationMinutes,
                        summary = ss.summary,
                        notes = ss.notes,
                        createdAtMillis = ss.createdAtMillis
                    )
                )
            }

            dto.topicNotes.forEach { note ->
                database.studyDao().upsertNote(
                    TopicNoteEntity(
                        id = note.id,
                        topicId = note.topicId,
                        title = note.title,
                        content = note.content,
                        createdAtMillis = note.createdAtMillis,
                        updatedAtMillis = note.updatedAtMillis
                    )
                )
            }

            dto.studyResources.forEach { res ->
                database.studyDao().upsertResource(
                    StudyResourceEntity(
                        id = res.id,
                        topicId = res.topicId,
                        title = res.title,
                        url = res.url,
                        resourceType = res.resourceType,
                        description = res.description,
                        createdAtIso = res.createdAtIso
                    )
                )
            }

            dto.journal.forEach { j ->
                database.journalDao().upsertEntry(
                    JournalEntryEntity(
                        id = j.id,
                        dateIso = j.date,
                        mood = j.mood.coerceIn(1, 5),
                        content = j.content,
                        gratitude = j.gratitude,
                        productivityLevel = j.productivityLevel.coerceIn(1, 10),
                        win = j.win,
                        improve = j.improve,
                        tomorrowPriority = j.tomorrowPriority,
                        dayRating = j.dayRating.coerceIn(1, 5),
                        happyMoment = j.happyMoment
                    )
                )
            }

            dto.pomodoro.forEach { p ->
                database.pomodoroDao().insertSession(
                    PomodoroSessionEntity(
                        id = p.id,
                        dateIso = p.date,
                        durationMinutes = p.duration,
                        label = p.label,
                        completedAtLabel = p.completedAt,
                        isStudyTagged = p.isStudyTagged,
                        studyTopicId = p.studyTopicId
                    )
                )
            }
        }
        oldHabits.forEach { alerts.cancel(it.id) }
        database.habitDao().getAllHabitsOnce().forEach { alerts.schedule(it) }
    }
}
