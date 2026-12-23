package com.zenflow.app.data.local.dao

import com.zenflow.app.data.local.entity.StudyRecord
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.zenflow.app.data.local.entity.RoutineCompletionEntity
import com.zenflow.app.data.local.entity.RoutineEntity
import com.zenflow.app.data.local.entity.RoutineStepEntity
import com.zenflow.app.data.local.entity.StudyResourceEntity
import com.zenflow.app.data.local.entity.StudySessionEntity
import com.zenflow.app.data.local.entity.StudyTopicEntity
import com.zenflow.app.data.local.entity.TopicNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY sortOrder ASC, rowid ASC")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines ORDER BY sortOrder ASC, rowid ASC")
    suspend fun getAllRoutinesOnce(): List<RoutineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: RoutineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutines(routines: List<RoutineEntity>)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutineById(id: String)

    @Query("DELETE FROM routines")
    suspend fun deleteAllRoutines()

    @Query("DELETE FROM routine_steps WHERE period = :period")
    suspend fun deleteStepsForPeriod(period: String)

    @Transaction
    suspend fun deleteRoutineWithSteps(id: String) {
        deleteStepsForPeriod(id)
        deleteRoutineById(id)
    }

    @Query("SELECT * FROM routine_steps ORDER BY sortOrder ASC, rowid ASC")
    fun observeAllSteps(): Flow<List<RoutineStepEntity>>

    @Query("SELECT * FROM routine_completions")
    fun observeAllCompletions(): Flow<List<RoutineCompletionEntity>>

    @Query("SELECT * FROM routine_steps")
    suspend fun getAllStepsOnce(): List<RoutineStepEntity>

    @Query("SELECT * FROM routine_completions")
    suspend fun getAllCompletionsOnce(): List<RoutineCompletionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStep(step: RoutineStepEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSteps(steps: List<RoutineStepEntity>)

    @Query("DELETE FROM routine_steps WHERE id = :id")
    suspend fun deleteStepById(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCompletion(completion: RoutineCompletionEntity)

    @Query("DELETE FROM routine_completions WHERE stepId = :stepId AND dateIso = :dateIso")
    suspend fun deleteCompletion(stepId: String, dateIso: String)

    @Query("SELECT COUNT(*) FROM routine_completions WHERE stepId = :stepId AND dateIso = :dateIso")
    suspend fun isCompleted(stepId: String, dateIso: String): Int

    @Transaction
    suspend fun toggleCompletion(stepId: String, dateIso: String) {
        if (isCompleted(stepId, dateIso) > 0) {
            deleteCompletion(stepId, dateIso)
        } else {
            insertCompletion(RoutineCompletionEntity(stepId, dateIso))
        }
    }

    @Query("DELETE FROM routine_steps")
    suspend fun deleteAllSteps()
}

@Dao
interface StudyDao {
    @Query("SELECT * FROM study_records ORDER BY rowid")
    fun observeRecords(): Flow<List<StudyRecord>>

    @Query("SELECT * FROM study_records ORDER BY rowid")
    suspend fun recordsOnce(): List<StudyRecord>

    @androidx.room.Upsert
    suspend fun saveRecord(record: StudyRecord)

    @Query("DELETE FROM study_records WHERE id = :id")
    suspend fun deleteRecord(id: String)

    @Query("DELETE FROM study_records")
    suspend fun clearRecords()

    @Query("SELECT * FROM study_topics ORDER BY updatedAtMillis DESC, createdAtIso DESC")
    fun observeAllTopics(): Flow<List<StudyTopicEntity>>

    @Query("SELECT * FROM study_topics WHERE id = :topicId")
    fun observeTopicById(topicId: String): Flow<StudyTopicEntity?>

    @Query("SELECT * FROM study_topics WHERE id = :topicId")
    suspend fun getTopicByIdOnce(topicId: String): StudyTopicEntity?

    @Query("SELECT * FROM study_topics")
    suspend fun getAllTopicsOnce(): List<StudyTopicEntity>

    @androidx.room.Upsert
    suspend fun upsertTopic(topic: StudyTopicEntity)

    @Query("DELETE FROM study_topics WHERE id = :id")
    suspend fun deleteTopicById(id: String)

    @Query("DELETE FROM study_topics")
    suspend fun deleteAllTopics()

    // Study Sessions
    @Query("SELECT * FROM study_sessions ORDER BY dateIso DESC, createdAtMillis DESC")
    fun observeAllSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE topicId = :topicId ORDER BY dateIso DESC, createdAtMillis DESC")
    fun observeSessionsForTopic(topicId: String): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions")
    suspend fun getAllSessionsOnce(): List<StudySessionEntity>

    @Query("SELECT MAX(dateIso) FROM study_sessions WHERE topicId = :topicId")
    suspend fun getLatestSessionDateForTopic(topicId: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: StudySessionEntity)

    @Query("DELETE FROM study_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: String)

    @Transaction
    suspend fun saveSessionAndUpdateTopic(session: StudySessionEntity) {
        upsertSession(session)
        val topic = getTopicByIdOnce(session.topicId) ?: return
        val latest = getLatestSessionDateForTopic(session.topicId) ?: session.dateIso
        upsertTopic(
            topic.copy(
                lastStudiedIso = maxOf(topic.lastStudiedIso, latest),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    @Transaction
    suspend fun deleteSessionAndRefreshTopic(sessionId: String, topicId: String) {
        deleteSessionById(sessionId)
        val topic = getTopicByIdOnce(topicId) ?: return
        val latest = getLatestSessionDateForTopic(topicId) ?: topic.createdAtIso
        upsertTopic(
            topic.copy(
                lastStudiedIso = latest,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    // Topic Notes
    @Query("SELECT * FROM topic_notes WHERE topicId = :topicId ORDER BY updatedAtMillis DESC")
    fun observeNotesForTopic(topicId: String): Flow<List<TopicNoteEntity>>

    @Query("SELECT * FROM topic_notes")
    suspend fun getAllNotesOnce(): List<TopicNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: TopicNoteEntity)

    @Query("DELETE FROM topic_notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: String)

    // Resources
    @Query("SELECT * FROM study_resources WHERE topicId = :topicId ORDER BY createdAtIso DESC, rowid DESC")
    fun observeResourcesForTopic(topicId: String): Flow<List<StudyResourceEntity>>

    @Query("SELECT * FROM study_resources")
    suspend fun getAllResourcesOnce(): List<StudyResourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResource(resource: StudyResourceEntity)

    @Query("DELETE FROM study_resources WHERE id = :resourceId")
    suspend fun deleteResourceById(resourceId: String)
}
