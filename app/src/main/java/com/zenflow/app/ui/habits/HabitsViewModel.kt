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
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import com.zenflow.app.data.local.entity.HabitTimer
import com.zenflow.app.core.util.*

data class HabitItemUi(
    val entity: HabitEntity,
    val completedToday: Boolean,
    val currentStreak: Int,
    val logged: String? = null
)

data class HabitsUiState(
    val todayIso: String = DateUtils.todayIso(),
    val displayDate: String = DateUtils.formatDisplayDate(todayIso),
    val habits: List<HabitItemUi> = emptyList()
) {
    private val date = LocalDate.parse(todayIso)
    val scheduled = habits.filter { it.entity.dueOn(date) }
}

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val habitDao: HabitDao,
    private val alarm: com.zenflow.app.worker.HabitTimerAlarm,
    private val chime: com.zenflow.app.core.audio.ChimePlayer,
    private val alerts: HabitAlerts
) : ViewModel() {
    val uiState: StateFlow<HabitsUiState> = combine(
        habitDao.observeActiveHabits(),
        habitDao.observeAllCompletions(),
        com.zenflow.app.core.util.localDates
    ) { habits, completions, today ->
        val date = LocalDate.parse(today)
        val byHabit = completions.groupBy { it.habitId }
        val items = habits.map { habit ->
            val dates = byHabit[habit.id].orEmpty().map { it.dateIso }.toSet()
            HabitItemUi(
                entity = habit,
                completedToday = today in dates,
                currentStreak = habit.streaks(dates, date).first,
                logged = byHabit[habit.id]?.firstOrNull { it.dateIso == today }?.let { row ->
                    row.amount?.let { "${it.displayAmount()} ${row.unit}" }
                }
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

    val recording = MutableStateFlow<Pair<HabitEntity, String>?>(null)
    val timers = habitDao.timers().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            timers.collectLatest { rows ->
                val next = rows.filter { it.paused == null }.minByOrNull { it.endsAt }
                    ?: return@collectLatest
                delay((next.endsAt - System.currentTimeMillis()).coerceAtLeast(0))
                val now = System.currentTimeMillis()
                if (habitDao.finishTimer(next.habitId, now) && now - next.endsAt < 60000) {
                    viewModelScope.launch { chime.playCompletionChime() }
                }
            }
        }
    }

    fun history(id: String) = habitDao.history(id)
    fun onDay(id: String, day: String) = habitDao.onDay(id, day)

    fun toggleHabit(habitId: String, dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            val habit = habitDao.habit(habitId) ?: return@launch
            if (habit.tracking == CHECK) habitDao.toggleCompletion(habitId, dateIso)
            else recording.value = habit to (habitDao.timer(habitId)?.day ?: dateIso)
        }
    }

    fun log(habit: HabitEntity, day: String, value: Double?) {
        viewModelScope.launch {
            habitDao.logAmount(habit.id, day, value, habit.unit)
            recording.value = null
        }
    }

    fun finishEarly(timer: HabitTimer) {
        viewModelScope.launch {
            if (habitDao.finishTimer(timer.habitId, System.currentTimeMillis(), timer)) recording.value = null
        }
    }

    fun changeTimer(previous: HabitTimer?, next: HabitTimer?) {
        val id = next?.habitId ?: previous?.habitId ?: return
        viewModelScope.launch {
            if (habitDao.updateTimer(previous, next, id) && next != null && next.paused == null) {
                alarm.schedule(next)
            }
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch {
            habitDao.deleteHabitById(habitId)
            alerts.cancel(habitId)
        }
    }
}
