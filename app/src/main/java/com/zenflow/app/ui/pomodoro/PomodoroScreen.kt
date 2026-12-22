package com.zenflow.app.ui.pomodoro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.ui.theme.ZenCard
import com.zenflow.app.ui.theme.ZenForest
import com.zenflow.app.ui.theme.ZenMint
import com.zenflow.app.ui.theme.ZenProgressRing
import com.zenflow.app.ui.theme.ZenSurfaceVariant
import com.zenflow.app.ui.theme.ZenTextMuted
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun PomodoroScreen(viewModel: PomodoroViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var askReason by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var resumeOnDismiss by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    fun keepGoing() {
        askReason = false
        if (resumeOnDismiss && !state.isRunning) viewModel.startOrPause()
    }
    if (askReason) {
        AlertDialog(
            onDismissRequest = ::keepGoing,
            title = { Text("What got in the way?") },
            text = {
                Column {
                    listOf("Phone", "Tired", "Too hard", "Interrupted", "Other").forEach { reason ->
                        TextButton(onClick = {
                            askReason = false
                            viewModel.stopEarly(reason)
                        }) { Text(reason) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { askReason = false; viewModel.stopEarly(null) }) { Text("Stop without a note") }
            },
            dismissButton = { TextButton(onClick = ::keepGoing) { Text("Continue") } }
        )
    }

    var showGoalDialog by remember { mutableStateOf(false) }
    var goalInput by remember(state.dailyGoalMinutes) { mutableStateOf(state.dailyGoalMinutes.toString()) }

    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("Edit Daily Focus Goal") },
            text = {
                OutlinedTextField(
                    value = goalInput,
                    onValueChange = { goalInput = it.filter(Char::isDigit) },
                    label = { Text("Daily goal (minutes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val mins = goalInput.toIntOrNull()
                    if (mins != null) viewModel.updateDailyGoalMinutes(mins)
                    showGoalDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") }
            }
        )
    }

    val mins = state.secondsLeft / 60
    val secs = state.secondsLeft % 60
    val formattedClock = "%02d:%02d".format(mins, secs)
    val elapsedFraction = if (state.totalPhaseSeconds > 0) {
        ((state.totalPhaseSeconds - state.secondsLeft).toFloat() / state.totalPhaseSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val dailyGoalPct = if (state.dailyGoalMinutes > 0) {
        ((state.todayTotalMinutes.toFloat() / state.dailyGoalMinutes.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Card 1: Setup ("Get ready to focus") OR Active Focus Dial ("Focus period (1 of N)")
        item {
            Spacer(Modifier.height(4.dp))
            ZenCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = ZenForest
            ) {
                if (state.phase == PomodoroPhase.IDLE) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Get ready to focus",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "For longer sessions, we'll add short breaks so you can recharge.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))

                        // Stepper Box (minutes + up/down arrows)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp)
                                ) {
                                    Text(
                                        "${state.totalSessionMinutes}",
                                        fontSize = 38.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        "mins",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.75f)
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .background(Color.White.copy(alpha = 0.08f))
                                ) {
                                    IconButton(onClick = { viewModel.adjustSessionMinutes(5) }) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Increase minutes", tint = Color.White)
                                    }
                                    IconButton(onClick = { viewModel.adjustSessionMinutes(-5) }) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Decrease minutes", tint = Color.White)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = when (state.plannedBreaks) {
                                0 -> "No breaks"
                                1 -> "You'll have 1 break"
                                else -> "You'll have ${state.plannedBreaks} breaks"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = state.skipBreaks,
                                onCheckedChange = viewModel::toggleSkipBreaks,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = ZenMint,
                                    checkmarkColor = ZenForest,
                                    uncheckedColor = Color.White.copy(alpha = 0.7f)
                                )
                            )
                            Text("Skip breaks", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = state.taskLabel,
                            onValueChange = viewModel::updateTaskLabel,
                            label = { Text("What are you focusing on?", color = Color.White.copy(alpha = 0.8f)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = ZenMint,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = viewModel::startOrPause,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ZenMint,
                                contentColor = ZenForest
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Start focus session", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    // Active Focus Period / Break Ticked Dial
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (state.phase == PomodoroPhase.WORK) {
                                    "Focus period (${state.currentPeriodIndex} of ${state.totalPeriods})"
                                } else {
                                    "Break (${state.currentPeriodIndex} of ${state.totalPeriods - 1})"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            if (state.taskLabel.isNotBlank()) {
                                Text(
                                    state.taskLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ZenMint
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        TickedFocusDial(
                            elapsedFraction = elapsedFraction,
                            formattedClock = formattedClock,
                            isBreak = state.phase == PomodoroPhase.BREAK
                        )
                        Spacer(Modifier.height(18.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = ZenMint
                            ) {
                                IconButton(onClick = viewModel::startOrPause) {
                                    Icon(
                                        imageVector = if (state.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (state.isRunning) "Pause" else "Resume",
                                        tint = ZenForest
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                IconButton(onClick = {
                                    if (state.phase == PomodoroPhase.WORK) {
                                        resumeOnDismiss = state.isRunning
                                        if (state.isRunning) viewModel.startOrPause()
                                        askReason = true
                                    } else viewModel.reset()
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Stop,
                                        contentDescription = "Stop session",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        val upNextText = when {
                            state.phase == PomodoroPhase.BREAK -> "Up next: Focus period ${state.currentPeriodIndex + 1}"
                            state.currentPeriodIndex < state.totalPeriods -> "Up next: ${state.breakMinutes} min break"
                            else -> "Final focus period"
                        }
                        Text(upNextText, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                    }
                }
            }
        }

        // Card 2: Daily Progress (Yesterday | Daily Goal Ring | Streak)
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daily progress", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { showGoalDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit daily goal")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Yesterday", style = MaterialTheme.typography.labelMedium)
                        Text("${state.yesterdayMinutes}", style = MaterialTheme.typography.titleLarge)
                        Text("minutes", style = MaterialTheme.typography.labelMedium)
                    }
                    val goalLabel = if (state.dailyGoalMinutes % 60 == 0) {
                        "${state.dailyGoalMinutes / 60} hr"
                    } else {
                        "${state.dailyGoalMinutes}m"
                    }
                    ZenProgressRing(
                        percent = dailyGoalPct,
                        color = ZenForest,
                        size = 96.dp,
                        strokeWidth = 9.dp,
                        label = goalLabel
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Streak", style = MaterialTheme.typography.labelMedium)
                        Text("${state.focusStreakDays}", style = MaterialTheme.typography.titleLarge)
                        Text("days", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Completed: ${state.todayTotalMinutes} minutes",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZenTextMuted,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }

        // Card 3: Tag as Study Session
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tag as Study Session", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Automatically logs completed focus time into Study Tracker",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Switch(
                        checked = state.isStudyTagged,
                        onCheckedChange = viewModel::setStudyTagged,
                        enabled = state.phase == PomodoroPhase.IDLE
                    )
                }
                if (state.isStudyTagged) {
                    Spacer(Modifier.height(8.dp))
                    if (state.studyTopics.isEmpty()) {
                        Text(
                            "Add a topic in Study Tracker first to link this session.",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZenTextMuted
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.studyTopics.forEach { topic ->
                                val label = if (topic.subject.isNotBlank()) {
                                    "${topic.topic} (${topic.subject})"
                                } else topic.topic
                                FilterChip(
                                    selected = state.selectedStudyTopicId == topic.id,
                                    onClick = { viewModel.selectStudyTopic(topic.id) },
                                    enabled = state.phase == PomodoroPhase.IDLE,
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Today's Sessions
        if (state.todaySessions.isNotEmpty()) {
            item {
                Text("Today's Sessions (${state.todaySessions.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(state.todaySessions, key = { it.id }) { session ->
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(session.label, style = MaterialTheme.typography.titleMedium)
                                if (session.isStudyTagged) {
                                    Surface(shape = RoundedCornerShape(50), color = ZenSurfaceVariant) {
                                        Text(
                                            "Study",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text("Completed at ${session.completedAtLabel}", style = MaterialTheme.typography.labelMedium)
                        }
                        Text("${session.durationMinutes} min", color = ZenForest)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun TickedFocusDial(
    elapsedFraction: Float,
    formattedClock: String,
    isBreak: Boolean
) {
    val totalTicks = 24
    val activeTicks = (elapsedFraction * totalTicks).roundToInt()
    val growthIcon = when {
        isBreak -> "☕"
        elapsedFraction < 0.33f -> "🌱"
        elapsedFraction < 0.75f -> "🪴"
        else -> "🌿"
    }

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(196.dp)) {
        Canvas(modifier = Modifier.size(196.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f - 8.dp.toPx()
            val innerR = outerR - 14.dp.toPx()

            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = outerR + 6.dp.toPx(),
                center = center
            )

            for (i in 0 until totalTicks) {
                val angleRad = ((-90.0 + i * (360.0 / totalTicks)) * PI / 180.0).toFloat()
                val start = Offset(
                    x = center.x + innerR * cos(angleRad),
                    y = center.y + innerR * sin(angleRad)
                )
                val end = Offset(
                    x = center.x + outerR * cos(angleRad),
                    y = center.y + outerR * sin(angleRad)
                )
                drawLine(
                    color = if (i < activeTicks) ZenMint else Color.White.copy(alpha = 0.25f),
                    start = start,
                    end = end,
                    strokeWidth = if (i == activeTicks) 4.dp.toPx() else 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(growthIcon, fontSize = 34.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                text = formattedClock,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}
