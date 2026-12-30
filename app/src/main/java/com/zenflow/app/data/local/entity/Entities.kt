package com.zenflow.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "habits",
    indices = [Index("routineId")]
)
data class HabitEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String,
    val colorHex: String,
    val createdAt: String,
    val isArchived: Boolean = false,
    @androidx.room.ColumnInfo(defaultValue = "'daily'") val schedule: String = "daily",
    @androidx.room.ColumnInfo(defaultValue = "''") val routineTags: String = "",
    val reminderTime: String? = null,
    val routineId: String? = null,
    @androidx.room.ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
    @androidx.room.ColumnInfo(defaultValue = "'check'") val tracking: String = "check",
    @androidx.room.ColumnInfo(defaultValue = "''") val unit: String = "",
    @androidx.room.ColumnInfo(defaultValue = "0") val target: Double = 0.0
)

@Entity(
    tableName = "habit_completions",
    primaryKeys = ["habitId", "dateIso"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("dateIso")]
)
data class HabitCompletionEntity(
    val habitId: String,
    val dateIso: String,
    val amount: Double? = null,
    val unit: String? = null
)

@Entity(tableName = "habit_timers", foreignKeys = [ForeignKey(
    entity = HabitEntity::class, parentColumns = ["id"], childColumns = ["habitId"],
    onDelete = ForeignKey.CASCADE
)])
data class HabitTimer(
    @PrimaryKey val habitId: String,
    val day: String,
    val duration: Long,
    val endsAt: Long,
    val paused: Long? = null
)

@Entity(
    tableName = "daily_goals",
    indices = [Index("dateIso")]
)
data class DailyGoalEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val text: String,
    val priority: String,
    val completed: Boolean,
    val createdAtMillis: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "''") val note: String = "",
    val deadlineIso: String? = null
)

@Entity(tableName = "major_todos")
data class MajorTodoEntity(
    @PrimaryKey val id: String,
    val text: String,
    val priority: String,
    val dueDateIso: String,
    val category: String,
    val completed: Boolean,
    val createdAtIso: String,
    @androidx.room.ColumnInfo(defaultValue = "''") val note: String = "",
    @androidx.room.ColumnInfo(defaultValue = "'once'") val schedule: String = "once",
    @androidx.room.ColumnInfo(defaultValue = "''") val status: String = ""
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String = "🌿",
    val showAtTime: String? = null, // optional "HH:mm" (24-hour) — shown on Home once time is reached
    val sortOrder: Int = 0
)

@Entity(tableName = "study_topics")
data class StudyTopicEntity(
    @PrimaryKey val id: String,
    val topic: String,
    val subject: String,
    val status: String, // "not_started" | "in_progress" | "mastered"
    val notes: String = "",
    val lastStudiedIso: String,
    val createdAtIso: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_sessions",
    foreignKeys = [
        ForeignKey(
            entity = StudyTopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("topicId"), Index("dateIso")]
)
data class StudySessionEntity(
    @PrimaryKey val id: String,
    val topicId: String,
    val dateIso: String,
    val startTime: String = "",
    val durationMinutes: Int,
    val summary: String = "",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "topic_notes",
    foreignKeys = [
        ForeignKey(
            entity = StudyTopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("topicId")]
)
data class TopicNoteEntity(
    @PrimaryKey val id: String,
    val topicId: String,
    val title: String,
    val content: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_resources",
    foreignKeys = [
        ForeignKey(
            entity = StudyTopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("topicId")]
)
data class StudyResourceEntity(
    @PrimaryKey val id: String,
    val topicId: String,
    val title: String,
    val url: String,
    val resourceType: String, // Documentation, Article, Video, PDF, Book, Other
    val description: String = "",
    val createdAtIso: String
)

@Entity(
    tableName = "journal_entries",
    indices = [Index("dateIso")]
)
data class JournalEntryEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val mood: Int, // 1..5
    val content: String,
    val gratitude: String,
    val productivityLevel: Int = 5, // 1..10
    val dayRating: Int = 3, // 1..5
    val win: String = "",
    val happyMoment: String = "",
    val improve: String = "",
    val tomorrowPriority: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pomodoro_sessions",
    indices = [Index("dateIso")]
)
data class PomodoroSessionEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val durationMinutes: Int,
    val label: String,
    val completedAtLabel: String,
    val isStudyTagged: Boolean = false,
    val studyTopicId: String? = null,
    val completedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "time_blocks",
    indices = [Index("dateIso")]
)
data class TimeBlockEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val startTime: String, // HH:mm
    val endTime: String,   // HH:mm
    val title: String,
    val colorHex: String = "#1B4D42",
    val completed: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val timeLabel: String, // HH:mm
    val repeatDaily: Boolean = true,
    val enabled: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_records")
data class StudyRecord(
    @PrimaryKey val id: String,
    val dateIso: String,
    val kind: String,
    val topicId: String,
    val value: String
)

@Entity(tableName = "water_log")
data class WaterLog(@PrimaryKey val dateIso: String, val glasses: Int)

@Entity(
    tableName = "mood_checkins",
    indices = [Index("dateIso")]
)
data class MoodCheckIn(
    @PrimaryKey val id: String,
    val dateIso: String,
    val mood: String, // "energized" | "stressed" | "peaceful" | "uneasy"
    val enteredAtMillis: Long
)
