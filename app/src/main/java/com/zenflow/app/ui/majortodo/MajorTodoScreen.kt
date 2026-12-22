package com.zenflow.app.ui.majortodo

import com.zenflow.app.ui.theme.TimeButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.ui.theme.ZenBackground
import com.zenflow.app.ui.theme.ZenBorder
import com.zenflow.app.ui.theme.ZenCard
import com.zenflow.app.ui.theme.ZenDeleteButton
import com.zenflow.app.ui.theme.ZenForest
import com.zenflow.app.ui.theme.ZenOlive
import com.zenflow.app.core.util.validDeadline
import com.zenflow.app.ui.theme.ZenSurface
import com.zenflow.app.ui.theme.ZenTerracotta
import com.zenflow.app.ui.theme.ZenTextMuted
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MajorTodoScreen(viewModel: MajorTodoViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showAddSheet by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    var taskTitle by remember { mutableStateOf("") }
    var taskScope by remember { mutableStateOf(GoalsScopeTab.DAILY) }
    var deadline by remember { mutableStateOf("") }
    var enableReminder by remember { mutableStateOf(false) }
    var reminderTime by remember { mutableStateOf("09:00") }
    var repeatDaily by remember { mutableStateOf(true) }
    val dateValid = validDeadline(deadline)

    fun resetSheet() {
        taskTitle = ""
        taskScope = state.selectedTab
        deadline = ""
        enableReminder = false
        reminderTime = "09:00"
        repeatDaily = true
        showAddSheet = false
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        deadline = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .format(DateTimeFormatter.ISO_LOCAL_DATE)
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    // 3/4-screen Add Task + Merged Reminder Popup
    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { resetSheet() },
            sheetState = sheetState,
            containerColor = ZenSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Add Goal or Task", style = MaterialTheme.typography.headlineMedium)

                OutlinedTextField(
                    value = taskTitle,
                    onValueChange = {
                        if (it.length <= 120) taskTitle = it
                    },
                    label = { Text("Goal / Task name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Timeframe", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalsScopeTab.entries.forEach { scope ->
                        FilterChip(
                            selected = taskScope == scope,
                            onClick = { taskScope = scope },
                            label = { Text(scope.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = deadline,
                    onValueChange = { deadline = it },
                    label = { Text(if (taskScope == GoalsScopeTab.DAILY) "Date (defaults to ${state.selectedDateIso})" else "Deadline (optional)") },
                    placeholder = { Text("YYYY-MM-DD") },
                    isError = !dateValid,
                    supportingText = {
                        if (!dateValid) {
                            Text("Use YYYY-MM-DD or pick a date.")
                        }
                    },
                    singleLine = true,
                    trailingIcon = {
                        Row {
                            if (deadline.isNotEmpty()) {
                                IconButton(onClick = { deadline = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Default.CalendarToday, contentDescription = "Pick date")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Merged Reminder section
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = ZenForest)
                            Spacer(Modifier.width(8.dp))
                            Text("Set Reminder", style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(checked = enableReminder, onCheckedChange = { enableReminder = it })
                    }
                    if (enableReminder) {
                        Spacer(Modifier.height(8.dp))
                        TimeButton("Reminder", reminderTime, Modifier.fillMaxWidth()) { reminderTime = it }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Repeat daily", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = repeatDaily, onCheckedChange = { repeatDaily = it })
                        }
                    }
                }

                Button(
                    enabled = taskTitle.isNotBlank() && dateValid,
                    onClick = {
                        viewModel.addGoalOrTask(
                            title = taskTitle,
                            scope = taskScope,
                            deadlineIso = deadline,
                            enableReminder = enableReminder,
                            reminderTime = reminderTime,
                            repeatDaily = repeatDaily
                        )
                        resetSheet()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save")
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    var openOnly by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dateListState = rememberLazyListState(initialFirstVisibleItemIndex = 8)

    Scaffold(
        containerColor = ZenBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    taskScope = state.selectedTab
                    showAddSheet = true
                },
                containerColor = ZenForest,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add goal or task")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Scrollable Date Strip on top
            LazyRow(
                state = dateListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { Spacer(Modifier.width(8.dp)) }
                items(state.dateStrip, key = { it }) { dateIso ->
                    val parsed = DateUtils.parseIso(dateIso)
                    val isSelected = dateIso == state.selectedDateIso
                    val isToday = dateIso == state.todayIso
                    val dayShort = parsed.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                when {
                                    isSelected -> ZenForest
                                    isToday -> ZenTerracotta.copy(alpha = 0.16f)
                                    else -> ZenSurface
                                }
                            )
                            .clickable { viewModel.selectDate(dateIso) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = dayShort,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) Color.White else ZenTextMuted
                        )
                        Text(
                            text = parsed.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                item { Spacer(Modifier.width(8.dp)) }
            }

            // Daily | Weekly | Monthly Tabs
            TabRow(
                selectedTabIndex = state.selectedTab.ordinal,
                containerColor = ZenBackground,
                contentColor = ZenForest
            ) {
                GoalsScopeTab.entries.forEach { tab ->
                    Tab(
                        selected = state.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        text = { Text(tab.label) }
                    )
                }
            }

            Crossfade(
                targetState = state.selectedTab,
                animationSpec = tween(durationMillis = 420),
                label = "goals_scope_tabs"
            ) { tab ->
                val goals = if (tab == GoalsScopeTab.DAILY) state.dailyGoals else emptyList()
                val remaining = goals.count { !it.completed } + state.scopedTodos.count { !it.completed }
                val shownGoals = goals.filter { !openOnly || !it.completed }
                val shownTodos = state.scopedTodos.filter { !openOnly || !it.completed }
                val allDone = openOnly && remaining == 0 && (goals.isNotEmpty() || state.scopedTodos.isNotEmpty())
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when (tab) {
                                GoalsScopeTab.DAILY -> DateUtils.formatDisplayDate(state.selectedDateIso)
                                GoalsScopeTab.WEEKLY -> "Week of ${DateUtils.formatShortDate(state.selectedDateIso)}"
                                GoalsScopeTab.MONTHLY -> DateUtils.parseIso(state.selectedDateIso).month.getDisplayName(
                                    TextStyle.FULL, Locale.US
                                )
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = ZenTextMuted
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = openOnly,
                                onClick = { openOnly = !openOnly },
                                label = { Text("Open only · $remaining") }
                            )
                            TextButton(onClick = {
                                val today = DateUtils.todayIso()
                                viewModel.selectDate(today)
                                scope.launch {
                                    dateListState.animateScrollToItem((state.dateStrip.indexOf(today) - 2).coerceAtLeast(0))
                                }
                            }) { Text("Today") }
                        }
                    }

                    // Daily tab shows Daily Goals from Journal/Planner + any tasks due on that date
                    if (tab == GoalsScopeTab.DAILY) {
                        if (shownGoals.isEmpty() && shownTodos.isEmpty()) {
                            item {
                                ZenCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(if (allDone) "All done. Clear the filter to review completed goals." else "No goals for this date. Tap + to add one.", color = ZenTextMuted)
                                }
                            }
                        } else if (shownGoals.isNotEmpty()) {
                            item {
                                ZenCard(modifier = Modifier.fillMaxWidth()) {
                                    shownGoals.forEachIndexed { idx, goal ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { viewModel.toggleDailyGoal(goal) }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = goal.completed,
                                                onCheckedChange = { viewModel.toggleDailyGoal(goal) },
                                                colors = CheckboxDefaults.colors(checkedColor = ZenOlive)
                                            )
                                            Text(
                                                text = goal.text,
                                                textDecoration = if (goal.completed) TextDecoration.LineThrough else TextDecoration.None,
                                                color = if (goal.completed) ZenTextMuted else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            ZenDeleteButton(
    contentDescription = "Delete",
    onConfirm = { viewModel.deleteDailyGoal(goal.id) }
)
                                        }
                                        if (idx < shownGoals.lastIndex) HorizontalDivider(color = ZenBorder)
                                    }
                                }
                            }
                        }
                    }

                    // Weekly / Monthly / Due-on-date tasks
                    if (shownTodos.isNotEmpty()) {
                        item {
                            ZenCard(modifier = Modifier.fillMaxWidth()) {
                                shownTodos.forEachIndexed { idx, todo ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.toggleTodo(todo) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = todo.completed,
                                            onCheckedChange = { viewModel.toggleTodo(todo) },
                                            colors = CheckboxDefaults.colors(checkedColor = ZenOlive)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = todo.text,
                                                textDecoration = if (todo.completed) TextDecoration.LineThrough else TextDecoration.None,
                                                color = if (todo.completed) ZenTextMuted else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (todo.dueDateIso.isNotBlank()) {
                                                Text(
                                                    "Due ${todo.dueDateIso}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = ZenTextMuted
                                                )
                                            }
                                        }
                                        ZenDeleteButton(
    contentDescription = "Delete",
    onConfirm = { viewModel.deleteTodo(todo.id) }
)
                                    }
                                    if (idx < shownTodos.lastIndex) HorizontalDivider(color = ZenBorder)
                                }
                            }
                        }
                    } else if (tab != GoalsScopeTab.DAILY) {
                        item {
                            ZenCard(modifier = Modifier.fillMaxWidth()) {
                                Text(if (allDone) "All done. Clear the filter to review completed tasks." else "No ${tab.label.lowercase()} goals yet. Tap + to add one.", color = ZenTextMuted)
                            }
                        }
                    }

                    // Merged Reminders Section
                    if (state.reminders.isNotEmpty()) {
                        item {
                            Text("Reminders", style = MaterialTheme.typography.titleMedium)
                        }
                        items(state.reminders, key = { it.id }) { rem ->
                            ZenCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rem.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${rem.timeLabel} · ${if (rem.repeatDaily) "Daily" else "One-time"}",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    Switch(
                                        checked = rem.enabled,
                                        onCheckedChange = { viewModel.toggleReminder(rem) }
                                    )
                                    ZenDeleteButton(
    contentDescription = "Delete reminder",
    onConfirm = { viewModel.deleteReminder(rem.id) }
)
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}
