package com.zenflow.app.ui.study

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.domain.study.*
import com.zenflow.app.ui.pomodoro.PomodoroPhase
import com.zenflow.app.ui.pomodoro.PomodoroViewModel
import com.zenflow.app.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun StudyActions(
    coach: StudyPlanViewModel,
    timer: PomodoroViewModel,
    compact: Boolean,
    openTimer: () -> Unit,
    openHabits: () -> Unit = {}
) {
    val log by coach.log.collectAsStateWithLifecycle()
    val now by coach.now.collectAsStateWithLifecycle()
    val goals by coach.todayGoals.collectAsStateWithLifecycle()
    val timerState by timer.uiState.collectAsStateWithLifecycle()
    val day = now.toLocalDate()
    val plan = remember(log, day) { log.plan(day) }
    val due = remember(log, day) { log.revisions(day) }
    val next = plan.firstOrNull { it.done < it.goal }?.topic ?: due.firstOrNull()?.topic
        ?: log.topics.firstOrNull { it.status != "mastered" }
    val busy = timerState.phase != PomodoroPhase.IDLE
    var dialog by rememberSaveable { mutableStateOf("") }
    val sunday = day.dayOfWeek == DayOfWeek.SUNDAY

    ZenCard(Modifier.fillMaxWidth()) {
        Text(if (busy) "Focus in progress" else if (next == null) "Plan your study" else if (plan.isNotEmpty() && plan.all { it.done >= it.goal } && due.isEmpty()) "Plan complete · Optional extra session" else "Up next",
            style = MaterialTheme.typography.labelMedium, color = ZenForest)
        if (busy) {
            Text(timerState.taskLabel.ifBlank { "Focus session" }, style = MaterialTheme.typography.titleLarge)
            Button(onClick = openTimer, modifier = Modifier.fillMaxWidth()) { Text("Return to timer") }
        } else if (next != null) {
            Text(next.title(), style = MaterialTheme.typography.titleLarge)
            plan.find { it.topic.id == next.id }?.let {
                Text("${it.done} of ${it.goal} Pomodoros complete", color = ZenTextMuted)
            }
            Button(onClick = { timer.startStudy(next, false); openTimer() },
                modifier = Modifier.fillMaxWidth()) { Text("Start · 25 min") }
            OutlinedButton(onClick = { timer.startStudy(next, true); openTimer() },
                modifier = Modifier.fillMaxWidth()) { Text("Just do 2 minutes") }
        } else {
            Text("Choose a subject and how many 25-minute sessions to aim for.")
        }
        TextButton(onClick = { dialog = "plan" }) {
            Text(if (plan.isEmpty()) "Plan study sessions" else "Today's plan · ${plan.sumOf { it.done }}/${plan.sumOf { it.goal }} Pomodoros")
        }
        if (due.isNotEmpty()) {
            TextButton(onClick = { dialog = "revision" }) {
                Text("Review due · ${due.first().topic.title()}" + if (due.size > 1) " +${due.size - 1}" else "")
            }
        }
        if (compact && now.hour < 12) {
            TextButton(onClick = { dialog = "tasks" }) {
                Text("Morning plan · ${goals.size.coerceAtMost(3)}/3 tasks")
            }
        } else if (compact && now.hour >= 18) {
            TextButton(onClick = openHabits) { Text("Evening check-in · Tick habits") }
        }
        if (!compact || sunday) {
            TextButton(onClick = { dialog = "review" }) { Text("Weekly review · 5 min") }
        }
    }
    val close = { dialog = "" }
    when (dialog) {
        "plan" -> PlanDialog(log, day, coach, close)
        "revision" -> StudyDialog("Revision queue", close) {
            Text("Revisit topics 1, 3, 7 and 21 days after first studying them. A logged session clears outstanding reviews.")
            due.forEach { revision ->
                Text(revision.topic.title(), style = MaterialTheme.typography.titleMedium)
                Text("Due ${DateUtils.formatShortDate(revision.due.toString())}")
                Button(enabled = !busy, onClick = {
                    timer.startStudy(revision.topic, true)
                    close()
                    openTimer()
                }) { Text("Review for 2 minutes") }
            }
        }
        "tasks" -> StudyDialog("Three priorities", close) {
            goals.take(3).forEach { Text(it.text) }
            var first by rememberSaveable { mutableStateOf("") }
            var second by rememberSaveable { mutableStateOf("") }
            var third by rememberSaveable { mutableStateOf("") }
            val slots = 3 - goals.size
            if (slots > 0) OutlinedTextField(first, { first = it }, label = { Text("Next priority") }, singleLine = true)
            if (slots > 1) OutlinedTextField(second, { second = it }, label = { Text("Another task") }, singleLine = true)
            if (slots > 2) OutlinedTextField(third, { third = it }, label = { Text("Last task") }, singleLine = true)
            if (slots > 0) Button(onClick = {
                coach.addGoals(listOf(first, second, third))
                close()
            }, enabled = listOf(first, second, third).any { it.isNotBlank() }) { Text("Add to Daily Planner") }
        }
        "review" -> WeeklyDialog(log, day, coach, close)
    }
}

