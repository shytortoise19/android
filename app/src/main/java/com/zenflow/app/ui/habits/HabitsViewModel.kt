package com.zenflow.app.ui.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.domain.analytics.AnalyticsCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import kotlin.math.roundToInt

enum class HabitsSubTab(val label: String) {
    TODAY("Today"),
    WEEKLY("Weekly"),
    OVERALL("Overall")
}

data class HabitItemUi(
    val entity: HabitEntity,
    val completedToday: Boolean,
    val currentStreak: Int,
    val longestStreak: Int,
    val totalCompletions: Int,
    val weeklyPct: Int,
    val last7DaysCompleted: List<Pair<String, Boolean>>
)

data class HabitsUiState(
    val selectedTab: HabitsSubTab = HabitsSubTab.TODAY,
    val todayIso: String = DateUtils.todayIso(),
    val displayDate: String = DateUtils.formatDisplayDate(DateUtils.todayIso()),
    val last7Days: List<String> = DateUtils.lastNDaysIso(7),
    val habits: List<HabitItemUi> = emptyList(),
    val completedTodayCount: Int = 0,
    val totalCount: Int = 0,
    val completionPct: Int = 0,
    val weeklyOverallPct: Int = 0,
    val bestAllTimeStreak: Int = 0,
    val totalAllTimeCompletions: Int = 0,
    val activityMapDays: List<Pair<String, Float>> = emptyList()
)

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val habitDao: HabitDao
) : ViewModel() {

    private val selectedTabFlow = MutableStateFlow(HabitsSubTab.TODAY)

    val uiState: StateFlow<HabitsUiState> = combine(
        habitDao.observeActiveHabits(),
        habitDao.observeAllCompletions(),
        selectedTabFlow
    ) { habits, completions, selectedTab ->
        val today = DateUtils.todayIso()
        val last7 = DateUtils.lastNDaysIso(7, today)
        val last84 = DateUtils.lastNDaysIso(84, today)
        val byHabit = completions.groupBy { it.habitId }
            .mapValues { (_, list) -> list.map { it.dateIso }.toSet() }

        val items = habits.map { habit ->
            val dates = byHabit[habit.id].orEmpty()
            val weekDone = last7.count { it in dates }
            HabitItemUi(
                entity = habit,
                completedToday = today in dates,
                currentStreak = AnalyticsCalculator.calculateCurrentStreak(dates, today),
                longestStreak = AnalyticsCalculator.calculateLongestStreak(dates),
                totalCompletions = dates.size,
                weeklyPct = ((weekDone.toFloat() / 7f) * 100f).roundToInt(),
                last7DaysCompleted = last7.map { day -> day to (day in dates) }
            )
        }

        val doneCount = items.count { it.completedToday }
        val total = items.size
        val pct = if (total > 0) ((doneCount.toFloat() / total) * 100f).roundToInt() else 0

        val totalWeeklyPossible = total * 7
        val totalWeeklyDone = items.sumOf { item -> item.last7DaysCompleted.count { it.second } }
        val weeklyPct = if (totalWeeklyPossible > 0) {
            ((totalWeeklyDone.toFloat() / totalWeeklyPossible) * 100f).roundToInt()
        } else 0

        val activityMap = last84.map { day ->
            if (total == 0) day to 0f
            else {
                val doneOnDay = habits.count { h -> day in byHabit[h.id].orEmpty() }
                day to (doneOnDay.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            }
        }

        HabitsUiState(
            selectedTab = selectedTab,
            todayIso = today,
            displayDate = DateUtils.formatDisplayDate(today),
            last7Days = last7,
            habits = items,
            completedTodayCount = doneCount,
            totalCount = total,
            completionPct = pct,
            weeklyOverallPct = weeklyPct,
            bestAllTimeStreak = items.maxOfOrNull { it.longestStreak } ?: 0,
            totalAllTimeCompletions = items.sumOf { it.totalCompletions },
            activityMapDays = activityMap
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState())

    fun selectTab(tab: HabitsSubTab) {
        selectedTabFlow.value = tab
    }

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
