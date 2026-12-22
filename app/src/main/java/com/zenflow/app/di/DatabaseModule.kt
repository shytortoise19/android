package com.zenflow.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zenflow.app.data.local.ZenFlowDatabase
import com.zenflow.app.data.local.dao.GoalDao
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.dao.JournalDao
import com.zenflow.app.data.local.dao.MajorTodoDao
import com.zenflow.app.data.local.dao.PomodoroDao
import com.zenflow.app.data.local.dao.ReminderDao
import com.zenflow.app.data.local.dao.RoutineDao
import com.zenflow.app.data.local.dao.StudyDao
import com.zenflow.app.data.local.dao.TimeBlockDao
import com.zenflow.app.data.local.preferences.UserPreferencesRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideZenFlowDatabase(
        @ApplicationContext context: Context,
        preferencesRepository: UserPreferencesRepository
    ): ZenFlowDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = preferencesRepository.getOrCreateDatabasePassphrase()
        val factory = SupportOpenHelperFactory(passphrase)
        return Room.databaseBuilder(
            context,
            ZenFlowDatabase::class.java,
            "zenflow_encrypted.db"
        )
            .openHelperFactory(factory)
            // Deliberately no destructive fallback: an unknown version must fail visibly
            // rather than silently deleting the user's encrypted journal data.
            .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
            .build()
    }

    private val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE water_log (dateIso TEXT NOT NULL PRIMARY KEY, glasses INTEGER NOT NULL)")
        }
    }

    private val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE study_records (id TEXT NOT NULL PRIMARY KEY, dateIso TEXT NOT NULL, kind TEXT NOT NULL, topicId TEXT NOT NULL, value TEXT NOT NULL)")
        }
    }

    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE habits ADD COLUMN schedule TEXT NOT NULL DEFAULT 'daily'")
            db.execSQL("ALTER TABLE habits ADD COLUMN routineTags TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE habits ADD COLUMN reminderTime TEXT")
        }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN dayRating INTEGER NOT NULL DEFAULT 3")
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN happyMoment TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE pomodoro_sessions ADD COLUMN isStudyTagged INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE pomodoro_sessions ADD COLUMN studyTopicId TEXT")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS time_blocks (
                    id TEXT NOT NULL PRIMARY KEY,
                    dateIso TEXT NOT NULL,
                    startTime TEXT NOT NULL,
                    endTime TEXT NOT NULL,
                    title TEXT NOT NULL,
                    colorHex TEXT NOT NULL,
                    completed INTEGER NOT NULL,
                    createdAtMillis INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_time_blocks_dateIso ON time_blocks(dateIso)")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS reminders (
                    id TEXT NOT NULL PRIMARY KEY,
                    title TEXT NOT NULL,
                    timeLabel TEXT NOT NULL,
                    repeatDaily INTEGER NOT NULL,
                    enabled INTEGER NOT NULL,
                    createdAtMillis INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE study_topics ADD COLUMN updatedAtMillis INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS study_sessions (
                    id TEXT NOT NULL PRIMARY KEY,
                    topicId TEXT NOT NULL,
                    dateIso TEXT NOT NULL,
                    startTime TEXT NOT NULL,
                    durationMinutes INTEGER NOT NULL,
                    summary TEXT NOT NULL,
                    notes TEXT NOT NULL,
                    createdAtMillis INTEGER NOT NULL,
                    FOREIGN KEY(topicId) REFERENCES study_topics(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_study_sessions_topicId ON study_sessions(topicId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_study_sessions_dateIso ON study_sessions(dateIso)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS topic_notes (
                    id TEXT NOT NULL PRIMARY KEY,
                    topicId TEXT NOT NULL,
                    title TEXT NOT NULL,
                    content TEXT NOT NULL,
                    createdAtMillis INTEGER NOT NULL,
                    updatedAtMillis INTEGER NOT NULL,
                    FOREIGN KEY(topicId) REFERENCES study_topics(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_topic_notes_topicId ON topic_notes(topicId)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS study_resources (
                    id TEXT NOT NULL PRIMARY KEY,
                    topicId TEXT NOT NULL,
                    title TEXT NOT NULL,
                    url TEXT NOT NULL,
                    resourceType TEXT NOT NULL,
                    description TEXT NOT NULL,
                    createdAtIso TEXT NOT NULL,
                    FOREIGN KEY(topicId) REFERENCES study_topics(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_study_resources_topicId ON study_resources(topicId)")
        }
    }

    @Provides fun provideHabitDao(db: ZenFlowDatabase): HabitDao = db.habitDao()
    @Provides fun provideGoalDao(db: ZenFlowDatabase): GoalDao = db.goalDao()
    @Provides fun provideMajorTodoDao(db: ZenFlowDatabase): MajorTodoDao = db.majorTodoDao()
    @Provides fun provideRoutineDao(db: ZenFlowDatabase): RoutineDao = db.routineDao()
    @Provides fun provideStudyDao(db: ZenFlowDatabase): StudyDao = db.studyDao()
    @Provides fun provideJournalDao(db: ZenFlowDatabase): JournalDao = db.journalDao()
    @Provides fun providePomodoroDao(db: ZenFlowDatabase): PomodoroDao = db.pomodoroDao()
    @Provides fun provideTimeBlockDao(db: ZenFlowDatabase): TimeBlockDao = db.timeBlockDao()
    @Provides fun provideReminderDao(db: ZenFlowDatabase): ReminderDao = db.reminderDao()
}
