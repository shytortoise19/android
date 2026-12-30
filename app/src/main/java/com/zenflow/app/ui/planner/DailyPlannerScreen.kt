package com.zenflow.app.ui.planner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.validTimeBlock
import com.zenflow.app.ui.majortodo.MajorTodoScreen
import com.zenflow.app.ui.majortodo.PlannerTask
import com.zenflow.app.ui.majortodo.PlannerTaskCard
import com.zenflow.app.ui.majortodo.TaskEditorSheet
import com.zenflow.app.ui.routines.CardOverflowMenu
import com.zenflow.app.ui.theme.*

private val BLOCK_COLORS = listOf("#1B4D42", "#C0785C", "#D4A843", "#7CA378", "#7C9EB2")

@Composable
fun DailyPlannerScreen(viewModel: DailyPlannerViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        // Full-width pill segmented control matching Study
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                color = ZenSurface,
                border = BorderStroke(1.dp, ZenTextPrimary)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Today", "Upcoming", "Lists").forEachIndexed { index, label ->
                        val active = section == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) ZenForest else Color.Transparent)
                                .selectable(
                                    selected = active,
                                    role = Role.Tab,
                                    onClick = { section = index }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (active) Color.White else ZenTextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        when (section) {
            1 -> MajorTodoScreen()
            2 -> com.zenflow.app.ui.notebook.ListsScreen()
            else -> TodayPlanner(viewModel, state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayPlanner(viewModel: DailyPlannerViewModel, state: DailyPlannerUiState) {
    var showScheduleForm by remember { mutableStateOf(false) }
    var blockTitle by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("09:00") }
    var endTime by remember { mutableStateOf("10:00") }
    var selectedColor by remember { mutableStateOf(BLOCK_COLORS.first()) }
    val validTimes = validTimeBlock(startTime, endTime)

    var showTaskSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<PlannerTask?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(state.displayDate, style = MaterialTheme.typography.labelMedium, color = ZenTextMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .padding(end = 1.dp, bottom = 2.dp)
                            .notebookShadow(cornerRadius = 24.dp, offsetX = 1.dp, offsetY = 2.dp)
                    ) {
                        Surface(
                            onClick = { editingTask = null; showTaskSheet = true },
                            shape = RoundedCornerShape(50),
                            color = ZenForest,
                            border = BorderStroke(1.dp, ZenTextPrimary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.Add, null, Modifier.size(18.dp), tint = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Add task",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .padding(end = 1.dp, bottom = 2.dp)
                            .notebookShadow(cornerRadius = 24.dp, offsetX = 1.dp, offsetY = 2.dp)
                    ) {
                        Surface(
                            onClick = { showScheduleForm = !showScheduleForm },
                            shape = RoundedCornerShape(50),
                            color = ZenTerracotta,
                            border = BorderStroke(1.dp, ZenTextPrimary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.Schedule, null, Modifier.size(18.dp), tint = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (showScheduleForm) "Close block" else "Time block",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        state.upcomingEvent?.let { upcoming ->
            item {
                NotebookCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = ZenForest
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = ZenMint.copy(alpha = 0.22f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Event, null, tint = ZenMint, modifier = Modifier.padding(8.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (upcoming.isReminder) "UPCOMING REMINDER" else "NEXT TIME BLOCK",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZenMint
                            )
                            Text(upcoming.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text(
                                "${upcoming.dateLabel} · ${upcoming.timeLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        // Collapsible Quick Time Block Form
        item {
            AnimatedVisibility(
                visible = showScheduleForm,
                enter = fadeIn(tween(380)) + expandVertically(tween(380)),
                exit = fadeOut(tween(280)) + shrinkVertically(tween(280))
            ) {
                NotebookCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Schedule Time Block", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = blockTitle,
                        onValueChange = { blockTitle = it },
                        label = { Text("Task / Meeting / Deep Work") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeButton("Start", startTime, Modifier.weight(1f)) { startTime = it }
                        TimeButton("End", endTime, Modifier.weight(1f)) { endTime = it }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BLOCK_COLORS.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(if (hex == selectedColor) 26.dp else 20.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(hex))
                                    .clickable { selectedColor = hex }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (!validTimes) {
                        Text("Choose an end time after the start.", color = ZenRose, style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        enabled = blockTitle.isNotBlank() && validTimes,
                        onClick = {
                            viewModel.addTimeBlock(blockTitle, startTime, endTime, selectedColor)
                            blockTitle = ""
                            showScheduleForm = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                        shape = RoundedCornerShape(50)
                    ) { Text("Save Block") }
                }
            }
        }

        item { CalendarSection(state, viewModel::syncCalendar, viewModel::disconnectCalendar) }

        if (state.timeBlocks.isNotEmpty()) {
            item {
                NotebookCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Today's Schedule", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    state.timeBlocks.forEachIndexed { idx, block ->
                        val accent = parseHexColor(block.colorHex)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleTimeBlock(block) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.width(56.dp)) {
                                Text(block.startTime, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(block.endTime, style = MaterialTheme.typography.labelMedium, color = ZenTextMuted)
                            }
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accent)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = block.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                textDecoration = if (block.completed) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (block.completed) ZenTextMuted else ZenTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            CardOverflowMenu(
                                itemLabel = block.title,
                                onEdit = {
                                    editingTask = PlannerTask(
                                        id = block.id,
                                        title = block.title,
                                        date = block.dateIso,
                                        priority = "medium",
                                        done = block.completed,
                                        block = block
                                    )
                                    showTaskSheet = true
                                },
                                onDelete = { viewModel.deleteTimeBlock(block.id) }
                            )
                        }
                        if (idx < state.timeBlocks.lastIndex) {
                            HorizontalDivider(color = ZenSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (!state.bannerDismissed && state.uncarriedYesterdayGoals.isNotEmpty()) {
            item {
                NotebookCard(modifier = Modifier.fillMaxWidth(), containerColor = PastelHoney) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Incomplete from yesterday", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = viewModel::dismissBanner) { Text("Dismiss") }
                    }
                    state.uncarriedYesterdayGoals.forEach { old ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(old.text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { viewModel.carryOverOne(old) }) { Text("Move to today") }
                        }
                    }
                    OutlinedButton(onClick = viewModel::carryOverAll, shape = RoundedCornerShape(50)) {
                        Text("Carry over all (${state.uncarriedYesterdayGoals.size})")
                    }
                }
            }
        }

        // Section: Today's To-do (Daily goals + due recurring tasks, sorted by priority)
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("To do today", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${state.completedGoalsCount}/${state.totalGoalsCount} done",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZenTextMuted
                )
            }
        }

        if (state.todayTasks.isEmpty()) {
            item {
                NotebookCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No tasks for today yet. Tap Add task for a daily, weekly, undated, or timed task.",
                        color = ZenTextMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(state.todayTasks, key = { it.id }) { task ->
                PlannerTaskCard(
                    task = task,
                    todayIso = state.todayIso,
                    onToggleDone = { viewModel.toggleTask(task, it) },
                    onEdit = { editingTask = task; showTaskSheet = true },
                    onDelete = { viewModel.deleteTask(task) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showTaskSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTaskSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ZenSurface
        ) {
            TaskEditorSheet(
                original = editingTask,
                defaultMode = "today",
                todayIso = state.todayIso,
                onCancel = { showTaskSheet = false },
                onSave = { draft ->
                    viewModel.saveDraft(editingTask, draft)
                    showTaskSheet = false
                }
            )
        }
    }
}
