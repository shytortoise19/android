package com.zenflow.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zenflow.app.data.local.entity.ReminderEntity
import com.zenflow.app.data.local.entity.TimeBlockEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TimeBlockDao {
    @Query("SELECT * FROM time_blocks ORDER BY dateIso, startTime")
    fun observeAll(): Flow<List<TimeBlockEntity>>
    @Query("SELECT * FROM time_blocks")
    suspend fun all(): List<TimeBlockEntity>

    @Query("DELETE FROM time_blocks")
    suspend fun clear()

    @Query("SELECT * FROM time_blocks WHERE dateIso = :dateIso ORDER BY startTime ASC, createdAtMillis ASC")
    fun observeBlocksForDate(dateIso: String): Flow<List<TimeBlockEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlock(block: TimeBlockEntity)

    @Query("DELETE FROM time_blocks WHERE id = :id")
    suspend fun deleteBlockById(id: String)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders")
    suspend fun all(): List<ReminderEntity>

    @Query("DELETE FROM reminders")
    suspend fun clear()

    @Query("SELECT * FROM reminders ORDER BY timeLabel ASC, createdAtMillis ASC")
    fun observeAllReminders(): Flow<List<ReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminderById(id: String)
}
