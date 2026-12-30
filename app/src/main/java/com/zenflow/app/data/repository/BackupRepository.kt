package com.zenflow.app.data.repository

import com.zenflow.app.data.local.entity.StudyRecord
import com.zenflow.app.data.local.entity.TimeBlockEntity
import com.zenflow.app.data.local.entity.ReminderEntity
import kotlinx.serialization.json.jsonObject
import androidx.room.withTransaction
import com.zenflow.app.data.local.ZenFlowDatabase
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.HabitCompletionEntity
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.JournalEntryEntity
import com.zenflow.app.data.local.entity.MajorTodoEntity
import com.zenflow.app.data.local.entity.PomodoroSessionEntity
import com.zenflow.app.data.local.entity.RoutineEntity
import com.zenflow.app.data.local.entity.StudyResourceEntity
import com.zenflow.app.data.local.entity.StudySessionEntity
import com.zenflow.app.data.local.entity.StudyTopicEntity
import com.zenflow.app.data.local.entity.TopicNoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Exports and imports ZenFlow data in the same JSON schema as the original web app
 * so existing users can migrate their `zenflow-backup-*.json` directly into Android.
 */
@Singleton
class BackupRepository @Inject constructor(
    private val alerts: com.zenflow.app.worker.HabitAlerts,
    private val database: ZenFlowDatabase
) {
    val restoreGeneration = kotlinx.coroutines.flow.MutableStateFlow(0)
    private val json = BackupFormat.json

    suspend fun exportJson(): String = database.withTransaction { snapshot() }

    private suspend fun snapshot(): String {
        val habits = database.habitDao().getAllHabitsOnce()
        val habitCompletions = database.habitDao().getAllCompletionsOnce()
            .groupBy { it.habitId }

        val goals = database.goalDao().getAllGoalsOnce()
        val todos = database.majorTodoDao().getAllTodosOnce()
        val routineList = database.routineDao().getAllRoutinesOnce()

        val studyTopics = database.studyDao().getAllTopicsOnce()
        val studySessions = database.studyDao().getAllSessionsOnce()
        val topicNotes = database.studyDao().getAllNotesOnce()
        val studyResources = database.studyDao().getAllResourcesOnce()
        val journal = database.journalDao().getAllEntriesOnce()
        val pomodoro = database.pomodoroDao().getAllSessionsOnce()

        val dto = ZenFlowBackupDto(
            schemaVersion = 12,
            lists = database.notebookDao().allLists(),
            money = database.notebookDao().allEntries(),
            books = database.bookDao().all(),
            water = database.journalDao().allWater().associate { it.dateIso to it.glasses },
            moodCheckIns = database.journalDao().allMoodCheckIns().map {
                MoodCheckInDto(it.id, it.dateIso, it.mood, it.enteredAtMillis)
            },
            timeBlocks = database.timeBlockDao().all().map {
                BlockDto(it.id, it.dateIso, it.startTime, it.endTime, it.title, it.colorHex, it.completed, it.createdAtMillis)
            },
            reminders = database.reminderDao().all().map {
                ReminderDto(it.id, it.title, it.timeLabel, it.repeatDaily, it.enabled, it.createdAtMillis)
            },
            studyRecords = database.studyDao().recordsOnce().map {
                StudyRecordDto(it.id, it.dateIso, it.kind, it.topicId, it.value)
            },
            habits = habits.map {
                HabitBackupDto(
                    id = it.id,
                    name = it.name,
                    icon = it.icon,
                    color = it.colorHex,
                    createdAt = it.createdAt,
                    archived = it.isArchived,
                    schedule = it.schedule,
                    routineTags = it.routineTags,
                    reminderTime = it.reminderTime,
                    routineId = it.routineId,
                    sortOrder = it.sortOrder,
                    tracking = it.tracking, unit = it.unit, target = it.target,
                    measurements = habitCompletions[it.id].orEmpty().mapNotNull { row ->
                        val amount = row.amount ?: return@mapNotNull null
                        row.dateIso to MeasurementDto(amount, requireNotNull(row.unit))
                    }.toMap(),
                    completions = habitCompletions[it.id].orEmpty().map { row -> row.dateIso }
                )
            },
            goals = goals.map {
                GoalBackupDto(
                    id = it.id,
                    date = it.dateIso,
                    text = it.text,
                    priority = it.priority,
                    completed = it.completed,
                    note = it.note,
                    deadlineIso = it.deadlineIso
                )
            },
            majorTodos = todos.map {
                MajorTodoBackupDto(
                    id = it.id,
                    text = it.text,
                    priority = it.priority,
                    dueDate = it.dueDateIso,
                    category = it.category,
                    status = it.status,
                    completed = it.completed,
                    createdAt = it.createdAtIso,
                    note = it.note,
                    schedule = it.schedule
                )
            },
            routines = RoutinesBackupDto(),
            customRoutines = routineList.map { r ->
                CustomRoutineBackupDto(
                    id = r.id,
                    name = r.name,
                    icon = r.icon,
                    showAtTime = r.showAtTime,
                    sortOrder = r.sortOrder
                )
            },
            studyTopics = studyTopics.map {
                StudyTopicBackupDto(
                    id = it.id,
                    topic = it.topic,
                    subject = it.subject,
                    status = it.status,
                    notes = it.notes,
                    lastStudied = it.lastStudiedIso,
                    createdAt = it.createdAtIso
                )
            },
            studySessions = studySessions.map {
                StudySessionBackupDto(
                    id = it.id,
                    topicId = it.topicId,
                    dateIso = it.dateIso,
                    startTime = it.startTime,
                    durationMinutes = it.durationMinutes,
                    summary = it.summary,
                    notes = it.notes,
                    createdAtMillis = it.createdAtMillis
                )
            },
            topicNotes = topicNotes.map {
                TopicNoteBackupDto(
                    id = it.id,
                    topicId = it.topicId,
                    title = it.title,
                    content = it.content,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            },
            studyResources = studyResources.map {
                StudyResourceBackupDto(
                    id = it.id,
                    topicId = it.topicId,
                    title = it.title,
                    url = it.url,
                    resourceType = it.resourceType,
                    description = it.description,
                    createdAtIso = it.createdAtIso
                )
            },
            journal = journal.map {
                JournalBackupDto(
                    id = it.id,
                    date = it.dateIso,
                    mood = it.mood.coerceIn(1, 5),
                    content = it.content,
                    gratitude = it.gratitude,
                    productivityLevel = it.productivityLevel.coerceIn(1, 10),
                    win = it.win,
                    improve = it.improve,
                    tomorrowPriority = it.tomorrowPriority,
                    dayRating = it.dayRating,
                    happyMoment = it.happyMoment
                )
            },
            pomodoro = pomodoro.map {
                PomodoroBackupDto(
                    id = it.id,
                    date = it.dateIso,
                    duration = it.durationMinutes,
                    label = it.label,
                    completedAt = it.completedAtLabel,
                    isStudyTagged = it.isStudyTagged,
                    studyTopicId = it.studyTopicId
                )
            }
        )
        return json.encodeToString(dto)
    }

    fun preview(raw: String): String {
        val dto = BackupFormat.validate(raw)
        val legacy = if (dto.schemaVersion < 4) " Older format. Existing time blocks and reminders will stay." else ""
        return "Replace local data with ${dto.money.size} financial entries, ${dto.lists.size} lists, ${dto.books.size} books, ${dto.habits.size} habits, ${dto.goals.size + dto.majorTodos.size} tasks, " +
            "${dto.journal.size} journal entries, ${dto.moodCheckIns.size} mood check-ins, ${dto.water.size} water logs, ${dto.studySessions.size} study sessions, " +
            "${dto.timeBlocks.size} blocks and ${dto.reminders.size} reminders? A private recovery copy will be saved.$legacy"
    }

    suspend fun importJson(rawJson: String, saveRecovery: (String) -> Unit) = withContext(Dispatchers.IO) {
        val dto = BackupFormat.validate(rawJson)
        val oldHabits = database.habitDao().getAllHabitsOnce()
        database.withTransaction {
            if (database.habitDao().hasTimers()) throw HabitTimerInProgress()
            val before = snapshot()
            BackupFormat.validate(before, allowEmpty = true)
            saveRecovery(before)
            val notebook = database.notebookDao()
            if (dto.schemaVersion >= 12) {
                notebook.clearMoney()
                notebook.clearLists()
                dto.money.forEach { notebook.save(it) }
                dto.lists.forEach { notebook.addList(it) }
            }
            dto.majorTodos.map { it.category }.filter { it.isNotBlank() }.distinct().forEach {
                notebook.addList(com.zenflow.app.data.local.dao.NamedList(it))
            }
            if (dto.schemaVersion >= 10) {
                database.bookDao().clear()
                dto.books.forEach { database.bookDao().save(it) }
            }
            if (dto.schemaVersion >= 6) {
                database.journalDao().clearMoodCheckIns()
                dto.moodCheckIns.forEach {
                    database.journalDao().saveMoodCheckIn(
                        com.zenflow.app.data.local.entity.MoodCheckIn(it.id, it.dateIso, it.mood, it.enteredAtMillis)
                    )
                }
            }
            if (dto.schemaVersion >= 5) {
                database.journalDao().clearWater()
                dto.water.forEach { (day, count) ->
                    database.journalDao().saveWater(com.zenflow.app.data.local.entity.WaterLog(day, count))
                }
            }
            if (dto.schemaVersion >= 4) {
                database.timeBlockDao().clear()
                database.reminderDao().clear()
                dto.timeBlocks.forEach {
                    database.timeBlockDao().upsertBlock(TimeBlockEntity(it.id, it.date, it.start, it.end,
                        it.title, it.color, it.done, it.created))
                }
                dto.reminders.forEach {
                    database.reminderDao().upsertReminder(ReminderEntity(it.id, it.title, it.time, it.repeat,
                        it.enabled, it.created))
                }
            }
            database.habitDao().deleteAllHabits()
            database.goalDao().deleteAllGoals()
            database.majorTodoDao().deleteAllTodos()
            database.routineDao().deleteAllRoutines()
            database.studyDao().deleteAllTopics()
            database.studyDao().clearRecords()
            dto.studyRecords.forEach {
                database.studyDao().saveRecord(StudyRecord(it.id, it.dateIso, it.kind, it.topicId, it.value))
            }
            database.journalDao().deleteAllEntries()
            database.pomodoroDao().deleteAllSessions()

            val todayIso = java.time.LocalDate.now().toString()
            if (dto.schemaVersion >= 7) {
                dto.customRoutines.forEach { r ->
                    val safeTime = r.showAtTime?.takeIf { value ->
                        value.length == 5 && runCatching { java.time.LocalTime.parse(value) }.isSuccess
                    }
                    database.routineDao().upsertRoutine(
                        RoutineEntity(
                            id = r.id,
                            name = r.name,
                            icon = r.icon,
                            showAtTime = safeTime,
                            sortOrder = r.sortOrder
                        )
                    )
                }
            } else {
                database.routineDao().upsertRoutines(
                    listOf(
                        RoutineEntity("morning", "Morning", "☀️", null, 0),
                        RoutineEntity("night", "Night", "🌙", null, 1)
                    )
                )
            }

            dto.habits.forEach { h ->
                database.habitDao().upsertHabit(
                    HabitEntity(
                        id = h.id,
                        name = h.name,
                        icon = h.icon,
                        colorHex = h.color,
                        isArchived = h.archived,
                        schedule = h.schedule,
                        routineTags = h.routineTags,
                        reminderTime = h.reminderTime?.takeIf { value ->
                            value.length == 5 && runCatching { java.time.LocalTime.parse(value) }.isSuccess
                        },
                        createdAt = h.createdAt,
                        routineId = h.routineId,
                        tracking = h.tracking, unit = h.unit, target = h.target,
                        sortOrder = h.sortOrder
                    )
                )
                h.completions.distinct().forEach { dateIso ->
                    val log = h.measurements[dateIso]
                    database.habitDao().insertCompletion(HabitCompletionEntity(h.id, dateIso, log?.amount, log?.unit))
                }
            }

            // Migrate legacy routine steps (v1–v8 backups) directly into unified habits table
            if (dto.schemaVersion in 7..8) {
                dto.customRoutines.forEach { r ->
                    r.steps.forEachIndexed { idx, step ->
                        database.habitDao().upsertHabit(
                            HabitEntity(
                                id = step.id,
                                name = step.title,
                                icon = step.icon,
                                colorHex = "#7CA378",
                                createdAt = todayIso,
                                schedule = "daily",
                                routineId = r.id,
                                sortOrder = idx
                            )
                        )
                        step.completions.distinct().forEach { dateIso ->
                            database.habitDao().insertCompletion(HabitCompletionEntity(step.id, dateIso))
                        }
                    }
                }
            } else if (dto.schemaVersion < 7) {
                listOf("morning" to dto.routines.morning, "night" to dto.routines.night).forEach { (period, steps) ->
                    steps.forEachIndexed { idx, step ->
                        database.habitDao().upsertHabit(
                            HabitEntity(
                                id = step.id,
                                name = step.title,
                                icon = step.icon,
                                colorHex = "#7CA378",
                                createdAt = todayIso,
                                schedule = "daily",
                                routineId = period,
                                sortOrder = idx
                            )
                        )
                        step.completions.distinct().forEach { dateIso ->
                            database.habitDao().insertCompletion(HabitCompletionEntity(step.id, dateIso))
                        }
                    }
                }
            }

            database.goalDao().upsertGoals(
                dto.goals.map { g ->
                    DailyGoalEntity(
                        id = g.id,
                        dateIso = g.date,
                        text = g.text,
                        priority = g.priority,
                        completed = g.completed,
                        note = g.note,
                        deadlineIso = g.deadlineIso?.takeIf { it.isNotBlank() }
                    )
                }
            )

            dto.majorTodos.forEach { t ->
                database.majorTodoDao().upsertTodo(
                    MajorTodoEntity(
                        id = t.id,
                        text = t.text,
                        priority = t.priority,
                        dueDateIso = t.dueDate,
                        category = t.category,
                        status = t.status,
                        completed = t.completed,
                        createdAtIso = t.createdAt,
                        note = t.note,
                        schedule = t.schedule.ifBlank { "once" }
                    )
                )
            }

            // Goals & todos imported below (routines & legacy steps already migrated into habits)

            dto.studyTopics.forEach { s ->
                database.studyDao().upsertTopic(
                    StudyTopicEntity(
                        id = s.id,
                        topic = s.topic,
                        subject = s.subject,
                        status = s.status,
                        notes = s.notes,
                        lastStudiedIso = s.lastStudied,
                        createdAtIso = s.createdAt
                    )
                )
            }

            dto.studySessions.forEach { ss ->
                database.studyDao().upsertSession(
                    StudySessionEntity(
                        id = ss.id,
                        topicId = ss.topicId,
                        dateIso = ss.dateIso,
                        startTime = ss.startTime,
                        durationMinutes = ss.durationMinutes,
                        summary = ss.summary,
                        notes = ss.notes,
                        createdAtMillis = ss.createdAtMillis
                    )
                )
            }

            dto.topicNotes.forEach { note ->
                database.studyDao().upsertNote(
                    TopicNoteEntity(
                        id = note.id,
                        topicId = note.topicId,
                        title = note.title,
                        content = note.content,
                        createdAtMillis = note.createdAtMillis,
                        updatedAtMillis = note.updatedAtMillis
                    )
                )
            }

            dto.studyResources.forEach { res ->
                database.studyDao().upsertResource(
                    StudyResourceEntity(
                        id = res.id,
                        topicId = res.topicId,
                        title = res.title,
                        url = res.url,
                        resourceType = res.resourceType,
                        description = res.description,
                        createdAtIso = res.createdAtIso
                    )
                )
            }

            dto.journal.forEach { j ->
                database.journalDao().upsertEntry(
                    JournalEntryEntity(
                        id = j.id,
                        dateIso = j.date,
                        mood = j.mood.coerceIn(1, 5),
                        content = j.content,
                        gratitude = j.gratitude,
                        productivityLevel = j.productivityLevel.coerceIn(1, 10),
                        win = j.win,
                        improve = j.improve,
                        tomorrowPriority = j.tomorrowPriority,
                        dayRating = j.dayRating.coerceIn(1, 5),
                        happyMoment = j.happyMoment
                    )
                )
            }

            dto.pomodoro.forEach { p ->
                database.pomodoroDao().insertSession(
                    PomodoroSessionEntity(
                        id = p.id,
                        dateIso = p.date,
                        durationMinutes = p.duration,
                        label = p.label,
                        completedAtLabel = p.completedAt,
                        isStudyTagged = p.isStudyTagged,
                        studyTopicId = p.studyTopicId
                    )
                )
            }
        }
        restoreGeneration.value += 1
        oldHabits.forEach { alerts.cancel(it.id) }
        database.habitDao().getAllHabitsOnce().forEach { alerts.schedule(it) }
    }
}

class HabitTimerInProgress : IllegalStateException()
