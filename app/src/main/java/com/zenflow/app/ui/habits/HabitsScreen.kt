package com.zenflow.app.ui.habits

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.core.util.nextDue
import com.zenflow.app.core.util.tags
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.RoutineEntity
import com.zenflow.app.ui.routines.CardOverflowMenu
import com.zenflow.app.ui.routines.RoutineCard
import com.zenflow.app.ui.routines.RoutineEditorSheet
import com.zenflow.app.ui.routines.RoutineStepEditorSheet
import com.zenflow.app.ui.routines.RoutinesViewModel
import com.zenflow.app.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

private val HABIT_COLORS = listOf("#7CA378", "#C0785C", "#D4A843", "#1B4D42", "#C47070", "#7C9EB2")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitsScreen(
    viewModel: HabitsViewModel,
    routinesVm: RoutinesViewModel,
    openRoutines: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeTimers by viewModel.timers.collectAsStateWithLifecycle()
    val routinesState by routinesVm.uiState.collectAsStateWithLifecycle()

    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var routineEditorId by rememberSaveable { mutableStateOf<String?>(null) }
    var stepEditorTarget by remember { mutableStateOf<Pair<String, HabitEntity?>?>(null) }
    val expandedRoutines = remember { mutableStateMapOf<String, Boolean>() }

    var all by rememberSaveable { mutableStateOf(false) }
    var remaining by rememberSaveable { mutableStateOf(false) }
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    val tags = state.habits.flatMap { it.entity.tags() }.distinctBy { it.lowercase() }
    val selected = tag?.takeIf { it in tags }
    val today = LocalDate.parse(state.todayIso)

    // Routine-grouped habits appear inside their RoutineCard unless "All habits" is active.
    val filteredHabits = state.habits.filter { item ->
        val showRoutineMember = all || item.entity.routineId == null
        showRoutineMember &&
            (all || item in state.scheduled) &&
            (selected == null || item.entity.tags().any { it.equals(selected, true) }) &&
            (!remaining || (item in state.scheduled && !item.completedToday))
    }

    val hasMultipleTagGroups = selected == null && tags.isNotEmpty() &&
        filteredHabits.any { it.entity.tags().isNotEmpty() }
    val grouped: Map<String, List<HabitItemUi>> = if (hasMultipleTagGroups) {
        filteredHabits.groupBy { it.entity.tags().firstOrNull() ?: "General" }
    } else {
        if (filteredHabits.isEmpty()) emptyMap()
        else mapOf((selected ?: "Habits") to filteredHabits)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        activeTimers.forEach { timer ->
            val habit = state.habits.find { it.entity.id == timer.habitId }?.entity
            if (habit != null) item(key = "timer-${habit.id}") {
                OutlinedButton({ viewModel.toggleHabit(habit.id, timer.day) }, Modifier.fillMaxWidth()) {
                    Text(habit.name + if (timer.paused == null) " · Open timer" else " · Paused")
                }
            }
        }
        // Date & primary action pills
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    state.displayDate,
                    style = MaterialTheme.typography.labelMedium,
                    color = ZenTextMuted
                )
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
                            onClick = { editor = "" },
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
                                    "Add habit",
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
                            onClick = { routineEditorId = "" },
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
                                Icon(Icons.Default.Add, null, Modifier.size(18.dp), tint = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "New routine",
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

        // Routines section (tap any routine card to expand & check off its steps inline)
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Routines", style = MaterialTheme.typography.titleMedium)
                if (routinesState.routines.isNotEmpty()) {
                    Text(
                        "Tap to show steps",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZenTextMuted
                    )
                }
            }
        }

        if (routinesState.routines.isEmpty()) {
            item {
                NotebookCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WbSunny, null, Modifier.size(20.dp), tint = ZenTerracotta)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "No routines yet. Tap New routine to create one and pick when it appears on Home.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZenTextMuted
                        )
                    }
                }
            }
        } else {
            items(routinesState.routines, key = { it.entity.id }) { routine ->
                val isExpanded = expandedRoutines[routine.entity.id] ?: false
                RoutineCard(
                    routine = routine,
                    expanded = isExpanded,
                    onToggleExpand = { expandedRoutines[routine.entity.id] = !isExpanded },
                    onToggleStep = { viewModel.toggleHabit(it, routinesState.todayIso) },
                    onAddStep = {
                        expandedRoutines[routine.entity.id] = true
                        stepEditorTarget = routine.entity.id to null
                    },
                    onEditStep = { step -> stepEditorTarget = routine.entity.id to step },
                    onDeleteStep = { routinesVm.deleteStep(it) },
                    onLoadStarter = { routinesVm.loadStarterRoutine(routine.entity.id) },
                    onEditRoutine = { routineEditorId = routine.entity.id },
                    onDeleteRoutine = { routinesVm.deleteRoutine(routine.entity.id) }
                )
            }
        }

        // Habit filter chips
        if (state.habits.isNotEmpty()) {
            item {
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = all,
                        onClick = { all = !all; remaining = false },
                        label = { Text("All habits") },
                        shape = RoundedCornerShape(50)
                    )
                    FilterChip(
                        selected = remaining,
                        onClick = { remaining = !remaining },
                        label = { Text("Still to do") },
                        shape = RoundedCornerShape(50)
                    )
                    tags.forEach { name ->
                        FilterChip(
                            selected = selected == name,
                            onClick = { tag = if (selected == name) null else name },
                            label = { Text(name) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
            }
        }

        if (grouped.isEmpty()) {
            item {
                if (state.habits.isEmpty()) {
                    Text("Habits", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                }
                NotebookCard(Modifier.fillMaxWidth()) {
                    if (state.habits.isEmpty()) {
                        Text(
                            "Add your first habit to build a daily, weekly, or monthly practice.",
                            color = ZenTextMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Text("No habits match these filters.", color = ZenTextMuted)
                        TextButton(onClick = { tag = null; remaining = false; all = true }) {
                            Text("Show all habits")
                        }
                    }
                }
            }
        } else {
            grouped.forEach { (groupTitle, rows) ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(groupTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${rows.count { it.completedToday }}/${rows.size} done",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZenTextMuted
                        )
                    }
                }
                items(rows, key = { it.entity.id }) { item ->
                    val habit = item.entity
                    val due = item in state.scheduled
                    val accent = parseHexColor(habit.colorHex)
                    val next = habit.nextDue(today)
                    val statusText = when {
                        !due && next != null -> "Next ${DateUtils.formatDisplayDate(next.toString()).substringBeforeLast(',')}"
                        !due -> "Unscheduled"
                        item.completedToday -> "Done today"
                        else -> "Due today"
                    }
                    val repeatLabel = when (habit.schedule.substringBefore(':')) {
                        "weekly" -> DayOfWeek.values().filter {
                            it.value.toString() in habit.schedule.substringAfter(':').split(',')
                        }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
                        "monthly" -> "Monthly · day ${habit.schedule.substringAfter(':')}"
                        else -> "Daily"
                    }
                    val metaParts = buildList {
                        if (habit.tracking != "check") add(item.logged ?: if (habit.tracking == "timer") "Timer" else habit.unit)
                        add(repeatLabel)
                        habit.reminderTime?.let { add(it) }
                        if (item.currentStreak > 0) add("${item.currentStreak}d streak")
                    }

                    NotebookCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val rowAction = if (due) {
                                Modifier.toggleable(item.completedToday, role = Role.Checkbox) {
                                    viewModel.toggleHabit(habit.id, state.todayIso)
                                }
                            } else Modifier
                            Row(
                                modifier = Modifier.weight(1f).then(rowAction).heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (due) {
                                    Checkbox(
                                        checked = item.completedToday,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(checkedColor = ZenForest)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                HabitStickerBadge(habit.icon, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        habit.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        textDecoration = if (item.completedToday) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (item.completedToday) ZenTextMuted else ZenTextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(Modifier.size(8.dp).background(accent, CircleShape))
                                        Text(
                                            statusText + " · " + metaParts.joinToString(" · "),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (item.completedToday) ZenForest else ZenTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            CardOverflowMenu(
                                itemLabel = habit.name,
                                onEdit = { editor = habit.id },
                                onDelete = { viewModel.deleteHabit(habit.id) }
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    // Habit editor sheet
    editor?.let { id ->
        val original = state.habits.find { it.entity.id == id }?.entity
        if (id.isEmpty() || original != null) {
            ModalBottomSheet(
                onDismissRequest = { editor = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = ZenSurface
            ) {
                HabitEditor(
                    original = original,
                    knownTags = tags,
                    routines = routinesState.routines.map { it.entity },
                    onCancel = { editor = null }
                ) { habit ->
                    viewModel.saveHabit(habit, original != null)
                    editor = null
                    tag = null
                    remaining = false
                }
            }
        }
    }

    // Routine editor sheet
    routineEditorId?.let { id ->
        val original = routinesState.routines.find { it.entity.id == id }?.entity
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
                        routinesVm.saveRoutine(original?.id, name, icon, showAt)
                        routineEditorId = null
                    }
                )
            }
        }
    }

    // Routine step editor sheet
    stepEditorTarget?.let { (routineId, original) ->
        val routineName = routinesState.routines.find { it.entity.id == routineId }?.entity?.name ?: "Routine"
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
                    routinesVm.saveStep(routineId, original?.id, title, icon, tracking)
                    stepEditorTarget = null
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitEditor(
    original: HabitEntity?,
    knownTags: List<String>,
    routines: List<RoutineEntity>,
    onCancel: () -> Unit,
    save: (HabitEntity) -> Unit
) {
    val today = LocalDate.now()
    var name by rememberSaveable { mutableStateOf(original?.name.orEmpty()) }
    var icon by rememberSaveable {
        mutableStateOf(habitStickerFor(original?.icon ?: HABIT_STICKERS.first().key).key)
    }
    var color by rememberSaveable { mutableStateOf(original?.colorHex ?: HABIT_COLORS.first()) }
    var mode by rememberSaveable { mutableStateOf(original?.schedule?.substringBefore(':') ?: "daily") }
    var weekdays by rememberSaveable {
        mutableStateOf(original?.schedule?.takeIf { it.startsWith("weekly:") }?.substringAfter(':')
            ?: today.dayOfWeek.value.toString())
    }
    var monthDay by rememberSaveable {
        mutableStateOf(original?.schedule?.takeIf { it.startsWith("monthly:") }?.substringAfter(':')
            ?: today.dayOfMonth.toString())
    }
    var routineId by rememberSaveable { mutableStateOf(original?.routineId.orEmpty()) }
    var tags by rememberSaveable { mutableStateOf(original?.routineTags.orEmpty()) }
    var newTag by rememberSaveable { mutableStateOf("") }
    val chosen = tags.split('|').filter { it.isNotBlank() }
    val suggestions = (chosen + knownTags + listOf("Morning", "Night")).distinctBy { it.lowercase() }
    val withDraft = (chosen + newTag.trim()).filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
    var reminder by rememberSaveable { mutableStateOf(original?.reminderTime != null) }
    var time by rememberSaveable { mutableStateOf(original?.reminderTime ?: "09:00") }
    val context = LocalContext.current
    var permitted by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permitted = it
    }
    val tracking = rememberTracking(original)
    val valid = tracking.valid && name.isNotBlank() && (mode != "weekly" || weekdays.isNotBlank()) &&
        (mode != "monthly" || (monthDay.toIntOrNull() ?: 0) in 1..31)
    val gaps = Arrangement.spacedBy(8.dp)
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = gaps) {
        Text(if (original == null) "New habit" else "Edit habit", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth(),
            label = { Text("Habit name") }, placeholder = { Text("Read for 10 minutes") }, singleLine = true)
        TrackingFields(tracking)
        Text("Repeat", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = gaps) {
            listOf("daily", "weekly", "monthly").forEach { option ->
                FilterChip(mode == option, { mode = option }, { Text(option.replaceFirstChar { it.uppercase() }) })
            }
        }
        if (mode == "weekly") {
            Text("Choose one or more days", color = ZenTextMuted)
            FlowRow(horizontalArrangement = gaps) {
                DayOfWeek.values().forEach { day ->
                    val key = day.value.toString()
                    val days = weekdays.split(',').filter { it.isNotEmpty() }
                    FilterChip(key in days, {
                        weekdays = (if (key in days) days - key else days + key).sorted().joinToString(",")
                    }, { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) })
                }
            }
        }
        if (mode == "monthly") {
            OutlinedTextField(monthDay, { monthDay = it.filter(Char::isDigit).take(2) },
                Modifier.fillMaxWidth(), label = { Text("Day of month (1–31)") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                isError = (monthDay.toIntOrNull() ?: 0) !in 1..31, singleLine = true)
            Text("Shorter months use their last day.", color = ZenTextMuted)
        }
        HorizontalDivider()
        if (routines.isNotEmpty()) {
            Text("Routine", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = gaps) {
                FilterChip(
                    selected = routineId.isEmpty(),
                    onClick = { routineId = "" },
                    label = { Text("None") },
                    shape = RoundedCornerShape(50)
                )
                routines.forEach { routine ->
                    FilterChip(
                        selected = routineId == routine.id,
                        onClick = { routineId = routine.id },
                        label = { Text("${routine.icon} ${routine.name}") },
                        shape = RoundedCornerShape(50)
                    )
                }
            }
        }
        Text("Routine tags", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = gaps) {
            suggestions.forEach { label ->
                FilterChip(label in chosen, {
                    tags = (if (label in chosen) chosen - label else chosen + label).joinToString("|")
                }, { Text(label) })
            }
        }
        OutlinedTextField(newTag, { newTag = it.replace("|", "").take(24) },
            Modifier.fillMaxWidth(), singleLine = true, label = { Text("New tag") },
            trailingIcon = {
                TextButton(enabled = newTag.isNotBlank(), onClick = {
                    tags = withDraft.joinToString("|")
                    newTag = ""
                }) { Text("Add") }
            })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Remind me", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(reminder, {
                reminder = it
                if (it && !permitted && Build.VERSION.SDK_INT >= 33) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            })
        }
        if (reminder) {
            TimeButton("Reminder", time, Modifier.fillMaxWidth()) { time = it }
            Text(if (permitted) "On scheduled days only. Android may delay alerts."
                else "Enable notifications for ZenFlow in Android settings to receive reminders.", color = ZenTextMuted)
        }
        Text("Sticker & color", style = MaterialTheme.typography.titleMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HABIT_STICKERS.forEach { sticker ->
                HabitStickerBadge(
                    iconValue = sticker.key,
                    size = 42.dp,
                    selected = icon == sticker.key,
                    onClick = { icon = sticker.key }
                )
            }
        }
        FlowRow(horizontalArrangement = gaps) {
            HABIT_COLORS.forEachIndexed { i, hex ->
                FilterChip(color == hex, { color = hex }, {
                    Box(Modifier.size(16.dp).background(parseHexColor(hex), CircleShape))
                    Spacer(Modifier.width(4.dp))
                    Text(listOf("Sage", "Clay", "Gold", "Pine", "Rose", "Blue")[i])
                })
            }
        }
        Button(modifier = Modifier.fillMaxWidth(), enabled = valid, onClick = {
            val schedule = when (mode) {
                "weekly" -> "weekly:$weekdays"
                "monthly" -> "monthly:${monthDay.toInt()}"
                else -> "daily"
            }
            val base = original ?: HabitEntity("habit_${UUID.randomUUID()}", name, icon, color, today.toString())
            save(tracking.applyTo(base).copy(name = name.trim(), icon = icon, colorHex = color, schedule = schedule,
                routineTags = withDraft.joinToString("|"), reminderTime = if (reminder) time else null,
                routineId = routineId.takeIf { it.isNotBlank() }))
        }) { Text(if (original == null) "Create habit" else "Save changes") }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
    }
}
