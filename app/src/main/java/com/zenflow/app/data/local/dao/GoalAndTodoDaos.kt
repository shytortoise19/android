package com.zenflow.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.MajorTodoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Query("SELECT * FROM daily_goals ORDER BY createdAtMillis ASC")
    fun observeAllGoals(): Flow<List<DailyGoalEntity>>

    @Query("SELECT * FROM daily_goals WHERE dateIso = :dateIso ORDER BY createdAtMillis ASC")
    fun observeGoalsForDate(dateIso: String): Flow<List<DailyGoalEntity>>

    @Query("SELECT * FROM daily_goals")
    suspend fun getAllGoalsOnce(): List<DailyGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: DailyGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: List<DailyGoalEntity>)

    @Query("DELETE FROM daily_goals WHERE id = :id")
    suspend fun deleteGoalById(id: String)

    @Query("DELETE FROM daily_goals")
    suspend fun deleteAllGoals()
}

@Dao
interface MajorTodoDao {
    @Query("SELECT * FROM major_todos")
    fun observeAllTodos(): Flow<List<MajorTodoEntity>>

    @Query("SELECT * FROM major_todos")
    suspend fun getAllTodosOnce(): List<MajorTodoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTodo(todo: MajorTodoEntity)

    @Query("DELETE FROM major_todos WHERE id = :id")
    suspend fun deleteTodoById(id: String)

    @Query("DELETE FROM major_todos")
    suspend fun deleteAllTodos()
}
