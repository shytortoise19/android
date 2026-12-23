package com.zenflow.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.zenflow.app.data.local.entity.HabitCompletionEntity
import com.zenflow.app.data.local.entity.HabitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE isArchived = 0 ORDER BY createdAt ASC, rowid ASC")
    fun observeActiveHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits")
    suspend fun getAllHabitsOnce(): List<HabitEntity>

    @Query("SELECT * FROM habit_completions")
    fun observeAllCompletions(): Flow<List<HabitCompletionEntity>>

    @Query("SELECT * FROM habit_completions")
    suspend fun getAllCompletionsOnce(): List<HabitCompletionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(habit: HabitEntity)

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteHabitById(id: String)

    @Query("UPDATE habits SET routineId = NULL WHERE routineId = :routineId")
    suspend fun unlinkRoutine(routineId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCompletion(completion: HabitCompletionEntity)

    @Query("DELETE FROM habit_completions WHERE habitId = :habitId AND dateIso = :dateIso")
    suspend fun deleteCompletion(habitId: String, dateIso: String)

    @Query("SELECT COUNT(*) FROM habit_completions WHERE habitId = :habitId AND dateIso = :dateIso")
    suspend fun isCompletedOnDate(habitId: String, dateIso: String): Int

    @Transaction
    suspend fun toggleCompletion(habitId: String, dateIso: String) {
        if (isCompletedOnDate(habitId, dateIso) > 0) {
            deleteCompletion(habitId, dateIso)
        } else {
            insertCompletion(HabitCompletionEntity(habitId, dateIso))
        }
    }

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()
}
