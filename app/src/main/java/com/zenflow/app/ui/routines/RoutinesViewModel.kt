package com.zenflow.app.ui.routines

import com.zenflow.app.core.util.displayAmount

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.core.util.dueOn
import com.zenflow.app.core.util.localMinutes
import com.zenflow.app.core.util.streaks
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.dao.RoutineDao
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.RoutineEntity
import com.zenflow.app.worker.HabitAlerts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * A routine step IS a [HabitEntity] linked via [HabitEntity.routineId].
 */
data class RoutineStepUi(
    val habit: HabitEntity,
    val completedToday: Boolean,
    val currentStreak: Int = 0,
    val measurement: String? = null
) {
    val title get() = habit.name + (measurement?.let { " · $it" } ?: when (habit.tracking) {
        "amount" -> " · ${habit.unit}"
        "timer" -> " · timer"
        else -> ""
    })
}

data class RoutineUi(
    val entity: RoutineEntity,
    val steps: List<RoutineStepUi>,
    val completedCount: Int,
    val percent: Int
) {
    val isComplete: Boolean get() = steps.isNotEmpty() && completedCount == steps.size

    fun isDueOnHome(nowMinutesOfDay: Int): Boolean =
        isRoutineDueAt(entity.showAtTime, nowMinutesOfDay)
}

fun isRoutineDueAt(showAtTime: String?, nowMinutesOfDay: Int): Boolean {
    if (showAtTime.isNullOrBlank()) return false
    val parsed = runCatching { LocalTime.parse(showAtTime) }.getOrNull() ?: return false
    val targetMinutes = parsed.hour * 60 + parsed.minute
    return nowMinutesOfDay >= targetMinutes
}

data class RoutinesUiState(
    val todayIso: String = DateUtils.todayIso(),
    val nowMinutesOfDay: Int = LocalDateTime.now().let { it.hour * 60 + it.minute },
    val routines: List<RoutineUi> = emptyList()
)

@HiltViewModel
class RoutinesViewModel @Inject constructor(
    private val routineDao: RoutineDao,
    private val habitDao: HabitDao,
    private val alerts: HabitAlerts
) : ViewModel() {

    val uiState: StateFlow<RoutinesUiState> = combine(
        routineDao.observeRoutines(),
        habitDao.observeActiveHabits(),
        habitDao.observeAllCompletions(),
        localMinutes
    ) { routines, habits, completions, now ->
        val todayDate = now.toLocalDate()
        val today = todayDate.toString()
        val nowMinutes = now.hour * 60 + now.minute
        val completionsByHabit = completions.groupBy { it.habitId }

        val uiRoutines = routines.map { routine ->
            val routineHabits = habits
                .filter { it.routineId == routine.id && (it.createdAt.take(10) <= today || it.dueOn(todayDate)) }
                .sortedWith(compareBy<HabitEntity> { it.sortOrder }.thenBy { it.createdAt })
                .map { habit ->
                    val dates = completionsByHabit[habit.id].orEmpty().map { it.dateIso }.toSet()
                    RoutineStepUi(
                        habit = habit,
                        completedToday = today in dates,
                        measurement = completionsByHabit[habit.id]?.firstOrNull { it.dateIso == today }?.let { log ->
                            log.amount?.let { "${it.displayAmount()} ${log.unit}" }
                        },
                        currentStreak = habit.streaks(dates, todayDate).first
                    )
                }
            val completed = routineHabits.count { it.completedToday }
            val pct = if (routineHabits.isNotEmpty()) {
                ((completed.toFloat() / routineHabits.size) * 100f).roundToInt()
            } else 0
            RoutineUi(
                entity = routine,
                steps = routineHabits,
                completedCount = completed,
                percent = pct
            )
        }

        RoutinesUiState(
            todayIso = today,
            nowMinutesOfDay = nowMinutes,
            routines = uiRoutines
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutinesUiState())

    fun saveRoutine(editingId: String?, name: String, icon: String, showAtTime: String?) {
        val clean = name.trim().take(50)
        if (clean.isEmpty()) return
        val cleanTime = showAtTime?.trim()?.takeIf {
            it.length == 5 && runCatching { LocalTime.parse(it) }.isSuccess
        }
        viewModelScope.launch {
            val all = routineDao.getAllRoutinesOnce()
            val existing = editingId?.let { id -> all.firstOrNull { it.id == id } }
            val entity = existing?.copy(name = clean, icon = icon, showAtTime = cleanTime)
                ?: RoutineEntity(
                    id = "routine_${UUID.randomUUID()}",
                    name = clean,
                    icon = icon,
                    showAtTime = cleanTime,
                    sortOrder = (all.maxOfOrNull { it.sortOrder } ?: -1) + 1
                )
            routineDao.upsertRoutine(entity)
        }
    }

    fun deleteRoutine(routineId: String) {
        viewModelScope.launch {
            // Keep habits and their completion history intact — just unlink them from the routine.
            routineDao.deleteRoutineAndUnlinkHabits(routineId)
        }
    }

    fun saveStep(routineId: String, editingId: String?, title: String, icon: String, tracking: com.zenflow.app.ui.habits.Tracking) {
        val clean = title.trim().take(60)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val allHabits = habitDao.getAllHabitsOnce()
            val existing = editingId?.let { id -> allHabits.firstOrNull { it.id == id } }
            if (existing != null) {
                val updated = tracking.applyTo(existing).copy(name = clean, icon = icon, routineId = routineId)
                habitDao.updateHabit(updated)
                alerts.cancel(updated.id)
                alerts.schedule(updated)
            } else {
                val created = HabitEntity(
                    id = "habit_${UUID.randomUUID()}",
                    name = clean,
                    icon = icon,
                    colorHex = "#7CA378",
                    createdAt = DateUtils.todayIso(),
                    schedule = "daily",
                    routineId = routineId,
                    sortOrder = allHabits.count { it.routineId == routineId }
                )
                habitDao.upsertHabit(tracking.applyTo(created))
                alerts.schedule(created)
            }
        }
    }

    fun deleteStep(habitId: String) {
        viewModelScope.launch {
            habitDao.deleteHabitById(habitId)
            alerts.cancel(habitId)
        }
    }

    fun loadStarterRoutine(routineId: String) {
        viewModelScope.launch {
            val defaults = if (routineId == "night") {
                listOf(
                    "Put away screens 30 mins before bed" to "sticker:sleep",
                    "Write 1 gratitude note in journal" to "sticker:write",
                    "Read a few pages" to "sticker:book"
                )
            } else {
                listOf(
                    "Hydrate with a full glass of water" to "sticker:water",
                    "5 minutes of mindful breathing" to "sticker:meditate",
                    "Review top 3 priorities for today" to "sticker:sun"
                )
            }
            val all = habitDao.getAllHabitsOnce()
            val start = all.count { it.routineId == routineId }
            val today = DateUtils.todayIso()
            defaults.forEachIndexed { idx, (title, stickerKey) ->
                habitDao.upsertHabit(
                    HabitEntity(
                        id = "habit_${routineId}_starter_${idx}_${UUID.randomUUID()}",
                        name = title,
                        icon = stickerKey,
                        colorHex = "#7CA378",
                        createdAt = today,
                        schedule = "daily",
                        routineId = routineId,
                        sortOrder = start + idx
                    )
                )
            }
        }
    }
}
