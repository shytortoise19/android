package com.zenflow.app.ui.majortodo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.GoalDao
import com.zenflow.app.data.local.dao.MajorTodoDao
import com.zenflow.app.data.local.dao.ReminderDao
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.MajorTodoEntity
import com.zenflow.app.data.local.entity.ReminderEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject

enum class GoalsScopeTab(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

data class GoalsPageUiState(
    val selectedTab: GoalsScopeTab = GoalsScopeTab.DAILY,
    val selectedDateIso: String = DateUtils.todayIso(),
    val todayIso: String = DateUtils.todayIso(),
    val dateStrip: List<String> = emptyList(),
    val dailyGoals: List<DailyGoalEntity> = emptyList(),
    val scopedTodos: List<MajorTodoEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList()
)

@HiltViewModel
class MajorTodoViewModel @Inject constructor(
    private val goalDao: GoalDao,
    private val majorTodoDao: MajorTodoDao,
    private val reminderDao: ReminderDao
) : ViewModel() {

    private val selectedTabFlow = MutableStateFlow(GoalsScopeTab.DAILY)
    private val selectedDateFlow = MutableStateFlow(DateUtils.todayIso())

    private val dateStrip = buildDateStrip()

    val uiState: StateFlow<GoalsPageUiState> = combine(
        selectedTabFlow,
        selectedDateFlow,
        goalDao.observeAllGoals(),
        majorTodoDao.observeAllTodos(),
        reminderDao.observeAllReminders()
    ) { tab, selectedDateIso, allDailyGoals, allTodos, reminders ->
        val selectedDate = DateUtils.parseIso(selectedDateIso)
        val weekStart = selectedDate.with(DayOfWeek.MONDAY)
        val weekEnd = weekStart.plusDays(6)
        val month = YearMonth.from(selectedDate)

        val dayGoals = allDailyGoals
            .filter { it.dateIso == selectedDateIso }
            .sortedBy { it.completed }

        val scopedTodos = when (tab) {
            GoalsScopeTab.DAILY -> allTodos.filter {
                it.dueDateIso == selectedDateIso
            }
            GoalsScopeTab.WEEKLY -> allTodos.filter { todo ->
                val due = todo.dueDateIso.takeIf { it.isNotBlank() }?.let { DateUtils.parseIso(it) }
                todo.category.equals("weekly", ignoreCase = true) ||
                    (due != null && !due.isBefore(weekStart) && !due.isAfter(weekEnd))
            }
            GoalsScopeTab.MONTHLY -> allTodos.filter { todo ->
                val due = todo.dueDateIso.takeIf { it.isNotBlank() }?.let { DateUtils.parseIso(it) }
                todo.category.equals("monthly", ignoreCase = true) ||
                    todo.category.isBlank() ||
                    (due != null && YearMonth.from(due) == month)
            }
        }.sortedWith(
            compareBy<MajorTodoEntity> { it.completed }
                .thenBy { it.dueDateIso.ifBlank { "9999-99-99" } }
        )

        GoalsPageUiState(
            selectedTab = tab,
            selectedDateIso = selectedDateIso,
            todayIso = DateUtils.todayIso(),
            dateStrip = dateStrip,
            dailyGoals = dayGoals,
            scopedTodos = scopedTodos,
            reminders = reminders
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalsPageUiState(dateStrip = dateStrip))

    fun selectTab(tab: GoalsScopeTab) {
        selectedTabFlow.value = tab
    }

    fun selectDate(dateIso: String) {
        selectedDateFlow.value = dateIso
    }

    fun addGoalOrTask(
        title: String,
        scope: GoalsScopeTab,
        deadlineIso: String,
        enableReminder: Boolean,
        reminderTime: String,
        repeatDaily: Boolean
    ) {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return

        viewModelScope.launch {
            if (scope == GoalsScopeTab.DAILY) {
                goalDao.upsertGoal(
                    DailyGoalEntity(
                        id = "goal_${UUID.randomUUID()}",
                        dateIso = deadlineIso.ifBlank { selectedDateFlow.value },
                        text = cleanTitle,
                        priority = "medium",
                        completed = false
                    )
                )
            } else {
                majorTodoDao.upsertTodo(
                    MajorTodoEntity(
                        id = "mt_${UUID.randomUUID()}",
                        text = cleanTitle,
                        priority = "medium",
                        dueDateIso = deadlineIso.trim(),
                        category = scope.name.lowercase(),
                        completed = false,
                        createdAtIso = DateUtils.todayIso()
                    )
                )
            }

            if (enableReminder) {
                reminderDao.upsertReminder(
                    ReminderEntity(
                        id = "rem_${UUID.randomUUID()}",
                        title = cleanTitle,
                        timeLabel = reminderTime.trim().ifEmpty { "09:00" },
                        repeatDaily = repeatDaily,
                        enabled = true
                    )
                )
            }
        }
    }

    fun toggleDailyGoal(goal: DailyGoalEntity) {
        viewModelScope.launch { goalDao.upsertGoal(goal.copy(completed = !goal.completed)) }
    }

    fun deleteDailyGoal(id: String) {
        viewModelScope.launch { goalDao.deleteGoalById(id) }
    }

    fun toggleTodo(todo: MajorTodoEntity) {
        viewModelScope.launch { majorTodoDao.upsertTodo(todo.copy(completed = !todo.completed)) }
    }

    fun deleteTodo(id: String) {
        viewModelScope.launch { majorTodoDao.deleteTodoById(id) }
    }

    fun toggleReminder(reminder: ReminderEntity) {
        viewModelScope.launch { reminderDao.upsertReminder(reminder.copy(enabled = !reminder.enabled)) }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch { reminderDao.deleteReminderById(id) }
    }

    private fun buildDateStrip(): List<String> {
        val today = LocalDate.now()
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        return (-10L..20L).map { offset -> today.plusDays(offset).format(fmt) }
    }
}
