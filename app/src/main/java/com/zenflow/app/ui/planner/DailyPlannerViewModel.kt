package com.zenflow.app.ui.planner

import com.zenflow.app.core.util.inJournalWindow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import com.zenflow.app.core.util.localDates
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.core.util.priorityRank
import com.zenflow.app.core.util.taskDueOn
import com.zenflow.app.data.local.dao.GoalDao
import com.zenflow.app.data.local.dao.MajorTodoDao
import com.zenflow.app.data.local.dao.TimeBlockDao
import com.zenflow.app.data.repository.GoogleCalendarEvent
import com.zenflow.app.data.repository.GoogleCalendarRepository
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.MajorTodoEntity
import com.zenflow.app.data.local.entity.TimeBlockEntity
import com.zenflow.app.ui.majortodo.PlannerTask
import com.zenflow.app.ui.majortodo.TaskDraft
import androidx.room.withTransaction
import com.zenflow.app.data.local.ZenFlowDatabase
import java.time.LocalDate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject
import kotlin.math.roundToInt

data class UpcomingEventUi(
    val title: String,
    val dateLabel: String,
    val timeLabel: String,
    val isReminder: Boolean = false
)

data class DailyPlannerUiState(
    val todayIso: String = DateUtils.todayIso(),
    val displayDate: String = DateUtils.formatDisplayDate(DateUtils.todayIso()),
    val todayGoals: List<DailyGoalEntity> = emptyList(),
    val todayTasks: List<PlannerTask> = emptyList(),
    val uncarriedYesterdayGoals: List<DailyGoalEntity> = emptyList(),
    val completedGoalsCount: Int = 0,
    val totalGoalsCount: Int = 0,
    val goalPct: Int = 0,
    val bannerDismissed: Boolean = false,
    val timeBlocks: List<TimeBlockEntity> = emptyList(),
    val calendarEvents: List<GoogleCalendarEvent> = emptyList(),
    val calendarConnected: Boolean = false,
    val calendarSyncing: Boolean = false,
    val calendarError: String? = null,
    val upcomingEvent: UpcomingEventUi? = null,
)

