package com.zenflow.app.data.local.dao

import com.zenflow.app.data.local.entity.MoodCheckIn
import com.zenflow.app.data.local.entity.WaterLog
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zenflow.app.data.local.entity.JournalEntryEntity
import com.zenflow.app.data.local.entity.PomodoroSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface JournalDao {
    @Query("SELECT * FROM mood_checkins ORDER BY dateIso DESC, enteredAtMillis DESC")
    fun observeMoodCheckIns(): Flow<List<MoodCheckIn>>

    @Query("SELECT * FROM mood_checkins")
    suspend fun allMoodCheckIns(): List<MoodCheckIn>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMoodCheckIn(row: MoodCheckIn)

    @Query("DELETE FROM mood_checkins WHERE id = :id")
    suspend fun deleteMoodCheckIn(id: String)

    @Query("DELETE FROM mood_checkins")
    suspend fun clearMoodCheckIns()

    @Query("SELECT * FROM water_log")
    fun observeWater(): Flow<List<WaterLog>>

    @Query("SELECT * FROM water_log")
    suspend fun allWater(): List<WaterLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveWater(row: WaterLog)

    @Query("DELETE FROM water_log")
    suspend fun clearWater()

    @Query("SELECT glasses FROM water_log WHERE dateIso = :day")
    suspend fun glasses(day: String): Int?

    @androidx.room.Transaction
    suspend fun changeWater(day: String, delta: Int) {
        saveWater(WaterLog(day, ((glasses(day) ?: 0) + delta).coerceAtLeast(0)))
    }

    @Query("SELECT * FROM journal_entries ORDER BY dateIso DESC, updatedAtMillis DESC")
    fun observeAllEntries(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE dateIso = :dateIso ORDER BY updatedAtMillis DESC LIMIT 1")
    fun observeEntryForDate(dateIso: String): Flow<JournalEntryEntity?>

    @Query("SELECT * FROM journal_entries")
    suspend fun getAllEntriesOnce(): List<JournalEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: JournalEntryEntity)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteEntryById(id: String)

    @Query("DELETE FROM journal_entries")
    suspend fun deleteAllEntries()
}

@Dao
interface PomodoroDao {
    @Query("SELECT * FROM pomodoro_sessions ORDER BY completedAtMillis DESC")
    fun observeAllSessions(): Flow<List<PomodoroSessionEntity>>

    @Query("SELECT * FROM pomodoro_sessions WHERE dateIso = :dateIso ORDER BY completedAtMillis DESC")
    fun observeSessionsForDate(dateIso: String): Flow<List<PomodoroSessionEntity>>

    @Query("SELECT * FROM pomodoro_sessions")
    suspend fun getAllSessionsOnce(): List<PomodoroSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: PomodoroSessionEntity)

    @Query("DELETE FROM pomodoro_sessions")
    suspend fun deleteAllSessions()
}
