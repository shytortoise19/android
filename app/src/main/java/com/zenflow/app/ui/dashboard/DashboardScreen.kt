package com.zenflow.app.ui.dashboard

import com.zenflow.app.core.util.displayAmount

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.core.util.dueOn
import com.zenflow.app.core.util.priorityRank
import com.zenflow.app.core.util.taskDueOn
import com.zenflow.app.ui.habits.HabitStickerBadge
import com.zenflow.app.ui.habits.HabitsViewModel
import com.zenflow.app.ui.pomodoro.FocusEngine
import com.zenflow.app.ui.pomodoro.PomodoroPhase
import com.zenflow.app.ui.routines.RoutineUi
import com.zenflow.app.ui.routines.RoutinesViewModel
import com.zenflow.app.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(
    vm: DashboardViewModel, habits: HabitsViewModel, routines: RoutinesViewModel, timer: FocusEngine,
    focus: () -> Unit, settings: () -> Unit, openHabits: () -> Unit,
    planner: () -> Unit, journal: () -> Unit
) {
    val state by vm.page.collectAsStateWithLifecycle()
    val page = state ?: return
    val name by vm.name.collectAsStateWithLifecycle("")
    val greeting by vm.greeting.collectAsStateWithLifecycle("Hello")
    val quote by vm.affirmation.collectAsStateWithLifecycle()
    val word by vm.word.collectAsStateWithLifecycle()
    val schedule by habits.uiState.collectAsStateWithLifecycle()
    val routinesState by routines.uiState.collectAsStateWithLifecycle()
    val checked by vm.completions.collectAsStateWithLifecycle(emptyList())
    val todos by vm.major.collectAsStateWithLifecycle(emptyList())
    val water by vm.water.collectAsStateWithLifecycle(emptyList())
    val moodLogs by vm.moodCheckIns.collectAsStateWithLifecycle(emptyList())
    var selected by vm.selectedDate
    val day = selected ?: page.date
    val date = LocalDate.parse(day)
    val today = day == page.date
    LaunchedEffect(today) { if (today) selected = null }
    val future = day > page.date
    val activeRoutines = if (today) {
        routinesState.routines.filter { it.isDueOnHome(routinesState.nowMinutesOfDay) }
    } else emptyList()
    val activeRoutineIds = activeRoutines.map { it.entity.id }.toSet()
    val allDue = schedule.habits.filter { it.entity.createdAt.take(10) <= day && it.entity.dueOn(date) }
    val due = allDue.filter { it.entity.routineId == null || it.entity.routineId !in activeRoutineIds }
    val tasks = page.goals.filter { it.dateIso == day }
    val major = todos.filter {
        it.dueDateIso == day ||
            (today && it.dueDateIso.isBlank() && it.category.isBlank()) ||
            taskDueOn(it.schedule, date)
    }
    val homeTodos = buildList {
        tasks.forEach { g ->
            add(HomeTodoRow(g.id, g.text, g.priority, g.completed) { vm.tick(g) })
        }
        major.forEach { t ->
            add(HomeTodoRow(t.id, t.text, t.priority, t.completed) { vm.tick(t) })
        }
    }.sortedWith(
        compareBy<HomeTodoRow> { it.done }
            .thenBy { priorityRank(it.priority) }
            .thenBy { it.title.lowercase() }
    )
    val glasses = water.firstOrNull { it.dateIso == day }?.glasses ?: 0
    val dayMoods = moodLogs.filter { it.dateIso == day }.sortedByDescending { it.enteredAtMillis }
    val latestMood = dayMoods.firstOrNull()
    val entry = vm.draft(day, page)
    var showMoodHistory by rememberSaveable(day) { mutableStateOf(false) }
    var add by rememberSaveable(day) { mutableStateOf(false) }
    var detail by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(greeting + if (name.isBlank()) "" else ", ${name.trim()}",
                Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, color = ZenTextPrimary)
            IconButton(onClick = settings) { Icon(Icons.Default.Settings, "Settings", tint = ZenForest) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton({ selected = date.minusDays(1).toString() }) { Icon(Icons.Default.ChevronLeft, "Previous day") }
            TextButton({ selected = null }) {
                Text(if (today) "Today · " + date.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
                    else date.format(DateTimeFormatter.ofPattern("MMM d, yyyy")) + " · Today ↩")
            }
            IconButton({ selected = date.plusDays(1).toString() }) { Icon(Icons.Default.ChevronRight, "Next day") }
        }
        if (today) {
            PairRow({
                Paper("Affirmation", Icons.Default.Spa, PastelMint, { detail = quote }) {
                    Excerpt(quote.ifBlank { "One step at a time." })
                }
            }, {
                Paper("Word of the day", Icons.AutoMirrored.Filled.MenuBook, PastelHoney, {
                    word?.let { detail = listOf(it.word, it.definition, it.example).joinToString("\n\n") }
                }) {
                    Text(word?.word ?: "…", style = MaterialTheme.typography.titleMedium, color = ZenTerracotta)
                    Excerpt(word?.definition.orEmpty(), 3)
                }
            })
        }
        FocusButton(timer, focus)
        PairRow({
            val doneHabits = due.count { item -> checked.any { it.habitId == item.entity.id && it.dateIso == day } }
            Paper(
                title = "Habits",
                icon = Icons.Default.Eco,
                tint = ZenSurface,
                action = openHabits,
                trailing = if (due.isNotEmpty()) {
                    {
                        Text(
                            "$doneHabits/${due.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZenTextMuted
                        )
                    }
                } else null
            ) {
                if (due.isEmpty()) {
                    TextButton(openHabits, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
                        Text(if (today) "Add habit" else "View habits")
                    }
                } else {
                    val listMod = if (due.size > 4) {
                        Modifier.fillMaxWidth().height(148.dp).verticalScroll(rememberScrollState())
                    } else Modifier.fillMaxWidth()
                    Column(listMod, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        due.forEach { item ->
                            val id = item.entity.id
                            val log = checked.firstOrNull { it.habitId == id && it.dateIso == day }
                            CompactCheckLine(
                                title = item.entity.name + (log?.amount?.let { " · ${it.displayAmount()} ${log.unit}" }
                                    ?: when (item.entity.tracking) {
                                        "timer" -> " · timer"
                                        "amount" -> " · ${item.entity.unit}"
                                        else -> ""
                                    }),
                                done = log != null,
                                enabled = !future,
                                leading = { HabitStickerBadge(item.entity.icon, size = 20.dp) },
                                toggle = { habits.toggleHabit(id, day) }
                            )
                        }
                    }
                }
            }
        }, {
            val doneTodos = homeTodos.count { it.done }
            Paper(
                title = "To do",
                icon = Icons.Default.Checklist,
                tint = ZenSurface,
                action = planner,
                trailing = if (homeTodos.isNotEmpty()) {
                    {
                        Text(
                            "$doneTodos/${homeTodos.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZenTextMuted
                        )
                    }
                } else null
            ) {
                if (homeTodos.isNotEmpty()) {
                    val listMod = if (homeTodos.size > 4) {
                        Modifier.fillMaxWidth().height(126.dp).verticalScroll(rememberScrollState())
                    } else Modifier.fillMaxWidth()
                    Column(listMod, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        homeTodos.forEach { row ->
                            CompactCheckLine(
                                title = row.title,
                                done = row.done,
                                enabled = true,
                                priority = row.priority,
                                toggle = row.toggle
                            )
                        }
                    }
                }
                TextButton(
                    onClick = { add = true },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 32.dp)
                ) {
                    Text("+ Add task", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        })
        if (today) {
            activeRoutines.forEach { routine ->
                HomeRoutineCard(
                    routine = routine,
                    onToggleStep = { habits.toggleHabit(it, day) },
                    onOpenHabits = openHabits
                )
            }
        }
        PairRow({
            val latestTime = latestMood?.let { formatCheckInTime(it.enteredAtMillis) }
            Paper(
                title = "Mood",
                icon = Icons.Outlined.SentimentSatisfied,
                tint = ZenSurface,
                iconTint = ZenTerracotta,
                action = if (future) null else journal,
                trailing = if (latestTime != null) {
                    {
                        val label = if (dayMoods.size > 1) "$latestTime (${dayMoods.size})" else latestTime
                        Text(
                            label,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showMoodHistory = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = ZenTextMuted,
                            maxLines = 1
                        )
                    }
                } else null
            ) {
                if (future) {
                    Box(
                        Modifier.fillMaxWidth().weight(1f, fill = false).padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Check in on the day", color = ZenTextMuted, style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CHECK_IN_MOODS.chunked(2).forEach { row ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { option ->
                                    val isSelected = latestMood?.mood == option.key
                                    val desc = if (isSelected && latestTime != null) {
                                        "${option.label}, logged at $latestTime"
                                    } else {
                                        option.label
                                    }
                                    Surface(
                                        onClick = { vm.logMood(day, option.key) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 66.dp)
                                            .semantics {
                                                contentDescription = desc
                                                this.selected = isSelected
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        color = option.tileColor,
                                        border = if (isSelected) BorderStroke(1.5.dp, ZenTextPrimary) else null
                                    ) {
                                        Column(
                                            Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(option.emoji, fontSize = 20.sp)
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                option.label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = ZenTextPrimary
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }, {
            Paper(
                title = "Water",
                icon = Icons.Outlined.WaterDrop,
                tint = ZenSurface,
                iconTint = ZenTerracotta,
                trailing = {
                    if (!future && glasses > 0) {
                        IconButton(
                            onClick = { vm.water(day, -1) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Remove,
                                contentDescription = "Remove one glass",
                                modifier = Modifier.size(18.dp),
                                tint = ZenTextMuted
                            )
                        }
                    }
                }
            ) {
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            "$glasses",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 36.sp,
                                lineHeight = 38.sp,
                                color = ZenTerracotta
                            ),
                            modifier = Modifier.alignByBaseline()
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "/ 8 glasses",
                            style = MaterialTheme.typography.labelMedium.copy(color = ZenTextMuted),
                            modifier = Modifier.alignByBaseline(),
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(8) { index ->
                            val filled = index < glasses
                            Box(
                                Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (filled) ZenTerracotta
                                        else ZenTextMuted.copy(alpha = 0.28f)
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(end = 1.dp, bottom = 2.dp)
                            .notebookShadow(
                                cornerRadius = 24.dp,
                                offsetX = 1.dp,
                                offsetY = 2.dp,
                                color = if (!future) ZenTextPrimary else ZenTextPrimary.copy(alpha = 0.3f)
                            )
                    ) {
                        Surface(
                            onClick = { vm.water(day, 1) },
                            enabled = !future,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                            shape = RoundedCornerShape(50),
                            color = if (!future) ZenTerracotta else ZenTerracotta.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (!future) ZenTextPrimary else ZenTextPrimary.copy(alpha = 0.3f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "+ 1",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        })
        if (!future) TextButton(journal) { Text(if (today && page.evening) "Evening journal · End-of-day reset" else "Open journal") }
        vm.status[day]?.let { message ->
            Text(message, Modifier.clickable { vm.save(entry) }, color = ZenTextMuted)
        }
    }
    if (showMoodHistory) AlertDialog(
        onDismissRequest = { showMoodHistory = false },
        title = { Text("Mood check-ins · $day") },
        text = {
            if (dayMoods.isEmpty()) {
                Text("No mood check-ins logged for this day.", color = ZenTextMuted)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayMoods.forEach { checkIn ->
                        val info = checkInMoodFor(checkIn.mood)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                formatCheckInTime(checkIn.enteredAtMillis),
                                style = MaterialTheme.typography.labelMedium,
                                color = ZenTextMuted,
                                modifier = Modifier.width(48.dp)
                            )
                            Text(
                                "${info?.emoji.orEmpty()}  ${info?.label ?: checkIn.mood}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { vm.deleteMoodCheckIn(checkIn.id) }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove check-in", tint = ZenTextMuted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ showMoodHistory = false }) { Text("Close") } }
    )
    if (add) {
        var title by rememberSaveable(day) { mutableStateOf("") }
        var priority by rememberSaveable(day) { mutableStateOf("medium") }
        AlertDialog(
            onDismissRequest = { add = false },
            title = { Text("New task · $day") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(title, { title = it.take(120) }, singleLine = true, label = { Text("Task") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("high", "medium", "low").forEach { option ->
                            FilterChip(
                                selected = priority == option,
                                onClick = { priority = option },
                                label = { Text(option.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.writeGoal(day, null, title, priority); add = false },
                    enabled = title.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = { TextButton({ add = false }) { Text("Cancel") } }
        )
    }
    detail?.let { text ->
        AlertDialog(onDismissRequest = { detail = null }, text = { Text(text) },
            confirmButton = { TextButton({ detail = null }) { Text("Close") } })
    }
}

@Composable
private fun HomeRoutineCard(
    routine: RoutineUi,
    onToggleStep: (String) -> Unit,
    onOpenHabits: () -> Unit
) {
    var expanded by rememberSaveable(routine.entity.id) { mutableStateOf(!routine.isComplete) }
    LaunchedEffect(routine.isComplete) {
        if (routine.isComplete) expanded = false
    }
    val entity = routine.entity
    NotebookCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (routine.isComplete) PastelMint else ZenSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(entity.icon, fontSize = 18.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                entity.name,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            entity.showAtTime?.let { time ->
                Text(
                    time,
                    style = MaterialTheme.typography.labelMedium,
                    color = ZenTextMuted,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            if (routine.steps.isNotEmpty()) {
                Text(
                    "${routine.completedCount}/${routine.steps.size}" + if (routine.isComplete) " ✓" else "",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = if (routine.isComplete) ZenForest else ZenTerracotta
                    )
                )
            }
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse routine" else "Expand routine",
                modifier = Modifier.size(20.dp),
                tint = ZenTextMuted
            )
        }
        if (expanded) {
            Spacer(Modifier.height(4.dp))
            if (routine.steps.isEmpty()) {
                TextButton(onClick = onOpenHabits) {
                    Text("Add steps in Habits")
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    routine.steps.forEach { stepUi ->
                        CompactCheckLine(
                            title = stepUi.title,
                            done = stepUi.completedToday,
                            enabled = true,
                            leading = { HabitStickerBadge(stepUi.habit.icon, size = 20.dp) }
                        ) { onToggleStep(stepUi.habit.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusButton(timer: FocusEngine, open: () -> Unit) {
    val state by timer.uiState.collectAsStateWithLifecycle()
    Button(open, Modifier.heightIn(min = 48.dp), colors = ButtonDefaults.buttonColors(containerColor = ZenForest)) {
        Icon(Icons.Default.PlayArrow, null)
        Spacer(Modifier.width(6.dp))
        Text(if (state.phase == PomodoroPhase.IDLE) "Focus Session"
            else "Return to timer · %d:%02d".format(state.secondsLeft / 60, state.secondsLeft % 60))
    }
}

@Composable
private fun PairRow(left: @Composable () -> Unit, right: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 320.dp || LocalDensity.current.fontScale > 1.25f) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { left(); right() }
        } else {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight(), propagateMinConstraints = true) { left() }
                Box(Modifier.weight(1f).fillMaxHeight(), propagateMinConstraints = true) { right() }
            }
        }
    }
}

private val CHECK_IN_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

private fun formatCheckInTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
        .format(CHECK_IN_TIME_FORMAT)

@Composable
private fun Paper(
    title: String,
    icon: ImageVector,
    tint: Color,
    action: (() -> Unit)? = null,
    iconTint: Color = ZenForest,
    trailing: (@Composable () -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(end = 2.dp, bottom = 3.dp)
            .notebookShadow(cornerRadius = 18.dp, offsetX = 2.dp, offsetY = 3.dp)
    ) {
        Surface(
            Modifier.fillMaxWidth().fillMaxHeight(),
            shape = RoundedCornerShape(18.dp),
            color = tint,
            border = BorderStroke(1.2.dp, ZenTextPrimary)
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 42.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .then(if (action == null) Modifier else Modifier.clickable(onClick = action)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, null, Modifier.size(18.dp), tint = iconTint)
                        Spacer(Modifier.width(5.dp))
                        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (action != null && trailing == null) {
                            Spacer(Modifier.width(2.dp))
                            Icon(Icons.Default.ChevronRight, null, Modifier.size(14.dp))
                        }
                    }
                    trailing?.invoke()
                }
                body()
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun Excerpt(text: String, lines: Int = 4) {
    Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = lines, overflow = TextOverflow.Ellipsis)
}

private data class HomeTodoRow(
    val id: String,
    val title: String,
    val priority: String,
    val done: Boolean,
    val toggle: () -> Unit
)

@Composable
private fun CompactCheckLine(
    title: String,
    done: Boolean,
    enabled: Boolean = true,
    priority: String? = null,
    leading: (@Composable () -> Unit)? = null,
    toggle: () -> Unit
) {
    val pColor = priority?.let { priorityColor(it) }
    val rowBg = when {
        done -> Color.Transparent
        priority == "high" -> ZenRose.copy(alpha = 0.12f)
        priority == "medium" -> PastelHoney.copy(alpha = 0.5f)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(rowBg)
            .clickable(enabled = enabled, onClick = toggle)
            .heightIn(min = 32.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (pColor != null && !done) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(pColor)
            )
            Spacer(Modifier.width(5.dp))
        }
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (done) ZenForest else Color.Transparent)
                .border(
                    width = 1.4.dp,
                    color = when {
                        done -> ZenForest
                        pColor != null -> pColor
                        else -> ZenTextMuted.copy(alpha = 0.7f)
                    },
                    shape = RoundedCornerShape(4.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(Icons.Default.Check, null, Modifier.size(12.dp), tint = Color.White)
            }
        }
        if (leading != null) {
            Spacer(Modifier.width(5.dp))
            leading()
        }
        Spacer(Modifier.width(6.dp))
        Text(
            title,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (!done && priority == "high") FontWeight.SemiBold else FontWeight.Normal,
                color = if (done) ZenTextMuted else ZenTextPrimary
            ),
            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
        )
    }
}

@Composable
private fun CheckLine(title: String, done: Boolean, enabled: Boolean = true, toggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = enabled, onClick = toggle),
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(done, null, enabled = enabled)
        Text(title, Modifier.padding(start = 6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None)
    }
}

@Composable
private fun MoodPicker(score: Int?, update: (Int) -> Unit) {
    Text("How are you feeling?", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        ZEN_MOODS.forEach { mood ->
            FilledIconToggleButton(checked = score == mood.score, onCheckedChange = { update(mood.score) }) {
                Text(mood.emoji)
            }
        }
    }
}

@Composable
fun JournalScreen(vm: DashboardViewModel) {
    val state by vm.page.collectAsStateWithLifecycle()
    val page = state ?: return
    var selected by rememberSaveable { mutableStateOf(vm.selectedDate.value) }
    val day = selected ?: page.date
    val past = day < page.date
    val entry = vm.draft(day, page)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(DateUtils.formatDisplayDate(day), style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = { selected = if (past) null else DateUtils.yesterdayIso(page.date) }) { Text(if (past) "Today" else "Yesterday") }
        MoodPicker(page.entry(day)?.mood) { vm.save(entry.copy(mood = it)) }
        OutlinedTextField(entry.content, { vm.save(entry.copy(content = it)) }, Modifier.fillMaxWidth(),
            label = { Text("Reflections") }, minLines = 5)
        Text(vm.status[day].orEmpty(), Modifier.clickable { vm.save(entry) }, color = ZenTextMuted)
        if (page.evening || past) {
            Text("End-of-day reset", style = MaterialTheme.typography.titleLarge)
            Text("How was your day?")
            Row {
                (1..5).forEach { n ->
                    FilledIconToggleButton(entry.dayRating == n, { vm.save(entry.copy(dayRating = n)) }) { Text("$n") }
                }
            }
            OutlinedTextField(entry.win, { vm.save(entry.copy(win = it)) }, Modifier.fillMaxWidth(), label = { Text("One win") })
            OutlinedTextField(entry.happyMoment, { vm.save(entry.copy(happyMoment = it, gratitude = it)) },
                Modifier.fillMaxWidth(), label = { Text("A happy moment") })
            OutlinedTextField(entry.improve, { vm.save(entry.copy(improve = it)) }, Modifier.fillMaxWidth(), label = { Text("What could change?") })
            OutlinedTextField(entry.tomorrowPriority, { vm.save(entry.copy(tomorrowPriority = it)) },
                Modifier.fillMaxWidth(), label = { Text("Tomorrow’s first priority") })
        }
    }
}
