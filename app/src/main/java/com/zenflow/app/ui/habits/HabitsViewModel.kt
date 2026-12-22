package com.zenflow.app.ui.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.domain.analytics.AnalyticsCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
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
    val completedTodayCount = habits.count { it.completedToday }
    val totalCount = habits.size
}

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val habitDao: HabitDao
) : ViewModel() {
    val uiState: StateFlow<HabitsUiState> = combine(
        habitDao.observeActiveHabits(),
        habitDao.observeAllCompletions()
    ) { habits, completions ->
        val today = DateUtils.todayIso()
        val byHabit = completions.groupBy { it.habitId }
        val items = habits.map { habit ->
            val dates = byHabit[habit.id].orEmpty().map { it.dateIso }.toSet()
            HabitItemUi(
                entity = habit,
                completedToday = today in dates,
                currentStreak = AnalyticsCalculator.calculateCurrentStreak(dates, today)
            )
        }
        HabitsUiState(todayIso = today, habits = items)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState())

    fun saveHabit(editingId: String?, name: String, icon: String, colorHex: String) {
        val cleanName = name.trim().take(60)
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val existing = if (editingId != null) {
                habitDao.getAllHabitsOnce().firstOrNull { it.id == editingId }
            } else null

            val entity = existing?.copy(
                name = cleanName,
                icon = icon,
                colorHex = colorHex
            ) ?: HabitEntity(
                id = "habit_${UUID.randomUUID()}",
                name = cleanName,
                icon = icon,
                colorHex = colorHex,
                createdAt = DateUtils.todayIso()
            )
            habitDao.upsertHabit(entity)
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
        }
    }
}
