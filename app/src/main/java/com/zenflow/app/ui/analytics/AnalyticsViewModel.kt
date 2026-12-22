package com.zenflow.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.data.local.dao.GoalDao
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.dao.JournalDao
import com.zenflow.app.data.local.dao.PomodoroDao
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.HabitCompletionEntity
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.JournalEntryEntity
import com.zenflow.app.data.local.entity.PomodoroSessionEntity
import com.zenflow.app.domain.analytics.AnalyticsCalculator
import com.zenflow.app.domain.analytics.AnalyticsSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    habitDao: HabitDao,
    goalDao: GoalDao,
    journalDao: JournalDao,
    pomodoroDao: PomodoroDao
) : ViewModel() {

    private val rangeDaysFlow = MutableStateFlow(7)

    val uiState: StateFlow<AnalyticsSummary> = combine(
        rangeDaysFlow,
        habitDao.observeActiveHabits(),
        habitDao.observeAllCompletions(),
        goalDao.observeAllGoals(),
        journalDao.observeAllEntries(),
        pomodoroDao.observeAllSessions(),
        com.zenflow.app.core.util.localDates
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val rangeDays = values[0] as Int
        @Suppress("UNCHECKED_CAST")
        val habits = values[1] as List<HabitEntity>
        @Suppress("UNCHECKED_CAST")
        val habitCompletions = values[2] as List<HabitCompletionEntity>
        @Suppress("UNCHECKED_CAST")
        val goals = values[3] as List<DailyGoalEntity>
        @Suppress("UNCHECKED_CAST")
        val journal = values[4] as List<JournalEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val pomodoro = values[5] as List<PomodoroSessionEntity>

        AnalyticsCalculator.computeAnalytics(
            rangeDays = rangeDays,
            habits = habits,
            habitCompletions = habitCompletions,
            goals = goals,
            journalEntries = journal,
            pomodoroSessions = pomodoro
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AnalyticsCalculator.computeAnalytics(
            rangeDays = 7,
            habits = emptyList(),
            habitCompletions = emptyList(),
            goals = emptyList(),
            journalEntries = emptyList(),
            pomodoroSessions = emptyList()
        )
    )

    fun setRangeDays(days: Int) {
        rangeDaysFlow.value = if (days == 30) 30 else 7
    }
}
