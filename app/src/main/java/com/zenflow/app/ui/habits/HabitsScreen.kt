package com.zenflow.app.ui.habits

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.core.util.nextDue
import com.zenflow.app.core.util.tags
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

private val HABIT_EMOJIS = listOf("🌿", "💧", "🏃", "📚", "🧘", "😴", "🥗", "✍️", "🎯", "☀️")
private val HABIT_COLORS = listOf("#7CA378", "#C0785C", "#D4A843", "#1B4D42", "#C47070", "#7C9EB2")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitsScreen(viewModel: HabitsViewModel, openRoutines: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var all by rememberSaveable { mutableStateOf(false) }
    var remaining by rememberSaveable { mutableStateOf(false) }
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    val tags = state.habits.flatMap { it.entity.tags() }.distinctBy { it.lowercase() }
    val selected = tag?.takeIf { it in tags }
    val today = LocalDate.parse(state.todayIso)
    val visible = state.habits.filter { item ->
        (all || item in state.scheduled) && (selected == null || item.entity.tags().any { it.equals(selected, true) }) &&
            (!remaining || (item in state.scheduled && !item.completedToday))
    }.groupBy { selected ?: it.entity.tags().firstOrNull() ?: "Other habits" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(state.displayDate, style = MaterialTheme.typography.labelMedium)
                    TextButton(onClick = openRoutines) { Text("Routine steps") }
                }
                Button(onClick = { editor = "" }) { Text("Add habit") }
            }
        }
        if (state.habits.isNotEmpty()) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(all, { all = !all; remaining = false }, { Text("All habits") })
                    FilterChip(remaining, { remaining = !remaining }, { Text("Still to do") })
                    tags.forEach { name ->
                        FilterChip(selected == name, { tag = if (selected == name) null else name },
                            { Text(name) })
                    }
                }
            }
        }
        if (visible.isEmpty()) {
            item {
                ZenCard(Modifier.fillMaxWidth()) {
                    if (state.habits.isEmpty()) Text("Add your first habit to plan a daily, weekly or monthly routine.")
                    else {
                        Text("No habits match these filters.")
                        TextButton(onClick = { tag = null; remaining = false; all = true }) { Text("Show all habits") }
                    }
                }
            }
        }
        visible.forEach { (group, rows) ->
            item { Text(group, style = MaterialTheme.typography.titleMedium) }
            items(rows, key = { it.entity.id }) { item ->
            val habit = item.entity
            val due = item in state.scheduled
            ZenCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val action = if (due) Modifier.toggleable(item.completedToday, role = Role.Checkbox) {
                        viewModel.toggleHabit(habit.id, state.todayIso)
                    } else Modifier
                    Row(Modifier.weight(1f).then(action).heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (due) Checkbox(item.completedToday, null,
                            colors = CheckboxDefaults.colors(checkedColor = ZenForest))
                        Column(Modifier.padding(start = 8.dp)) {
                            Text("${habit.icon} ${habit.name}", style = MaterialTheme.typography.titleMedium)
                            val next = habit.nextDue(today)
                            val status = when {
                                !due && next != null -> "Next ${DateUtils.formatDisplayDate(next.toString()).substringBeforeLast(',')}"
                                !due -> "Unscheduled"
                                item.completedToday -> "Done today"
                                else -> "Due today"
                            }
                            Text(listOfNotNull(status, habit.reminderTime).joinToString(" · "), color = ZenTextMuted)
                        }
                    }
                    IconButton(onClick = { editor = habit.id }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit ${habit.name}")
                    }
                    ZenDeleteButton("Delete ${habit.name}", { viewModel.deleteHabit(habit.id) })
                }
                val repeatLabel = when (habit.schedule.substringBefore(':')) {
                    "weekly" -> DayOfWeek.values().filter {
                        it.value.toString() in habit.schedule.substringAfter(':').split(',')
                    }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
                    "monthly" -> "Monthly · day ${habit.schedule.substringAfter(':')}"
                    else -> "Daily"
                }
                val details = listOf(repeatLabel) +
                    habit.tags() + if (item.currentStreak > 0) listOf("${item.currentStreak} in a row") else emptyList()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(parseHexColor(habit.colorHex), CircleShape))
                    Text(details.joinToString(" · "), Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.labelMedium, color = ZenTextMuted)
                }
            }
        }
    }

    }
    editor?.let { id ->
        val original = state.habits.find { it.entity.id == id }?.entity
        if (id.isEmpty() || original != null) {
            ModalBottomSheet(
                onDismissRequest = { editor = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = ZenSurface
            ) {
                HabitEditor(original, tags, onCancel = { editor = null }) { habit ->
                    viewModel.saveHabit(habit, original != null)
                    editor = null
                    tag = null
                    remaining = false
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitEditor(
    original: HabitEntity?,
    knownTags: List<String>,
    onCancel: () -> Unit,
    save: (HabitEntity) -> Unit
) {
    val today = LocalDate.now()
    var name by rememberSaveable { mutableStateOf(original?.name.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(original?.icon ?: HABIT_EMOJIS.first()) }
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
    val valid = name.isNotBlank() && (mode != "weekly" || weekdays.isNotBlank()) &&
        (mode != "monthly" || (monthDay.toIntOrNull() ?: 0) in 1..31)
    val gaps = Arrangement.spacedBy(8.dp)
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = gaps) {
        Text(if (original == null) "New habit" else "Edit habit", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth(),
            label = { Text("Habit name") }, placeholder = { Text("Read for 10 minutes") }, singleLine = true)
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
        var expanded by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { expanded = !expanded }) { Text("$icon  Change icon and color") }
        if (expanded) {
            FlowRow(horizontalArrangement = gaps) {
                HABIT_EMOJIS.forEach { symbol ->
                    FilterChip(icon == symbol, { icon = symbol }, { Text(symbol) })
                }
            }
            FlowRow(horizontalArrangement = gaps) {
                HABIT_COLORS.forEachIndexed { i, hex ->
                    FilterChip(color == hex, { color = hex }, {
                        Box(Modifier.size(18.dp).background(parseHexColor(hex), CircleShape))
                        Text(listOf("Sage", "Clay", "Gold", "Pine", "Rose", "Blue")[i])
                    })
                }
            }
        }
        Button(modifier = Modifier.fillMaxWidth(), enabled = valid, onClick = {
            val schedule = when (mode) {
                "weekly" -> "weekly:$weekdays"
                "monthly" -> "monthly:${monthDay.toInt()}"
                else -> "daily"
            }
            val base = original ?: HabitEntity("habit_${UUID.randomUUID()}", name, icon, color, today.toString())
            save(base.copy(name = name.trim(), icon = icon, colorHex = color, schedule = schedule,
                routineTags = withDraft.joinToString("|"), reminderTime = if (reminder) time else null))
        }) { Text(if (original == null) "Create habit" else "Save changes") }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
    }
}
