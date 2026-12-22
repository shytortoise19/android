package com.zenflow.app.ui.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.core.util.dueOn
import com.zenflow.app.core.util.streaks
import com.zenflow.app.worker.HabitAlerts
import java.time.LocalDate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitItemUi(
    val entity: HabitEntity,
    val completedToday: Boolean,
    val currentStreak: Int
)

data class HabitsUiState(
    val todayIso: String = DateUtils.todayIso(),
    val displayDate: String = DateUtils.formatDisplayDate(todayIso),
    val habits: List<HabitItemUi> = emptyList()
) {
    private val date = LocalDate.parse(todayIso)
    val scheduled = habits.filter { it.entity.dueOn(date) }
    val completedTodayCount = scheduled.count { it.completedToday }
    val totalCount = scheduled.size
}

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val habitDao: HabitDao,
    private val alerts: HabitAlerts
) : ViewModel() {
    val uiState: StateFlow<HabitsUiState> = combine(
        habitDao.observeActiveHabits(),
        habitDao.observeAllCompletions(),
        flow {
            while (true) {
                val now = java.time.ZonedDateTime.now()
                emit(now.toLocalDate())
                val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                delay(java.time.Duration.between(now, midnight).toMillis().coerceAtLeast(1))
            }
        }
    ) { habits, completions, date ->
        val today = date.toString()
        val byHabit = completions.groupBy { it.habitId }
        val items = habits.map { habit ->
            val dates = byHabit[habit.id].orEmpty().map { it.dateIso }.toSet()
            HabitItemUi(
                entity = habit,
                completedToday = today in dates,
                currentStreak = habit.streaks(dates, date).first
            )
        }
        HabitsUiState(todayIso = today, habits = items)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState())

    fun saveHabit(habit: HabitEntity, editing: Boolean) {
        viewModelScope.launch {
            if (editing) habitDao.updateHabit(habit) else habitDao.upsertHabit(habit)
            alerts.cancel(habit.id)
            alerts.schedule(habit)
        }
    }

    fun toggleHabit(habitId: String, dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            habitDao.toggleCompletion(habitId, dateIso)
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch {
            habitDao.deleteHabitById(habitId)
            alerts.cancel(habitId)
        }
    }
}
