package com.zenflow.app.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.RoutineDao
import com.zenflow.app.data.local.entity.RoutineStepEntity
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

data class RoutineStepUi(
    val step: RoutineStepEntity,
    val completedToday: Boolean
)

data class RoutinesUiState(
    val activePeriod: String = "morning",
    val morningSteps: List<RoutineStepUi> = emptyList(),
    val nightSteps: List<RoutineStepUi> = emptyList(),
    val morningPct: Int = 0,
    val nightPct: Int = 0
)

@HiltViewModel
class RoutinesViewModel @Inject constructor(
    private val routineDao: RoutineDao
) : ViewModel() {

    private val activePeriodFlow = MutableStateFlow("morning")

    val uiState: StateFlow<RoutinesUiState> = combine(
        routineDao.observeAllSteps(),
        routineDao.observeAllCompletions(),
        activePeriodFlow,
        com.zenflow.app.core.util.localDates
    ) { steps, completions, period, today ->
        val doneTodayIds = completions.filter { it.dateIso == today }.map { it.stepId }.toSet()

        val morning = steps.filter { it.period == "morning" }
            .map { RoutineStepUi(it, it.id in doneTodayIds) }
        val night = steps.filter { it.period == "night" }
            .map { RoutineStepUi(it, it.id in doneTodayIds) }

        val morningPct = if (morning.isNotEmpty()) {
            ((morning.count { it.completedToday }.toFloat() / morning.size) * 100f).roundToInt()
        } else 0
        val nightPct = if (night.isNotEmpty()) {
            ((night.count { it.completedToday }.toFloat() / night.size) * 100f).roundToInt()
        } else 0

        RoutinesUiState(
            activePeriod = period,
            morningSteps = morning,
            nightSteps = night,
            morningPct = morningPct,
            nightPct = nightPct
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutinesUiState())

    fun selectPeriod(period: String) {
        activePeriodFlow.value = period
    }

    fun saveStep(editingId: String?, title: String, icon: String) {
        val clean = title.trim().take(80)
        if (clean.isEmpty()) return
        val period = activePeriodFlow.value
        viewModelScope.launch {
            val existing = if (editingId != null) {
                routineDao.getAllStepsOnce().firstOrNull { it.id == editingId }
            } else null

            val entity = existing?.copy(title = clean, icon = icon)
                ?: RoutineStepEntity(
                    id = "rt_${period}_${UUID.randomUUID()}",
                    period = period,
                    title = clean,
                    icon = icon,
                    sortOrder = routineDao.getAllStepsOnce().count { it.period == period }
                )
            routineDao.upsertStep(entity)
        }
    }

    fun toggleStep(stepId: String) {
        viewModelScope.launch {
            routineDao.toggleCompletion(stepId, DateUtils.todayIso())
        }
    }

    fun deleteStep(stepId: String) {
        viewModelScope.launch {
            routineDao.deleteStepById(stepId)
        }
    }

    fun loadStarterRoutine(period: String) {
        viewModelScope.launch {
            val defaults = if (period == "morning") {
                listOf(
                    "Hydrate with a full glass of water" to "💧",
                    "5 minutes of mindful breathing" to "🧘",
                    "Review top 3 priorities for today" to "☀️"
                )
            } else {
                listOf(
                    "Put away screens 30 mins before bed" to "📵",
                    "Write 1 gratitude note in journal" to "📔",
                    "Prepare clothes & plan for tomorrow" to "🌙"
                )
            }
            val entities = defaults.mapIndexed { idx, (title, icon) ->
                RoutineStepEntity(
                    id = "rt_${period}_starter_${idx}_${UUID.randomUUID()}",
                    period = period,
                    title = title,
                    icon = icon,
                    sortOrder = idx
                )
            }
            routineDao.upsertSteps(entities)
        }
    }
}
