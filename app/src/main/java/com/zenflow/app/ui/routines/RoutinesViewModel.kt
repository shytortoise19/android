package com.zenflow.app.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.core.util.localMinutes
import com.zenflow.app.data.local.dao.RoutineDao
import com.zenflow.app.data.local.entity.RoutineEntity
import com.zenflow.app.data.local.entity.RoutineStepEntity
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

data class RoutineStepUi(
    val step: RoutineStepEntity,
    val completedToday: Boolean
)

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
    private val routineDao: RoutineDao
) : ViewModel() {

    val uiState: StateFlow<RoutinesUiState> = combine(
        routineDao.observeRoutines(),
        routineDao.observeAllSteps(),
        routineDao.observeAllCompletions(),
        localMinutes
    ) { routines, steps, completions, now ->
        val today = now.toLocalDate().toString()
        val nowMinutes = now.hour * 60 + now.minute
        val doneTodayIds = completions.filter { it.dateIso == today }.map { it.stepId }.toSet()

        val uiRoutines = routines.map { routine ->
            val routineSteps = steps
                .filter { it.period == routine.id }
                .map { RoutineStepUi(it, it.id in doneTodayIds) }
            val completed = routineSteps.count { it.completedToday }
            val pct = if (routineSteps.isNotEmpty()) {
                ((completed.toFloat() / routineSteps.size) * 100f).roundToInt()
            } else 0
            RoutineUi(
                entity = routine,
                steps = routineSteps,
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
            routineDao.deleteRoutineWithSteps(routineId)
        }
    }

    fun saveStep(routineId: String, editingId: String?, title: String, icon: String) {
        val clean = title.trim().take(80)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val allSteps = routineDao.getAllStepsOnce()
            val existing = editingId?.let { id -> allSteps.firstOrNull { it.id == id } }
            val entity = existing?.copy(title = clean, icon = icon)
                ?: RoutineStepEntity(
                    id = "rt_${routineId}_${UUID.randomUUID()}",
                    period = routineId,
                    title = clean,
                    icon = icon,
                    sortOrder = allSteps.count { it.period == routineId }
                )
            routineDao.upsertStep(entity)
        }
    }

    fun toggleStep(stepId: String, dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            routineDao.toggleCompletion(stepId, dateIso)
        }
    }

    fun deleteStep(stepId: String) {
        viewModelScope.launch {
            routineDao.deleteStepById(stepId)
        }
    }

    fun loadStarterRoutine(routineId: String) {
        viewModelScope.launch {
            val defaults = if (routineId == "night") {
                listOf(
                    "Put away screens 30 mins before bed" to "📵",
                    "Write 1 gratitude note in journal" to "📔",
                    "Prepare clothes & plan for tomorrow" to "🌙"
                )
            } else {
                listOf(
                    "Hydrate with a full glass of water" to "💧",
                    "5 minutes of mindful breathing" to "🧘",
                    "Review top 3 priorities for today" to "☀️"
                )
            }
            val start = routineDao.getAllStepsOnce().count { it.period == routineId }
            val entities = defaults.mapIndexed { idx, (title, icon) ->
                RoutineStepEntity(
                    id = "rt_${routineId}_starter_${idx}_${UUID.randomUUID()}",
                    period = routineId,
                    title = title,
                    icon = icon,
                    sortOrder = start + idx
                )
            }
            routineDao.upsertSteps(entities)
        }
    }
}
