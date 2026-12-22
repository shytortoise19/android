package com.zenflow.app.ui.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.ui.habits.HabitsViewModel
import com.zenflow.app.ui.theme.*

@Composable
fun DashboardScreen(
    vm: DashboardViewModel,
    habits: HabitsViewModel,
    studyActions: @Composable (Boolean) -> Unit,
    profile: () -> Unit,
    journal: () -> Unit
) {
    val state by vm.page.collectAsStateWithLifecycle()
    val page = state ?: return
    val today by habits.uiState.collectAsStateWithLifecycle()
    var evening by rememberSaveable(page.date, page.evening) { mutableStateOf(page.evening) }
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
        .padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (evening) "Evening" else "Today", style = MaterialTheme.typography.headlineMedium)
                Text(DateUtils.formatDisplayDate(page.date), color = ZenTextMuted)
            }
            Image(painterResource(com.zenflow.app.R.drawable.reading_nook), null,
                Modifier.width(if (LocalDensity.current.fontScale > 1.2f) 40.dp else 72.dp))
            IconButton(onClick = profile) { Icon(Icons.Default.AccountCircle, "Profile and reports") }
        }
        if (page.evening) TextButton(onClick = { evening = !evening }) {
            Text(if (evening) "Back to Today" else "Evening reflection")
        }
        studyActions(evening)
        if (evening) {
            val entry = vm.draft(page.date, page)
            MoodPicker(page.entry(page.date)?.mood) { vm.save(entry.copy(mood = it)) }
            var show by rememberSaveable { mutableStateOf(false) }
            Button(onClick = journal) { Text("Open journal") }
            TextButton(onClick = { show = !show }) { Text(if (show) "Hide affirmation" else "Show affirmation") }
            if (show) {
                LaunchedEffect(page.date) { vm.loadAffirmation(page.date) }
                val text by vm.affirmation.collectAsStateWithLifecycle()
                Text(text, style = MaterialTheme.typography.titleMedium)
            }
        } else {
            Text("Three priorities", style = MaterialTheme.typography.titleLarge)
            val focus = LocalFocusManager.current
            repeat(3) { i ->
                val goal = page.goals.getOrNull(i)
                var text by rememberSaveable(page.date, goal?.id, goal?.text) { mutableStateOf(goal?.text.orEmpty()) }
                fun submit() {
                    vm.writeGoal(page.date, goal, text)
                    if (goal == null) text = "" else text = text.trim().ifEmpty { goal.text }
                    focus.clearFocus()
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (goal != null) Checkbox(goal.completed, { vm.tick(goal) })
                    else Text("${i+1}.", Modifier.width(36.dp), color = ZenTextMuted)
                    Box(Modifier.weight(1f)) {
                        if (text.isEmpty()) Text("Write a priority", color = ZenTextMuted)
                        BasicTextField(text, { text = it.take(120) }, Modifier.fillMaxWidth(),
                            singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = ZenTextPrimary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }))
                    }
                    if (text.isNotBlank() && text != goal?.text) TextButton(onClick = ::submit) { Text("Save") }
                }
                HorizontalDivider(color = ZenBorder)
            }
        }
        if (today.scheduled.isNotEmpty()) Text("Habits", style = MaterialTheme.typography.titleLarge)
        today.scheduled.forEach { item ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                habits.toggleHabit(item.entity.id, today.todayIso)
            }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(item.completedToday, null)
                Text("${item.entity.icon}  ${item.entity.name}", Modifier.padding(start = 12.dp))
            }
            HorizontalDivider(color = ZenBorder)
        }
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
    var yesterday by rememberSaveable(page.date) { mutableStateOf(false) }
    val day = if (yesterday) DateUtils.yesterdayIso(page.date) else page.date
    val entry = vm.draft(day, page)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(DateUtils.formatDisplayDate(day), style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = { yesterday = !yesterday }) { Text(if (yesterday) "Today" else "Yesterday") }
        MoodPicker(page.entry(day)?.mood) { vm.save(entry.copy(mood = it)) }
        OutlinedTextField(entry.content, { vm.save(entry.copy(content = it)) }, Modifier.fillMaxWidth(),
            label = { Text("Reflections") }, minLines = 5)
        Text(vm.status[day].orEmpty(), Modifier.clickable { vm.save(entry) }, color = ZenTextMuted)
        if (page.evening || yesterday) {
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
