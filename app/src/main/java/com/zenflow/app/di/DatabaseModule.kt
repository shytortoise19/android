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
            .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14)
            .addCallback(DEFAULT_ROUTINES_CALLBACK)
            .build()
    }

    private val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE major_todos ADD COLUMN status TEXT NOT NULL DEFAULT ''")
            db.execSQL("CREATE TABLE named_lists (name TEXT NOT NULL PRIMARY KEY)")
            db.execSQL("INSERT OR IGNORE INTO named_lists SELECT DISTINCT category FROM major_todos WHERE trim(category) <> ''")
            db.execSQL("""CREATE TABLE money_entries (id TEXT NOT NULL PRIMARY KEY,
                day TEXT NOT NULL, amount TEXT NOT NULL, currency TEXT NOT NULL,
                income INTEGER NOT NULL, category TEXT NOT NULL, note TEXT NOT NULL)""")
        }
    }

    private val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE habits ADD COLUMN tracking TEXT NOT NULL DEFAULT 'check'")
            db.execSQL("ALTER TABLE habits ADD COLUMN unit TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE habits ADD COLUMN target REAL NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE habit_completions ADD COLUMN amount REAL")
            db.execSQL("ALTER TABLE habit_completions ADD COLUMN unit TEXT")
            db.execSQL("""CREATE TABLE habit_timers (habitId TEXT NOT NULL PRIMARY KEY,
                day TEXT NOT NULL, duration INTEGER NOT NULL, endsAt INTEGER NOT NULL, paused INTEGER,
                FOREIGN KEY(habitId) REFERENCES habits(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
        }
    }

    private val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""CREATE TABLE books (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL,
                author TEXT NOT NULL, page INTEGER NOT NULL, pages INTEGER NOT NULL,
                notes TEXT NOT NULL, finished INTEGER NOT NULL)""")
        }
    }

    private val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE habits ADD COLUMN routineId TEXT")
            db.execSQL("ALTER TABLE habits ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE INDEX index_habits_routineId ON habits(routineId)")
            db.execSQL(
                """
                INSERT OR IGNORE INTO habits (id, name, icon, colorHex, createdAt, isArchived, schedule, routineTags, reminderTime, routineId, sortOrder)
                SELECT id, title, icon, '#7CA378', date('now'), 0, 'daily', '', NULL, period, sortOrder FROM routine_steps
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO habit_completions (habitId, dateIso)
                SELECT stepId, dateIso FROM routine_completions
                WHERE stepId IN (SELECT id FROM habits)
                """.trimIndent()
            )
            db.execSQL("DROP TABLE IF EXISTS routine_completions")
            db.execSQL("DROP TABLE IF EXISTS routine_steps")
        }
    }

    private val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE daily_goals ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE daily_goals ADD COLUMN deadlineIso TEXT")
            db.execSQL("ALTER TABLE major_todos ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE major_todos ADD COLUMN schedule TEXT NOT NULL DEFAULT 'once'")
        }
    }

    private val DEFAULT_ROUTINES_CALLBACK = object : androidx.room.RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            seedDefaultRoutines(db)
        }
    }

    private fun seedDefaultRoutines(db: SupportSQLiteDatabase) {
        db.execSQL("INSERT OR IGNORE INTO routines (id, name, icon, showAtTime, sortOrder) VALUES ('morning', 'Morning', '☀️', NULL, 0)")
        db.execSQL("INSERT OR IGNORE INTO routines (id, name, icon, showAtTime, sortOrder) VALUES ('night', 'Night', '🌙', NULL, 1)")
    }

    private val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE routines (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, icon TEXT NOT NULL, showAtTime TEXT, sortOrder INTEGER NOT NULL)"
            )
            seedDefaultRoutines(db)
        }
    }

    private val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE mood_checkins (id TEXT NOT NULL PRIMARY KEY, dateIso TEXT NOT NULL, mood TEXT NOT NULL, enteredAtMillis INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX index_mood_checkins_dateIso ON mood_checkins(dateIso)")
        }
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
