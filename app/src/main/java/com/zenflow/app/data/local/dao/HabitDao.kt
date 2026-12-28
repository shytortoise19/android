package com.zenflow.app.data.local.dao

import com.zenflow.app.data.local.entity.HabitTimer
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
    suspend fun updateRow(habit: HabitEntity)

    @Transaction
    suspend fun updateHabit(habit: HabitEntity) {
        if (habit.tracking != "timer") clearTimer(habit.id)
        updateRow(habit)
    }

    @Transaction
    suspend fun logAmount(id: String, day: String, amount: Double?, unit: String) {
        if (timer(id) != null || habit(id)?.unit != unit) return
        if (amount == null) deleteCompletion(id, day)
        else saveMeasurement(HabitCompletionEntity(id, day, amount, unit))
    }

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

    @androidx.room.Upsert
    suspend fun saveMeasurement(row: HabitCompletionEntity)

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun habit(id: String): HabitEntity?

    @Query("SELECT * FROM habit_completions WHERE habitId = :id AND dateIso = :day")
    fun onDay(id: String, day: String): Flow<HabitCompletionEntity?>

    @Query("SELECT * FROM habit_completions WHERE habitId = :id ORDER BY dateIso DESC LIMIT 30")
    fun history(id: String): Flow<List<HabitCompletionEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM habit_timers)")
    suspend fun hasTimers(): Boolean

    @Query("SELECT * FROM habit_timers")
    fun timers(): Flow<List<HabitTimer>>

    @Query("SELECT * FROM habit_timers WHERE habitId = :id")
    suspend fun timer(id: String): HabitTimer?

    @androidx.room.Upsert
    suspend fun saveTimer(row: HabitTimer)

    @Query("DELETE FROM habit_timers WHERE habitId = :id")
    suspend fun clearTimer(id: String)

    @Transaction
    suspend fun finishTimer(id: String, now: Long, early: HabitTimer? = null): Boolean {
        val row = timer(id) ?: return false
        if (early == null && (row.paused != null || row.endsAt > now)) return false
        if (early != null && early != row) return false
        val elapsed = row.duration - com.zenflow.app.core.util.remainingHabitTime(row.endsAt, row.duration, row.paused, now)
        if (elapsed < 1000) return false
        if (habit(id)?.tracking == "timer") {
            saveMeasurement(HabitCompletionEntity(id, row.day, elapsed / 60000.0, "min"))
        }
        clearTimer(id)
        return true
    }

    @Transaction
    suspend fun updateTimer(previous: HabitTimer?, next: HabitTimer?, id: String): Boolean {
        if (timer(id) != previous || habit(id)?.tracking != "timer") return false
        if (next == null) clearTimer(id) else saveTimer(next)
        return true
    }

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()
}
