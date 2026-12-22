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

    @Test fun recoveredTimeIsBounded() {
        assertEquals(60000L, remainingMillis(3000000, 2940000, 3000))
        assertEquals(0L, remainingMillis(3000000, 3000010, 3000))
        assertEquals(10000L, remainingMillis(3000000, 0, 10))
    }
}
