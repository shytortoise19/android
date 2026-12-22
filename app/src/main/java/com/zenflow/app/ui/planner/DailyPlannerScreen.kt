package com.zenflow.app.ui.planner

import com.zenflow.app.ui.theme.TimeButton
import com.zenflow.app.core.util.validTimeBlock
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.ui.theme.PastelMint
import com.zenflow.app.ui.theme.PriorityBadge
import com.zenflow.app.ui.theme.ZenBorder
import com.zenflow.app.ui.theme.ZenCard
import com.zenflow.app.ui.theme.ZenDeleteButton
import com.zenflow.app.ui.theme.ZenForest
import com.zenflow.app.ui.theme.ZenGold
import com.zenflow.app.ui.theme.ZenMint
import com.zenflow.app.ui.theme.ZenOlive
import com.zenflow.app.ui.theme.ZenRose
import com.zenflow.app.ui.theme.ZenTerracotta
import com.zenflow.app.ui.theme.ZenTextMuted
import com.zenflow.app.ui.theme.parseHexColor

private val BLOCK_COLORS = listOf("#1B4D42", "#C0785C", "#D4A843", "#7CA378", "#7C9EB2")

@Composable
fun DailyPlannerScreen(viewModel: DailyPlannerViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var upcoming by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!upcoming, { upcoming = false }, { Text("Today") })
            FilterChip(upcoming, { upcoming = true }, { Text("Upcoming") })
        }
        if (upcoming) com.zenflow.app.ui.majortodo.MajorTodoScreen()
        else TodayPlanner(viewModel, state)
    }
}

