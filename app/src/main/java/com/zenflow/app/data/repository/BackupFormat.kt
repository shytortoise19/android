package com.zenflow.app.data.repository

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

@Serializable
data class ZenFlowBackupDto(
    val schemaVersion: Int,
    val lists: List<com.zenflow.app.data.local.dao.NamedList> = emptyList(),
    val money: List<com.zenflow.app.data.local.dao.MoneyEntry> = emptyList(),
    val books: List<com.zenflow.app.data.local.dao.Book> = emptyList(),
    val timeBlocks: List<BlockDto> = emptyList(),
    val reminders: List<ReminderDto> = emptyList(),
    val habits: List<HabitBackupDto> = emptyList(),
    val goals: List<GoalBackupDto> = emptyList(),
    val majorTodos: List<MajorTodoBackupDto> = emptyList(),
    val routines: RoutinesBackupDto = RoutinesBackupDto(),
    val customRoutines: List<CustomRoutineBackupDto> = emptyList(),
    val studyTopics: List<StudyTopicBackupDto> = emptyList(),
    val studyRecords: List<StudyRecordDto> = emptyList(),
    val studySessions: List<StudySessionBackupDto> = emptyList(),
    val topicNotes: List<TopicNoteBackupDto> = emptyList(),
    val studyResources: List<StudyResourceBackupDto> = emptyList(),
    val water: Map<String, Int> = emptyMap(),
    val moodCheckIns: List<MoodCheckInDto> = emptyList(),
    val journal: List<JournalBackupDto> = emptyList(),
    val pomodoro: List<PomodoroBackupDto> = emptyList()
)

@Serializable
data class BlockDto(val id: String, val date: String, val start: String, val end: String,
                    val title: String, val color: String, val done: Boolean, val created: Long)

@Serializable
data class ReminderDto(val id: String, val title: String, val time: String,
                       val repeat: Boolean, val enabled: Boolean, val created: Long)

@Serializable
data class StudyRecordDto(val id: String, val dateIso: String, val kind: String, val topicId: String, val value: String)

@Serializable
data class MoodCheckInDto(
    val id: String,
    val dateIso: String,
    val mood: String,
    val enteredAtMillis: Long
)

@Serializable
data class HabitBackupDto(
    val id: String,
    val name: String,
    val icon: String = "🌿",
    val color: String = "#8FAE8B",
    val createdAt: String = "",
    val archived: Boolean = false,
    val schedule: String = "daily",
    val routineTags: String = "",
    val reminderTime: String? = null,
    val routineId: String? = null,
    val sortOrder: Int = 0,
    val completions: List<String> = emptyList(),
    val tracking: String = "check",
    val unit: String = "",
    val target: Double = 0.0,
    val measurements: Map<String, MeasurementDto> = emptyMap()
)

@Serializable
data class MeasurementDto(val amount: Double, val unit: String)

@Serializable
data class GoalBackupDto(
    val id: String,
    val date: String,
    val text: String,
    val priority: String = "medium",
    val completed: Boolean = false,
    val note: String = "",
    val deadlineIso: String? = null
)

@Serializable
data class MajorTodoBackupDto(
    val id: String,
    val text: String,
    val priority: String = "high",
    val dueDate: String = "",
    val category: String = "",
    val completed: Boolean = false,
    val createdAt: String = "",
    val note: String = "",
    val schedule: String = "once",
    val status: String = ""
)

@Serializable
data class RoutinesBackupDto(
    val morning: List<RoutineStepBackupDto> = emptyList(),
    val night: List<RoutineStepBackupDto> = emptyList()
)

