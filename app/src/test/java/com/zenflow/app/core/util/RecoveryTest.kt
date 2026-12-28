package com.zenflow.app.core.util

import com.zenflow.app.core.security.BackupCipher
import com.zenflow.app.data.repository.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class RecoveryTest {
    private val sample = ZenFlowBackupDto(4,
        timeBlocks = listOf(BlockDto("b","2026-01-01","09:00","10:00","Read","#fff",false,1L)),
        reminders = listOf(ReminderDto("r","Maths","08:00",true,true,2L)),
        journal = listOf(JournalBackupDto("j","2026-01-01", content = "private note")))

    @Test fun bookBackupAndValidation() {
        val book = com.zenflow.app.data.local.dao.Book("one", "Reading", page = 7, pages = 20, notes = "Chapter 2")
        val dto = ZenFlowBackupDto(10, books = listOf(book))
        val json = BackupFormat.json
        assertEquals(dto, BackupFormat.validate(json.encodeToString(dto)))
        listOf(book.copy(page = 21), book.copy(page = -1), book.copy(title = " ")).forEach { bad ->
            assertTrue(runCatching {
                BackupFormat.validate(json.encodeToString(dto.copy(books = listOf(bad))))
            }.isFailure)
        }
    }

    @Test fun invalidRestoreRejected() {
        val json = BackupFormat.json
        for (raw in listOf("{}", "{", json.encodeToString(ZenFlowBackupDto(4)),
            json.encodeToString(sample.copy(schemaVersion = 99)),
            json.encodeToString(sample.copy(journal = sample.journal + sample.journal)))) {
            assertTrue(runCatching { BackupFormat.validate(raw) }.isFailure)
        }
    }

    @Test fun protectedRoundTrip() {
        val raw = BackupFormat.json.encodeToString(sample)
        val pass = "test backup phrase"
        val bytes = BackupCipher.seal(raw, pass)
        assertFalse(bytes.decodeToString().contains("private note"))
        assertEquals(sample, BackupFormat.validate(BackupCipher.open(bytes, pass)))
        assertTrue(runCatching { BackupCipher.open(bytes, "wrong password") }.isFailure)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        assertTrue(runCatching { BackupCipher.open(bytes, pass) }.isFailure)
    }

    @Test fun waterLogsRoundTripWithoutCreatingJournalEntries() {
        val json = BackupFormat.json
        val backup = ZenFlowBackupDto(5, water = mapOf("2026-01-01" to 9, "2026-01-02" to 2))
        assertEquals(backup, BackupFormat.validate(json.encodeToString(backup)))
        assertTrue(BackupFormat.validate(json.encodeToString(sample).replace("\"water\": {},", "")).water.isEmpty())
        for (invalid in listOf(mapOf("2026-01-01" to -1), mapOf("2026-02-30" to 1))) {
            val raw = json.encodeToString(backup.copy(water = invalid))
            assertTrue(runCatching { BackupFormat.validate(raw) }.isFailure)
        }
    }

    @Test fun moodCheckInsRoundTripWithTimestamp() {
        val json = BackupFormat.json
        val backup = ZenFlowBackupDto(
            6,
            moodCheckIns = listOf(
                MoodCheckInDto("m1", "2026-12-23", "energized", 1798039511000L),
                MoodCheckInDto("m2", "2026-12-23", "peaceful", 1798043111000L)
            )
        )
        assertEquals(backup, BackupFormat.validate(json.encodeToString(backup)))
        assertTrue(BackupFormat.validate(json.encodeToString(sample).replace("\"moodCheckIns\": [],", "")).moodCheckIns.isEmpty())
        val v5 = ZenFlowBackupDto(5, water = mapOf("2026-12-23" to 3))
        assertTrue(BackupFormat.validate(json.encodeToString(v5)).moodCheckIns.isEmpty())
        for (bad in listOf(
            MoodCheckInDto("m1", "2026-12-23", "unknown", 10L),
            MoodCheckInDto("m1", "2026-12-23", "peaceful", -1L),
            MoodCheckInDto("m1", "2026-02-30", "uneasy", 10L),
            MoodCheckInDto("", "2026-12-23", "stressed", 10L)
        )) {
            val raw = json.encodeToString(backup.copy(moodCheckIns = listOf(bad)))
            assertTrue(runCatching { BackupFormat.validate(raw) }.isFailure)
        }
    }

    @Test fun customRoutinesRoundTripWithShowTime() {
        val json = BackupFormat.json
        val backup = ZenFlowBackupDto(
            7,
            customRoutines = listOf(
                CustomRoutineBackupDto(
                    id = "rt_custom_1",
                    name = "Evening Wind-Down",
                    icon = "🍵",
                    showAtTime = "21:30",
                    sortOrder = 0,
                    steps = listOf(RoutineStepBackupDto("s1", "Herbal tea", "🍵", listOf("2026-12-23")))
                )
            )
        )
        assertEquals(backup, BackupFormat.validate(json.encodeToString(backup)))
        assertTrue(BackupFormat.validate(json.encodeToString(sample).replace("\"customRoutines\": [],", "")).customRoutines.isEmpty())
        val v6 = ZenFlowBackupDto(6, moodCheckIns = listOf(MoodCheckInDto("m1", "2026-12-23", "peaceful", 10L)))
        assertTrue(BackupFormat.validate(json.encodeToString(v6)).customRoutines.isEmpty())
        for (bad in listOf(
            backup.customRoutines.first().copy(name = "  "),
            backup.customRoutines.first().copy(showAtTime = "25:99"),
            backup.customRoutines.first().copy(id = "")
        )) {
            val raw = json.encodeToString(backup.copy(customRoutines = listOf(bad)))
            assertTrue(runCatching { BackupFormat.validate(raw) }.isFailure)
        }
    }

    @Test fun routineHomeTimeVisibility() {
        assertFalse(com.zenflow.app.ui.routines.isRoutineDueAt(null, 12 * 60))
        assertFalse(com.zenflow.app.ui.routines.isRoutineDueAt("", 12 * 60))
        assertFalse(com.zenflow.app.ui.routines.isRoutineDueAt("bad", 12 * 60))
        assertFalse(com.zenflow.app.ui.routines.isRoutineDueAt("07:30", 7 * 60 + 29))
        assertTrue(com.zenflow.app.ui.routines.isRoutineDueAt("07:30", 7 * 60 + 30))
        assertTrue(com.zenflow.app.ui.routines.isRoutineDueAt("07:30", 21 * 60))
    }

    @Test fun taskPriorityAndScheduleHelpers() {
        assertTrue(priorityRank("high") < priorityRank("medium"))
        assertTrue(priorityRank("medium") < priorityRank("low"))
        assertTrue(validTaskSchedule("once"))
        assertTrue(validTaskSchedule("daily"))
        assertTrue(validTaskSchedule("weekly:1,3,5"))
        assertTrue(validTaskSchedule("monthly:31"))
        assertFalse(validTaskSchedule("weekly:0,8"))
        assertFalse(validTaskSchedule("monthly:32"))

        val wed = java.time.LocalDate.of(2026, 12, 23) // Wednesday = 3
        assertTrue(taskDueOn("daily", wed))
        assertTrue(taskDueOn("weekly:1,3", wed))
        assertFalse(taskDueOn("weekly:1,5", wed))
        assertTrue(taskDueOn("monthly:23", wed))
        assertFalse(taskDueOn("once", wed))
    }

    @Test fun backupV8PreservesNotesDeadlinesAndSchedules() {
        val json = BackupFormat.json
        val backup = ZenFlowBackupDto(
            8,
            goals = listOf(GoalBackupDto("g1", "2026-12-23", "Submit draft", "high", false, "Include appendix", "2026-12-28")),
            majorTodos = listOf(MajorTodoBackupDto("t1", "Weekly review", "medium", "", "", false, "2026-12-23", "Check goals", "weekly:1,3"))
        )
        assertEquals(backup, BackupFormat.validate(json.encodeToString(backup)))
        val badSchedule = json.encodeToString(backup.copy(majorTodos = listOf(backup.majorTodos.first().copy(schedule = "yearly:1"))))
        assertTrue(runCatching { BackupFormat.validate(badSchedule) }.isFailure)
    }

    @Test fun backupV9LinksHabitsToRoutines() {
        val json = BackupFormat.json
        val backup = ZenFlowBackupDto(
            9,
            customRoutines = listOf(CustomRoutineBackupDto("morning", "Morning", "☀️", "07:00", 0)),
            habits = listOf(
                HabitBackupDto("h1", "Drink water", "sticker:water", "#7CA378", "2026-12-23", false, "daily", "", null, "morning", 0, listOf("2026-12-23"))
            )
        )
        assertEquals(backup, BackupFormat.validate(json.encodeToString(backup)))
    }

    @Test fun recoveredTimeIsBounded() {
        assertEquals(60000L, remainingMillis(3000000, 2940000, 3000))
        assertEquals(0L, remainingMillis(3000000, 3000010, 3000))
        assertEquals(10000L, remainingMillis(3000000, 0, 10))
    }
}