@Composable
private fun StudyDialog(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }, confirmButton = { TextButton(onClick = close) { Text("Close") } })
}

@Composable
private fun PlanDialog(log: StudyLog, today: LocalDate, coach: StudyPlanViewModel, close: () -> Unit) {
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val date = today.plusDays(offset.toLong())
    val plan = log.plan(date)
    var newSubject by rememberSaveable { mutableStateOf("") }
    var count by rememberSaveable { mutableIntStateOf(3) }
    StudyDialog("Study plan", close) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { offset-- }) { Text("Earlier") }
            Text(if (offset == 0) "Today" else DateUtils.formatShortDate(date.toString()), Modifier.weight(1f))
            TextButton(onClick = { offset++ }) { Text("Later") }
        }
        Text("Each Pomodoro is 25 minutes. Two-minute sessions keep your streak going.")
        if (offset < 0 && plan.isEmpty()) Text("No plan for this day.")
        log.topics.sortedByDescending { topic -> plan.any { it.topic.id == topic.id } }.forEach { topic ->
            val target = plan.find { it.topic.id == topic.id }
            if (offset >= 0 || target != null) {
                Text(topic.title(), style = MaterialTheme.typography.titleMedium)
                if (target != null) Text("${target.done} done · ${target.goal} planned")
                if (offset >= 0) {
                    if (target == null) {
                        OutlinedButton(onClick = { coach.setTarget(date, topic.id, "", 1) }) { Text("Add Pomodoro") }
                    } else {
                        Counter(target.goal, 0) { coach.setTarget(date, topic.id, "", it) }
                    }
                }
            }
        }
        if (offset >= 0) {
            HorizontalDivider()
            OutlinedTextField(newSubject, { newSubject = it.take(80) }, label = { Text("New subject") },
                placeholder = { Text("Physics") }, singleLine = true)
            Counter(count, 1) { count = it }
            Button(enabled = newSubject.isNotBlank(), onClick = {
                coach.setTarget(date, null, newSubject, count)
                close()
            }) { Text("Add to plan") }
        }
    }
}

@Composable
private fun Counter(value: Int, minimum: Int, change: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(enabled = value > minimum, onClick = { change(value - 1) }) { Text("−") }
        Text("$value × 25 min", Modifier.weight(1f))
        TextButton(enabled = value < 24, onClick = { change(value + 1) }) { Text("+") }
    }
}

@Composable
private fun WeeklyDialog(log: StudyLog, today: LocalDate, coach: StudyPlanViewModel, close: () -> Unit) {
    var weeks by rememberSaveable { mutableIntStateOf(0) }
    val review = remember(log, today, weeks) { log.review(today.minusWeeks(weeks.toLong())) }
    var change by rememberSaveable(review.monday.toString(), review.change) { mutableStateOf(review.change) }
    StudyDialog("Weekly review", close) {
        Text("Week of ${DateUtils.formatShortDate(review.monday.toString())}")
        Row {
            TextButton(onClick = { weeks++ }) { Text("Previous") }
            TextButton(enabled = weeks > 0, onClick = { weeks-- }) { Text("Next") }
        }
        Text("${review.completed} of ${review.planned} planned Pomodoros completed")
        Text("Best day · " + (review.bestDay?.let { DateUtils.formatDisplayDate(it) } ?: "No study yet"))
        Text("Least study time · " + (review.leastStudied ?: "No subjects yet"))
        Text("Early stops", style = MaterialTheme.typography.titleMedium)
        if (review.distractions.isEmpty()) Text("No reasons recorded")
        review.distractions.entries.sortedByDescending { it.value }.forEach { (reason, n) -> Text("$reason · $n") }
        OutlinedTextField(change, { change = it.take(300) }, label = { Text("One change for next week") }, minLines = 2)
        Button(enabled = change.isNotBlank(), onClick = {
            coach.saveReview(review.monday, change)
            close()
        }) { Text("Save reflection") }
    }
}