@HiltViewModel
class DailyPlannerViewModel @Inject constructor(
    private val db: ZenFlowDatabase,
    private val goalDao: GoalDao,
    private val majorTodoDao: MajorTodoDao,
    private val timeBlockDao: TimeBlockDao,
    private val calendarRepository: GoogleCalendarRepository,
) : ViewModel() {

    private val bannerDismissed = MutableStateFlow(false)
    private var calendarDate = ""
    private val calendarEvents = MutableStateFlow<List<GoogleCalendarEvent>>(emptyList())
    private val calendarConnected = MutableStateFlow(false)
    private val calendarSyncing = MutableStateFlow(false)
    private val calendarError = MutableStateFlow<String?>(null)

    fun syncCalendar(accessToken: String) {
        if (accessToken.isBlank()) return
        viewModelScope.launch {
            calendarSyncing.value = true
            calendarError.value = null
            try {
                calendarDate = DateUtils.todayIso()
                calendarEvents.value = calendarRepository.getEvents(accessToken, calendarDate)
                calendarConnected.value = true
            } catch (error: Exception) {
                calendarError.value = error.message ?: "Couldn't sync Google Calendar."
            } finally {
                calendarSyncing.value = false
            }
        }
    }

    fun disconnectCalendar() {
        calendarEvents.value = emptyList()
        calendarConnected.value = false
        calendarError.value = null
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val plannerState = localDates.flatMapLatest { today ->
        combine(
            goalDao.observeAllGoals(),
            majorTodoDao.observeAllTodos(),
            bannerDismissed,
            timeBlockDao.observeBlocksForDate(today),
            com.zenflow.app.core.util.localMinutes
        ) { allGoals, allTodos, dismissed, blocks, now ->
        val yesterday = DateUtils.yesterdayIso(today)
        val todayDate = LocalDate.parse(today)

        val todayGoals = allGoals
            .filter { it.dateIso == today }
            .sortedWith(compareBy<DailyGoalEntity> { it.completed }.thenBy { priorityRank(it.priority) }.thenBy { it.text.lowercase() })

        val dueRecurringOrUndated = allTodos.filter {
            it.dueDateIso == today || taskDueOn(it.schedule, todayDate)
        }

        val combinedTasks = (todayGoals.map { g ->
            PlannerTask(
                id = g.id,
                title = g.text,
                date = g.dateIso,
                priority = g.priority,
                done = g.completed,
                note = g.note,
                deadline = g.deadlineIso,
                goal = g
            )
        } + dueRecurringOrUndated.map { t ->
            PlannerTask(
                id = t.id,
                title = t.text,
                date = t.dueDateIso,
                priority = t.priority,
                done = t.completed,
                note = t.note,
                deadline = t.dueDateIso.takeIf { it.isNotBlank() },
                schedule = t.schedule,
                todo = t
            )
        }).sortedWith(
            compareBy<PlannerTask> { it.done }
                .thenBy { priorityRank(it.priority) }
                .thenBy { it.title.lowercase() }
        )

        val todayNormalized = todayGoals.map { it.text.trim().lowercase() }.toSet()
        val uncarried = allGoals.filter {
            it.dateIso == yesterday && !it.completed && it.text.trim().lowercase() !in todayNormalized
        }

        val done = combinedTasks.count { it.done }
        val total = combinedTasks.size
        val pct = if (total > 0) ((done.toFloat() / total) * 100f).roundToInt() else 0

        val nowHhMm = "%02d:%02d".format(now.hour, now.minute)
        val sortedBlocks = blocks.sortedBy { it.startTime }
        val nextBlock = sortedBlocks.firstOrNull { !it.completed && it.endTime > nowHhMm }

        val upcoming = when {
            nextBlock != null -> UpcomingEventUi(
                title = nextBlock.title,
                dateLabel = DateUtils.formatDisplayDate(today),
                timeLabel = "${nextBlock.startTime} – ${nextBlock.endTime}",
                isReminder = false
            )
            else -> null
        }

        DailyPlannerUiState(
            todayIso = today,
            displayDate = DateUtils.formatDisplayDate(today),
            todayGoals = todayGoals,
            todayTasks = combinedTasks,
            uncarriedYesterdayGoals = uncarried,
            completedGoalsCount = done,
            totalGoalsCount = total,
            goalPct = pct,
            bannerDismissed = dismissed,
            timeBlocks = sortedBlocks,
            upcomingEvent = upcoming,
        )
        }
    }

    val uiState: StateFlow<DailyPlannerUiState> = combine(
        plannerState, calendarEvents, calendarConnected, calendarSyncing, calendarError
    ) { planner, events, connected, syncing, error ->
        planner.copy(
            calendarEvents = if (planner.todayIso == calendarDate) events else emptyList(),
            calendarConnected = connected && planner.todayIso == calendarDate,
            calendarSyncing = syncing,
            calendarError = error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DailyPlannerUiState())

    // Daily Goals
    fun saveGoal(editingId: String?, text: String, priority: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val existing = if (editingId != null) {
                goalDao.getAllGoalsOnce().firstOrNull { it.id == editingId }
            } else null
            goalDao.upsertGoal(
                existing?.copy(text = clean, priority = priority)
                    ?: DailyGoalEntity(
                        id = "goal_${UUID.randomUUID()}",
                        dateIso = DateUtils.todayIso(),
                        text = clean,
                        priority = priority,
                        completed = false
                    )
            )
        }
    }

    fun saveDraft(old: PlannerTask?, draft: TaskDraft) {
        val id = old?.id ?: UUID.randomUUID().toString()
        val isRecurringOrUndated = draft.mode in setOf("undated", "daily", "weekly", "monthly")
        viewModelScope.launch {
            db.withTransaction {
                if (old?.block != null && draft.startTime == null) timeBlockDao.deleteBlockById(id)
                if (old?.goal != null && (draft.startTime != null || isRecurringOrUndated)) goalDao.deleteGoalById(id)
                if (old?.todo != null && !isRecurringOrUndated) majorTodoDao.deleteTodoById(id)
                when {
                    draft.startTime != null && draft.endTime != null -> timeBlockDao.upsertBlock(
                        TimeBlockEntity(
                            id = id,
                            dateIso = draft.dateIso.ifBlank { DateUtils.todayIso() },
                            startTime = draft.startTime,
                            endTime = draft.endTime,
                            title = draft.title,
                            colorHex = old?.block?.colorHex ?: "#405D48",
                            completed = old?.done ?: false
                        )
                    )
                    isRecurringOrUndated -> majorTodoDao.upsertTodo(
                        MajorTodoEntity(
                            id = id,
                            text = draft.title,
                            priority = draft.priority,
                            dueDateIso = draft.deadlineIso.orEmpty(),
                            category = old?.todo?.category.orEmpty(),
                            status = old?.todo?.status.orEmpty(),
                            completed = old?.done ?: false,
                            createdAtIso = old?.todo?.createdAtIso ?: DateUtils.todayIso(),
                            note = draft.note,
                            schedule = draft.schedule
                        )
                    )
                    else -> goalDao.upsertGoal(
                        DailyGoalEntity(
                            id = id,
                            dateIso = draft.dateIso.ifBlank { DateUtils.todayIso() },
                            text = draft.title,
                            priority = draft.priority,
                            completed = old?.done ?: false,
                            createdAtMillis = old?.goal?.createdAtMillis ?: System.currentTimeMillis(),
                            note = draft.note,
                            deadlineIso = draft.deadlineIso
                        )
                    )
                }
            }
        }
    }

    fun toggleTask(task: PlannerTask, done: Boolean) {
        viewModelScope.launch {
            when {
                task.block != null -> timeBlockDao.upsertBlock(task.block.copy(completed = done))
                task.goal != null -> goalDao.upsertGoal(task.goal.copy(completed = done))
                task.todo != null -> majorTodoDao.upsertTodo(task.todo.copy(completed = done))
            }
        }
    }

    fun deleteTask(task: PlannerTask) {
        viewModelScope.launch {
            when {
                task.block != null -> timeBlockDao.deleteBlockById(task.id)
                task.goal != null -> goalDao.deleteGoalById(task.id)
                else -> majorTodoDao.deleteTodoById(task.id)
            }
        }
    }

    fun toggleGoal(goal: DailyGoalEntity) {
        viewModelScope.launch { goalDao.upsertGoal(goal.copy(completed = !goal.completed)) }
    }

    fun deleteGoal(id: String) {
        viewModelScope.launch { goalDao.deleteGoalById(id) }
    }

    fun carryOverOne(goal: DailyGoalEntity) {
        viewModelScope.launch {
            goalDao.upsertGoal(
                DailyGoalEntity(
                    id = "goal_${UUID.randomUUID()}",
                    dateIso = DateUtils.todayIso(),
                    text = goal.text,
                    priority = goal.priority,
                    completed = false
                )
            )
        }
    }

    fun carryOverAll() {
        val list = uiState.value.uncarriedYesterdayGoals
        if (list.isEmpty()) return
        viewModelScope.launch {
            val today = DateUtils.todayIso()
            goalDao.upsertGoals(
                list.map {
                    DailyGoalEntity(
                        id = "goal_${UUID.randomUUID()}",
                        dateIso = today,
                        text = it.text,
                        priority = it.priority,
                        completed = false
                    )
                }
            )
        }
    }

    fun dismissBanner() {
        bannerDismissed.value = true
    }

    // Time Blocks
    fun addTimeBlock(title: String, startTime: String, endTime: String, colorHex: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            timeBlockDao.upsertBlock(
                TimeBlockEntity(
                    id = "tb_${UUID.randomUUID()}",
                    dateIso = DateUtils.todayIso(),
                    startTime = startTime.trim().ifEmpty { "09:00" },
                    endTime = endTime.trim().ifEmpty { "10:00" },
                    title = cleanTitle,
                    colorHex = colorHex
                )
            )
        }
    }

    fun toggleTimeBlock(block: TimeBlockEntity) {
        viewModelScope.launch {
            timeBlockDao.upsertBlock(block.copy(completed = !block.completed))
        }
    }

    fun deleteTimeBlock(id: String) {
        viewModelScope.launch { timeBlockDao.deleteBlockById(id) }
    }

}
