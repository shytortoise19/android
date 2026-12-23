package com.zenflow.app.ui.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.domain.study.*
import com.zenflow.app.ui.pomodoro.PomodoroPhase
import com.zenflow.app.ui.pomodoro.FocusEngine
import com.zenflow.app.ui.theme.*
import java.time.LocalDate

@Composable
fun StudyActions(
    coach: StudyPlanViewModel,
    timer: FocusEngine,
    openTimer: () -> Unit,
    insights: Boolean = false
) {
    val log by coach.log.collectAsStateWithLifecycle()
    val now by coach.now.collectAsStateWithLifecycle()
    val timerState by timer.uiState.collectAsStateWithLifecycle()
    val day = now.toLocalDate()
    val plan = remember(log, day) { log.plan(day) }
    val due = remember(log, day) { log.revisions(day) }
    val next = plan.firstOrNull { it.done < it.goal }?.topic
        ?: due.firstOrNull()?.topic ?: log.topics.firstOrNull { it.status != "mastered" }
    val busy = timerState.phase != PomodoroPhase.IDLE
    var dialog by rememberSaveable { mutableStateOf("") }

    if (insights) {
        val week = remember(log, day) { log.review(day) }
        NotebookCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.HistoryEdu, null, Modifier.size(18.dp), tint = ZenTerracotta)
                Spacer(Modifier.width(6.dp))
                Text("Weekly check-in", style = MaterialTheme.typography.titleSmall, color = ZenTerracotta)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${week.completed} of ${week.planned} planned blocks" +
                    if (week.extra > 0) " · ${week.extra} extra" else "",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { dialog = "review" },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
            ) {
                Text("Weekly review · 5 min")
            }
        }
    } else NotebookCard(Modifier.fillMaxWidth()) {
        val eyebrow = when {
            busy -> "Focus in progress"
            next == null -> "Plan your study"
            plan.isNotEmpty() && plan.all { it.done >= it.goal } && due.isEmpty() -> "Plan complete · Optional extra"
            else -> "Up next"
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoStories, null, Modifier.size(18.dp), tint = ZenTerracotta)
            Spacer(Modifier.width(6.dp))
            Text(
                eyebrow,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = ZenTerracotta
            )
        }
        Spacer(Modifier.height(8.dp))
        if (busy) {
            Text(timerState.taskLabel.ifBlank { "Focus session" }, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = openTimer,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
            ) {
                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Return to timer")
            }
        } else if (next != null) {
            Text(next.title(), style = MaterialTheme.typography.titleLarge)
            plan.find { it.topic.id == next.id }?.let { target ->
                Spacer(Modifier.height(4.dp))
                Text(
                    "${target.done} of ${target.goal} Pomodoros complete",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZenTextMuted
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (target.done.toFloat() / target.goal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                    color = ZenForest,
                    trackColor = ZenSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { timer.startStudy(next, false); openTimer() },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
            ) {
                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Start · 25 min")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { timer.startStudy(next, true); openTimer() },
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ZenForest.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ZenForest),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
            ) {
                Text("Just do 2 minutes")
            }
        } else {
            Text(
                "Choose a subject and how many 25-minute sessions to aim for.",
                style = MaterialTheme.typography.bodyMedium,
                color = ZenTextMuted
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (next == null && !busy) {
                Button(
                    onClick = { dialog = "plan" },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp)
                ) {
                    Icon(Icons.Outlined.EventNote, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Study plan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                OutlinedButton(
                    onClick = { dialog = "plan" },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ZenTextPrimary.copy(alpha = 0.35f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ZenTextPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Outlined.EventNote, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Study plan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!busy) {
                OutlinedButton(
                    onClick = openTimer,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ZenTextPrimary.copy(alpha = 0.35f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ZenTextPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Outlined.Timer, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Free focus", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (due.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PastelHoney,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { dialog = "revision" }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Review due · ${due.first().topic.title()}" + if (due.size > 1) " +${due.size - 1}" else "",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = ZenTextPrimary
                        ),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(Icons.Default.ChevronRight, null, Modifier.size(16.dp), tint = ZenTextMuted)
                }
            }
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
        if (review.extra > 0) Text("${review.extra} extra blocks beyond individual targets")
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
