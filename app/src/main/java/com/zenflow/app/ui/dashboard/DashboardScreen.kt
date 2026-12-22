package com.zenflow.app.ui.dashboard

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.core.util.dueOn
import com.zenflow.app.ui.habits.HabitsViewModel
import com.zenflow.app.ui.pomodoro.FocusEngine
import com.zenflow.app.ui.pomodoro.PomodoroPhase
import com.zenflow.app.ui.theme.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(
    vm: DashboardViewModel, habits: HabitsViewModel, timer: FocusEngine,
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
    val checked by vm.completions.collectAsStateWithLifecycle(emptyList())
    val todos by vm.major.collectAsStateWithLifecycle(emptyList())
    val water by vm.water.collectAsStateWithLifecycle(emptyList())
    var selected by vm.selectedDate
    val day = selected ?: page.date
    val date = LocalDate.parse(day)
    val today = day == page.date
    LaunchedEffect(today) { if (today) selected = null }
    val future = day > page.date
    val due = schedule.habits.filter { it.entity.createdAt.take(10) <= day && it.entity.dueOn(date) }
    val tasks = page.goals.filter { it.dateIso == day }
    val major = todos.filter { it.dueDateIso == day || (today && it.dueDateIso.isBlank()) }
    val glasses = water.firstOrNull { it.dateIso == day }?.glasses ?: 0
    val entry = vm.draft(day, page)
    val mood = moodOptionFor(vm.drafts[day]?.mood ?: page.entry(day)?.mood)
    var pickMood by rememberSaveable(day) { mutableStateOf(false) }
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
            Paper("Habits", Icons.Default.Eco, ZenSurface, openHabits) {
                if (due.isEmpty()) TextButton(openHabits) { Text(if (today) "Add habit" else "View habits") }
                due.take(3).forEach { item ->
                    val id = item.entity.id
                    CheckLine(item.entity.name, checked.any { it.habitId == id && it.dateIso == day }, !future) {
                        habits.toggleHabit(id, day)
                    }
                }
                if (due.size > 3) TextButton(openHabits) { Text("All habits") }
            }
        }, {
            Paper("Major to-do", Icons.Default.Checklist, ZenSurface, planner) {
                tasks.take(3).forEach { task -> CheckLine(task.text, task.completed) { vm.tick(task) } }
                major.take((3 - tasks.size).coerceAtLeast(0)).forEach { task ->
                    CheckLine(task.text, task.completed) { vm.tick(task) }
                }
                TextButton({ add = true }) { Text("+ Add task") }
            }
        })
        PairRow({
            Paper("Mood", Icons.Default.SentimentSatisfied, PastelCoral, if (future) null else journal) {
                if (future) Text("Check in on the day")
                else if (mood == null) {
                    ZEN_MOODS.chunked(2).forEach { options ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            options.forEach { option ->
                                IconButton({ vm.save(entry.copy(mood = option.score)) },
                                    Modifier.semantics { contentDescription = option.label }) {
                                    Text(option.emoji, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        }
                    }
                } else {
                    Text("${mood.emoji}  ${mood.label}", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton({ pickMood = true }, Modifier.fillMaxWidth()) { Text("Change") }
                }
            }
        }, {
            Paper("Water", Icons.Default.LocalDrink, PastelSky) {
                Text("$glasses / 8 glasses", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(progress = { (glasses / 8f).coerceAtMost(1f) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = ZenForest)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ vm.water(day, -1) }, enabled = !future && glasses > 0) {
                        Icon(Icons.Default.Remove, "Remove one glass")
                    }
                    FilledTonalButton({ vm.water(day, 1) }, Modifier.weight(1f), enabled = !future,
                        contentPadding = PaddingValues(0.dp)) { Text("+1") }
                }
            }
        })
        if (!future) TextButton(journal) { Text(if (today && page.evening) "Evening journal · End-of-day reset" else "Open journal") }
        vm.status[day]?.let { message ->
            Text(message, Modifier.clickable { vm.save(entry) }, color = ZenTextMuted)
        }
    }
    if (pickMood) AlertDialog(onDismissRequest = { pickMood = false },
        title = { Text("How are you feeling?") },
        text = {
            Column {
                ZEN_MOODS.forEach { option ->
                    TextButton({
                        vm.save(entry.copy(mood = option.score))
                        pickMood = false
                    }, Modifier.fillMaxWidth()) { Text("${option.emoji}   ${option.label}") }
                }
            }
        }, confirmButton = { TextButton({ pickMood = false }) { Text("Cancel") } })
    if (add) {
        var title by rememberSaveable(day) { mutableStateOf("") }
        AlertDialog(onDismissRequest = { add = false }, title = { Text("New task · $day") },
            text = { OutlinedTextField(title, { title = it.take(120) }, singleLine = true, label = { Text("Task") }) },
            confirmButton = { TextButton({ vm.writeGoal(day, null, title); add = false }, enabled = title.isNotBlank()) { Text("Save") } },
            dismissButton = { TextButton({ add = false }) { Text("Cancel") } })
    }
    detail?.let { text ->
        AlertDialog(onDismissRequest = { detail = null }, text = { Text(text) },
            confirmButton = { TextButton({ detail = null }) { Text("Close") } })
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

@Composable
private fun Paper(title: String, icon: ImageVector, tint: Color, action: (() -> Unit)? = null,
                  body: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = tint,
        border = BorderStroke(1.dp, ZenTextPrimary.copy(alpha = .22f))) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .then(if (action == null) Modifier else Modifier.clickable(onClick = action)),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(18.dp), tint = ZenForest)
                Spacer(Modifier.width(5.dp))
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                if (action != null) Icon(Icons.Default.ChevronRight, null, Modifier.size(14.dp))
            }
            body()
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun Excerpt(text: String, lines: Int = 4) {
    Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = lines, overflow = TextOverflow.Ellipsis)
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