@Composable
private fun TodayPlanner(viewModel: DailyPlannerViewModel, state: DailyPlannerUiState) {
    // Schedule form state
    var showScheduleForm by remember { mutableStateOf(false) }
    var blockTitle by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("09:00") }
    var endTime by remember { mutableStateOf("10:00") }
    var selectedColor by remember { mutableStateOf(BLOCK_COLORS.first()) }

    val validTimes = validTimeBlock(startTime, endTime)

    // Goal form state
    var showGoalForm by remember { mutableStateOf(false) }
    var editingGoalId by remember { mutableStateOf<String?>(null) }
    var goalText by remember { mutableStateOf("") }
    var goalPriority by remember { mutableStateOf("medium") }

    fun closeGoal() {
        editingGoalId = null
        goalText = ""
        goalPriority = "medium"
        showGoalForm = false
    }

    if (showGoalForm) {
        androidx.compose.ui.window.Dialog(onDismissRequest = ::closeGoal) {
            ZenCard(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(if (editingGoalId != null) "Edit Goal" else "Add Daily Goal", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    label = { Text("What matters most today?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("high", "medium", "low").forEach { p ->
                        FilterChip(
                            selected = goalPriority == p,
                            onClick = { goalPriority = p },
                            label = { Text(p.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = goalText.isNotBlank(),
                        onClick = {
                            if (goalText.trim().isNotEmpty()) {
                                viewModel.saveGoal(editingGoalId, goalText, goalPriority)
                                closeGoal()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                        shape = RoundedCornerShape(50)
                    ) { Text(if (editingGoalId != null) "Update" else "Add Goal") }
                    OutlinedButton(
                        onClick = {
                            closeGoal()
                        },
                        shape = RoundedCornerShape(50)
                    ) { Text("Cancel") }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ============================================================
        // SECTION 1: DAILY PLANNER (Primary Section: Upcoming Event + Chronological Time Blocks)
        // ============================================================
        item {
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(state.displayDate, style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = { showScheduleForm = !showScheduleForm },
                    colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (showScheduleForm) "Close" else "Schedule")
                }
            }
        }

        if (state.upcomingEvent != null) item {
            ZenCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = ZenForest
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = ZenMint.copy(alpha = 0.2f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = null,
                            tint = ZenMint,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.upcomingEvent?.isReminder == true) "UPCOMING REMINDER" else "NEXT MEETING / EVENT",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZenMint
                        )
                        if (state.upcomingEvent != null) {
                            Text(
                                text = state.upcomingEvent!!.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = "${state.upcomingEvent!!.dateLabel} · ${state.upcomingEvent!!.timeLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        } else {
                            Text(
                                text = "No upcoming events scheduled",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = state.displayDate,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
        }

        // Collapsible Add Time Block Form
        item {
            AnimatedVisibility(
                visible = showScheduleForm,
                enter = fadeIn(tween(400)) + expandVertically(tween(400)),
                exit = fadeOut(tween(300)) + shrinkVertically(tween(300))
            ) {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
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
                    if (!validTimes) Text("Choose an end time after the start.", color = MaterialTheme.colorScheme.error)
                    Button(
                        enabled = blockTitle.isNotBlank() && validTimes,
                        onClick = {
                            if (blockTitle.trim().isNotEmpty()) {
                                viewModel.addTimeBlock(blockTitle, startTime, endTime, selectedColor)
                                blockTitle = ""
                                showScheduleForm = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                        shape = RoundedCornerShape(50)
                    ) { Text("Save Block") }
                }
            }
        }

        item { CalendarSection(state, viewModel::syncCalendar, viewModel::disconnectCalendar) }

        // Chronological Time Blocks List (left empty when nothing is scheduled)
        if (state.timeBlocks.isNotEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Today's Schedule", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    state.timeBlocks.forEachIndexed { idx, block ->
                        val accent = parseHexColor(block.colorHex)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleTimeBlock(block) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.width(62.dp)) {
                                Text(block.startTime, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(block.endTime, style = MaterialTheme.typography.labelMedium)
                            }
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accent)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = block.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                textDecoration = if (block.completed) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (block.completed) ZenTextMuted else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            ZenDeleteButton(
    contentDescription = "Delete block",
    onConfirm = { viewModel.deleteTimeBlock(block.id) }
)
                        }
                        if (idx < state.timeBlocks.lastIndex) {
                            HorizontalDivider(color = ZenBorder)
                        }
                    }
                }
            }
        }

        // SECTION 2: DAILY GOALS (no completion percentage)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Daily goals", style = MaterialTheme.typography.titleLarge)
                    Text("${state.completedGoalsCount} of ${state.todayGoals.size} done", color = ZenTextMuted)
                }
                Button(
                    onClick = { showGoalForm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ZenTerracotta),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Goal")
                }
            }
        }

        if (!state.bannerDismissed && state.uncarriedYesterdayGoals.isNotEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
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
                            Text(old.text, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.carryOverOne(old) }) { Text("Carry over") }
                        }
                    }
                    OutlinedButton(onClick = viewModel::carryOverAll, shape = RoundedCornerShape(50)) {
                        Text("Carry Over All (${state.uncarriedYesterdayGoals.size})")
                    }
                }
            }
        }

        if (state.todayGoals.isEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No goals for today yet.", color = ZenTextMuted)
                }
            }
        } else {
            items(state.todayGoals, key = { it.id }) { goal ->
                ZenCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.toggleGoal(goal) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (goal.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (goal.completed) ZenOlive else ZenTextMuted
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = goal.text,
                                textDecoration = if (goal.completed) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Spacer(Modifier.height(4.dp))
                            PriorityBadge(goal.priority)
                        }
                        IconButton(onClick = {
                            editingGoalId = goal.id
                            goalText = goal.text
                            goalPriority = goal.priority
                            showGoalForm = true
                        }) { Icon(Icons.Default.Edit, contentDescription = "Edit goal") }
                        ZenDeleteButton(
    contentDescription = "Delete goal",
    onConfirm = { viewModel.deleteGoal(goal.id) }
)
                    }
                }
            }
        }

        // ============================================================
        item { Spacer(Modifier.height(16.dp)) }
    }
}