@Serializable
data class CustomRoutineBackupDto(
    val id: String,
    val name: String,
    val icon: String = "🌿",
    val showAtTime: String? = null,
    val sortOrder: Int = 0,
    val steps: List<RoutineStepBackupDto> = emptyList()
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

object BackupFormat {
    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val validCheckInMoods = setOf("energized", "stressed", "peaceful", "uneasy")

    fun validate(raw: String, allowEmpty: Boolean = false): ZenFlowBackupDto {
        val keys = json.parseToJsonElement(raw).jsonObject.keys
        val dto = json.decodeFromString<ZenFlowBackupDto>(raw)
        require(dto.schemaVersion in 1..12)
        if (dto.schemaVersion >= 12) require(keys.containsAll(listOf("lists", "money")))
        else require(dto.lists.isEmpty() && dto.money.isEmpty())
        require(dto.money.all { it.valid() })
        require(dto.lists.all { it.name.isNotBlank() })
        if (dto.schemaVersion >= 10) require("books" in keys) else require(dto.books.isEmpty())
        require(dto.books.all { it.valid() })
        require(keys.containsAll(listOf("habits", "goals", "majorTodos", "routines", "studyTopics",
            "studySessions", "topicNotes", "studyResources", "journal", "pomodoro")))
        if (dto.schemaVersion >= 3) require("studyRecords" in keys)
        if (dto.schemaVersion >= 4) require(keys.containsAll(listOf("timeBlocks", "reminders")))
        if (dto.schemaVersion >= 5) require("water" in keys) else require(dto.water.isEmpty())
        if (dto.schemaVersion >= 6) require("moodCheckIns" in keys) else require(dto.moodCheckIns.isEmpty())
        if (dto.schemaVersion >= 7) require("customRoutines" in keys) else require(dto.customRoutines.isEmpty())
        dto.water.forEach { (day, count) ->
            java.time.LocalDate.parse(day)
            require(count >= 0)
        }
        dto.moodCheckIns.forEach { entry ->
            java.time.LocalDate.parse(entry.dateIso)
            require(entry.mood in validCheckInMoods && entry.enteredAtMillis >= 0L)
        }
        dto.customRoutines.forEach { routine ->
            require(routine.name.isNotBlank())
            routine.showAtTime?.let { java.time.LocalTime.parse(it) }
            routine.steps.forEach { step -> step.completions.forEach { java.time.LocalDate.parse(it) } }
        }
        val allRoutineStepIds = if (dto.schemaVersion >= 7) {
            dto.customRoutines.flatMap { it.steps }.map { it.id }
        } else {
            (dto.routines.morning + dto.routines.night).map { it.id }
        }
        val groups = listOf(dto.lists.map { it.name }, dto.money.map { it.id }, dto.books.map { it.id }, dto.water.keys.toList(), dto.moodCheckIns.map { it.id }, dto.habits.map { it.id }, dto.goals.map { it.id }, dto.majorTodos.map { it.id },
            dto.customRoutines.map { it.id }, allRoutineStepIds, dto.studyTopics.map { it.id },
            dto.studySessions.map { it.id }, dto.topicNotes.map { it.id }, dto.studyResources.map { it.id },
            dto.journal.map { it.id }, dto.pomodoro.map { it.id }, dto.studyRecords.map { it.id },
            dto.timeBlocks.map { it.id }, dto.reminders.map { it.id })
        require(allowEmpty || groups.any { it.isNotEmpty() })
        require(groups.all { ids -> ids.none { it.isBlank() } && ids.distinct().size == ids.size })
        val topics = dto.studyTopics.map { it.id }.toSet()
        require(dto.studySessions.all { it.topicId in topics && it.durationMinutes > 0 })
        require(dto.topicNotes.all { it.topicId in topics } && dto.studyResources.all { it.topicId in topics })
        val dates = dto.journal.map { it.date } + dto.goals.map { it.date } + dto.timeBlocks.map { it.date } +
            dto.studySessions.map { it.dateIso } + dto.pomodoro.map { it.date } + dto.studyRecords.map { it.dateIso }
        dates.forEach { java.time.LocalDate.parse(it) }
        dto.goals.forEach { g ->
            g.deadlineIso?.takeIf { it.isNotBlank() }?.let { java.time.LocalDate.parse(it) }
        }
        dto.majorTodos.forEach { t ->
            if (t.dueDate.isNotBlank()) java.time.LocalDate.parse(t.dueDate)
            require(com.zenflow.app.core.util.validTaskSchedule(t.schedule))
        }
        dto.habits.forEach { habit ->
            require(habit.name.isNotBlank())
            require(com.zenflow.app.core.util.validTracking(habit.tracking, habit.unit, habit.target))
            if (dto.schemaVersion < 11) require(habit.tracking == "check" && habit.measurements.isEmpty())
            val days = habit.completions.toSet()
            habit.measurements.forEach { (day, value) ->
                require(day in days && value.amount in 0.001..999999.0 &&
                    value.unit.isNotBlank() && value.unit.length <= 16)
            }
            require(habit.schedule == "daily" ||
                (habit.schedule.startsWith("monthly:") && habit.schedule.substringAfter(':').toIntOrNull() in 1..31) ||
                (habit.schedule.startsWith("weekly:") && habit.schedule.substringAfter(':').split(',').all { it.toIntOrNull() in 1..7 }))
            habit.completions.forEach { java.time.LocalDate.parse(it) }
            habit.reminderTime?.let { java.time.LocalTime.parse(it) }
        }
        dto.timeBlocks.forEach { java.time.LocalTime.parse(it.start); java.time.LocalTime.parse(it.end) }
        require(dto.journal.all { it.mood in 1..5 && it.dayRating in 1..5 })
        return dto
    }
}
