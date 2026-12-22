package com.zenflow.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Step-by-step upgrades from schema 1 through [ZENFLOW_DATABASE_VERSION].
 * Room must not fall back to wiping the database when a device is one or more versions behind.
 */
object DatabaseMigrations {
    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE journal_entries ADD COLUMN productivityLevel INTEGER NOT NULL DEFAULT 5"
            )
            db.execSQL(
                "ALTER TABLE journal_entries ADD COLUMN win TEXT NOT NULL DEFAULT ''"
            )
            db.execSQL(
                "ALTER TABLE journal_entries ADD COLUMN improve TEXT NOT NULL DEFAULT ''"
            )
            db.execSQL(
                "ALTER TABLE journal_entries ADD COLUMN tomorrowPriority TEXT NOT NULL DEFAULT ''"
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
}
