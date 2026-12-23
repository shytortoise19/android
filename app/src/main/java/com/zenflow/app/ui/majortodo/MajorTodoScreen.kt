package com.zenflow.app.ui.majortodo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.*
import com.zenflow.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MajorTodoScreen(vm: MajorTodoViewModel = hiltViewModel()) {
    val groups by vm.groups.collectAsStateWithLifecycle()
    val todayIso by remember { mutableStateOf(DateUtils.todayIso()) }
    var editing by remember { mutableStateOf<PlannerTask?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var showCompleted by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf("all") } // all | high | recurring | undated | overdue

    val visibleGroups = remember(groups, filter) {
        groups.mapValues { (_, list) ->
            when (filter) {
                "high" -> list.filter { it.priority.equals("high", true) }
                "recurring" -> list.filter { it.schedule != "once" }
                "undated" -> list.filter { it.schedule == "once" && it.date.isBlank() }
                "overdue" -> list.filter { !it.done && ((it.deadline != null && it.deadline < todayIso) || (it.date.isNotBlank() && it.date < todayIso)) }
                else -> list
            }
        }.filterValues { it.isNotEmpty() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("All & Upcoming", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Undated, recurring, and future tasks sorted by priority",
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
                        onClick = { editing = null; showSheet = true },
                        shape = RoundedCornerShape(50),
                        color = ZenForest,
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
                                "Add task",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "all" to "All",
                    "high" to "High priority",
                    "recurring" to "Recurring",
                    "undated" to "Undated",
                    "overdue" to "Overdue"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { filter = key },
                        label = { Text(label) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }
        }

        if (visibleGroups.isEmpty()) {
            item {
                NotebookCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Inbox, null, Modifier.size(22.dp), tint = ZenTerracotta)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (filter == "all") "No upcoming tasks yet. Tap Add task to create an undated, daily, weekly, or dated task."
                            else "No tasks match this filter.",
                            color = ZenTextMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            visibleGroups.forEach { (label, rows) ->
                if (label != "Completed" || showCompleted) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (validDeadline(label)) DateUtils.formatDisplayDate(label) else label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (label == "Overdue") ZenRose else ZenTextPrimary
                            )
                            Text(
                                "${rows.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZenTextMuted
                            )
                        }
                    }
                    items(rows, key = { it.id }) { task ->
                        PlannerTaskCard(
                            task = task,
                            todayIso = todayIso,
                            onToggleDone = { vm.toggleDone(task, it) },
                            onEdit = { editing = task; showSheet = true },
                            onDelete = { vm.remove(task) }
                        )
                    }
                }
            }
        }

        if ("Completed" in visibleGroups) {
            item {
                TextButton(onClick = { showCompleted = !showCompleted }) {
                    Text(if (showCompleted) "Hide completed" else "Show completed (${visibleGroups["Completed"]?.size ?: 0})")
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ZenSurface
        ) {
            TaskEditorSheet(
                original = editing,
                defaultMode = "undated",
                todayIso = todayIso,
                onCancel = { showSheet = false },
                onSave = { draft ->
                    vm.saveDraft(editing, draft)
                    showSheet = false
                }
            )
        }
    }
}
