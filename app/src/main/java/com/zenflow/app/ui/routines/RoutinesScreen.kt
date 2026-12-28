package com.zenflow.app.ui.routines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesScreen(viewModel: RoutinesViewModel, habits: com.zenflow.app.ui.habits.HabitsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val expandedIds = remember { mutableStateMapOf<String, Boolean>() }
    var routineEditorId by rememberSaveable { mutableStateOf<String?>(null) }
    var stepEditorTarget by remember { mutableStateOf<Pair<String, HabitEntity?>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Your routines", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Tap a routine to expand its steps. Set a time to show it on Home.",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZenTextMuted
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .padding(end = 1.dp, bottom = 2.dp)
                        .notebookShadow(cornerRadius = 24.dp, offsetX = 1.dp, offsetY = 2.dp)
                ) {
                    Surface(
                        onClick = { routineEditorId = "" },
                        shape = RoundedCornerShape(50),
                        color = ZenTerracotta,
                        border = BorderStroke(1.dp, ZenTextPrimary),
                        modifier = Modifier.heightIn(min = 42.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Add, null, Modifier.size(16.dp), tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "New routine",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        if (state.routines.isEmpty()) {
            item {
                NotebookCard(Modifier.fillMaxWidth()) {
                    Text(
                        "No routines yet. Tap New routine to create a daily checklist.",
                        color = ZenTextMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(state.routines, key = { it.entity.id }) { routine ->
                val isExpanded = expandedIds[routine.entity.id] ?: false
                RoutineCard(
                    routine = routine,
                    expanded = isExpanded,
                    onToggleExpand = { expandedIds[routine.entity.id] = !isExpanded },
                    onToggleStep = { habits.toggleHabit(it, state.todayIso) },
                    onAddStep = {
                        expandedIds[routine.entity.id] = true
                        stepEditorTarget = routine.entity.id to null
                    },
                    onEditStep = { step -> stepEditorTarget = routine.entity.id to step },
                    onDeleteStep = { viewModel.deleteStep(it) },
                    onLoadStarter = { viewModel.loadStarterRoutine(routine.entity.id) },
                    onEditRoutine = { routineEditorId = routine.entity.id },
                    onDeleteRoutine = { viewModel.deleteRoutine(routine.entity.id) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    routineEditorId?.let { id ->
        val original = state.routines.find { it.entity.id == id }?.entity
        if (id.isEmpty() || original != null) {
            ModalBottomSheet(
                onDismissRequest = { routineEditorId = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = ZenSurface
            ) {
                RoutineEditorSheet(
                    original = original,
                    onCancel = { routineEditorId = null },
                    onSave = { name, icon, showAt ->
                        viewModel.saveRoutine(original?.id, name, icon, showAt)
                        routineEditorId = null
                    }
                )
            }
        }
    }

    stepEditorTarget?.let { (routineId, original) ->
        val routineName = state.routines.find { it.entity.id == routineId }?.entity?.name ?: "Routine"
        ModalBottomSheet(
            onDismissRequest = { stepEditorTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ZenSurface
        ) {
            RoutineStepEditorSheet(
                routineName = routineName,
                original = original,
                onCancel = { stepEditorTarget = null },
                onSave = { title, icon, tracking ->
                    viewModel.saveStep(routineId, original?.id, title, icon, tracking)
                    stepEditorTarget = null
                }
            )
        }
    }
}
