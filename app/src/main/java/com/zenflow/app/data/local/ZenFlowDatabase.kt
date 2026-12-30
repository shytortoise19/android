package com.zenflow.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.zenflow.app.data.local.dao.GoalDao
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.dao.JournalDao
import com.zenflow.app.data.local.dao.MajorTodoDao
import com.zenflow.app.data.local.dao.PomodoroDao
import com.zenflow.app.data.local.dao.ReminderDao
import com.zenflow.app.data.local.dao.RoutineDao
import com.zenflow.app.data.local.dao.StudyDao
import com.zenflow.app.data.local.dao.TimeBlockDao
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.HabitCompletionEntity
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.JournalEntryEntity
import com.zenflow.app.data.local.entity.MajorTodoEntity
import com.zenflow.app.data.local.entity.PomodoroSessionEntity
import com.zenflow.app.data.local.entity.ReminderEntity
import com.zenflow.app.data.local.entity.StudyResourceEntity
import com.zenflow.app.data.local.entity.StudySessionEntity
import com.zenflow.app.data.local.entity.StudyTopicEntity
import com.zenflow.app.data.local.entity.TimeBlockEntity
import com.zenflow.app.data.local.entity.TopicNoteEntity

@Database(
    entities = [
        HabitEntity::class,
        HabitCompletionEntity::class,
        com.zenflow.app.data.local.entity.HabitTimer::class,
        DailyGoalEntity::class,
        MajorTodoEntity::class,
        com.zenflow.app.data.local.entity.RoutineEntity::class,
        com.zenflow.app.data.local.dao.Book::class,
        StudyTopicEntity::class,
        com.zenflow.app.data.local.entity.StudyRecord::class,
        StudySessionEntity::class,
        TopicNoteEntity::class,
        StudyResourceEntity::class,
        JournalEntryEntity::class,
        com.zenflow.app.data.local.entity.WaterLog::class,
        com.zenflow.app.data.local.entity.MoodCheckIn::class,
        PomodoroSessionEntity::class,
        TimeBlockEntity::class,
        com.zenflow.app.data.local.dao.NamedList::class,
        com.zenflow.app.data.local.dao.MoneyEntry::class,
        ReminderEntity::class
    ],
    version = 14,
    exportSchema = true
)
abstract class ZenFlowDatabase : RoomDatabase() {
    abstract fun notebookDao(): com.zenflow.app.data.local.dao.NotebookDao
    abstract fun bookDao(): com.zenflow.app.data.local.dao.BookDao
    abstract fun habitDao(): HabitDao
    abstract fun goalDao(): GoalDao
    abstract fun majorTodoDao(): MajorTodoDao
    abstract fun routineDao(): RoutineDao
    abstract fun studyDao(): StudyDao
    abstract fun journalDao(): JournalDao
    abstract fun pomodoroDao(): PomodoroDao
    abstract fun timeBlockDao(): TimeBlockDao
    abstract fun reminderDao(): ReminderDao
}
