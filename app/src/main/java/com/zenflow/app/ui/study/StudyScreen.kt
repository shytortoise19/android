package com.zenflow.app.ui.study

import androidx.compose.material3.HorizontalDivider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.domain.study.HeatmapMode
import com.zenflow.app.domain.study.StudyActivityCalculator
import com.zenflow.app.ui.theme.ZenBorder
import com.zenflow.app.ui.theme.ZenCard
import com.zenflow.app.ui.theme.ZenDeleteButton
import com.zenflow.app.ui.theme.ZenForest
import com.zenflow.app.ui.theme.ZenGold
import com.zenflow.app.ui.theme.ZenOlive
import com.zenflow.app.ui.theme.ZenRose
import com.zenflow.app.ui.theme.ZenSurfaceVariant
import com.zenflow.app.ui.theme.ZenTerracotta
import com.zenflow.app.ui.theme.ZenTextMuted

@Composable
fun StudyScreen(
    studyActions: @Composable (Boolean) -> Unit,
    onOpenTopicDetail: (String) -> Unit,
    viewModel: StudyViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showTopicForm by remember { mutableStateOf(false) }
    var editingTopicId by remember { mutableStateOf<String?>(null) }
    var topicName by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("in_progress") }
    var topicError by remember { mutableStateOf<String?>(null) }

    var showSessionForm by remember { mutableStateOf(false) }
    var sessionTopicId by remember(state.allTopics) {
        mutableStateOf(state.allTopics.firstOrNull()?.id.orEmpty())
    }
    var sessionDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var sessionStartTime by remember { mutableStateOf("") }
    var sessionDuration by remember { mutableStateOf("30") }
    var sessionSummary by remember { mutableStateOf("") }
    var sessionNotes by remember { mutableStateOf("") }
    var sessionError by remember { mutableStateOf<String?>(null) }

    fun resetTopicForm() {
        editingTopicId = null
        topicName = ""
        subject = ""
        status = "in_progress"
        topicError = null
        showTopicForm = false
    }

    fun resetSessionForm() {
        sessionDate = DateUtils.todayIso()
        sessionStartTime = ""
        sessionDuration = "30"
        sessionSummary = ""
        sessionNotes = ""
        sessionError = null
        showSessionForm = false
    }

    var insights by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(!insights, { insights = false }, { Text("Study") })
                FilterChip(insights, { insights = true }, { Text("Insights") })
            }
        }
        item { studyActions(insights) }
        if (insights) {

        // Summary Metrics Card (Total Topics, In Progress, Mastered, Total Study Time)
        item {
            Spacer(Modifier.height(4.dp))
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${state.totalTopics}", style = MaterialTheme.typography.titleLarge)
                        Text("Total Topics", style = MaterialTheme.typography.labelMedium)
                    }
                    Column {
                        Text("${state.inProgressCount}", style = MaterialTheme.typography.titleLarge, color = ZenTerracotta)
                        Text("In Progress", style = MaterialTheme.typography.labelMedium)
                    }
                    Column {
                        Text("${state.masteredCount}", style = MaterialTheme.typography.titleLarge, color = ZenOlive)
                        Text("Mastered", style = MaterialTheme.typography.labelMedium)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            StudyActivityCalculator.formatDuration(state.totalStudyMinutes),
                            style = MaterialTheme.typography.titleLarge,
                            color = ZenForest
                        )
                        Text("Study Time", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (state.studyStreakDays > 0) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ZenSurfaceVariant
                    ) {
                        Text(
                            "🔥 ${state.studyStreakDays}-day study streak",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Daily Study Activity Heatmap
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Study Activity", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = state.heatmapMode == HeatmapMode.MONTHLY,
                            onClick = { viewModel.setHeatmapMode(HeatmapMode.MONTHLY) },
                            label = { Text("Month") }
                        )
                        FilterChip(
                            selected = state.heatmapMode == HeatmapMode.YEARLY,
                            onClick = { viewModel.setHeatmapMode(HeatmapMode.YEARLY) },
                            label = { Text("Year") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.shiftPeriod(-1) }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous period")
                    }
                    Text(state.heatmapGrid.periodLabel, style = MaterialTheme.typography.titleMedium)
                    IconButton(
                        onClick = { viewModel.shiftPeriod(1) },
                        enabled = state.canGoNextPeriod
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next period")
                    }
                }

                // 7-row day-of-week heatmap grid
                val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
                val selectedIso = state.selectedDateDetail?.dateIso
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        dayLabels.forEach { lbl ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(if (state.heatmapMode == HeatmapMode.MONTHLY) 36.dp else 22.dp)
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.heatmapGrid.weeks.forEach { week ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                week.forEach { cell ->
                                    if (cell == null) {
                                        Spacer(Modifier.size(if (state.heatmapMode == HeatmapMode.MONTHLY) 36.dp else 22.dp))
                                    } else {
                                        val bg = when (cell.intensityLevel) {
                                            0 -> ZenSurfaceVariant
                                            1 -> ZenForest.copy(alpha = 0.25f)
                                            2 -> ZenForest.copy(alpha = 0.48f)
                                            3 -> ZenForest.copy(alpha = 0.74f)
                                            else -> ZenForest
                                        }
                                        val isSelected = cell.dateIso == selectedIso
                                        Box(
                                            modifier = Modifier
                                                .size(if (state.heatmapMode == HeatmapMode.MONTHLY) 36.dp else 22.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(bg)
                                                .border(
                                                    width = if (isSelected) 1.5.dp else 0.dp,
                                                    color = if (isSelected) ZenTerracotta else Color.Transparent,
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                                .clickable(onClickLabel = "${cell.dateIso}, ${cell.totalMinutes} minutes") { viewModel.selectDate(cell.dateIso) }
                                        ) {
                                            if (state.heatmapMode == HeatmapMode.MONTHLY) {
                                                Text(cell.dateIso.takeLast(2).trimStart('0'),
                                                    modifier = Modifier.align(Alignment.Center),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (cell.intensityLevel >= 3) Color.White else MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Less ", style = MaterialTheme.typography.labelMedium)
                    listOf(0f, 0.25f, 0.48f, 0.74f, 1f).forEach { alpha ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .size(11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (alpha == 0f) ZenSurfaceVariant else ZenForest.copy(alpha = alpha))
                        )
                    }
                    Text(" More", style = MaterialTheme.typography.labelMedium)
                }

                // Selected Date Detail Panel
                state.selectedDateDetail?.let { detail ->
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ZenSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(detail.formattedDate, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${StudyActivityCalculator.formatDuration(detail.totalMinutes)} · ${detail.sessionCount} session(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZenForest
                            )
                            val topics = state.allTopics.associateBy { it.id }
                            val subjects = detail.sessions.groupBy { entry ->
                                topics[entry.session.topicId]?.subject?.ifBlank { entry.topicName } ?: entry.topicName
                            }
                            if (detail.sessions.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                            if (subjects.isEmpty()) Text("No study logged", color = ZenTextMuted)
                            subjects.forEach { (subject, entries) ->
                                val minutes = entries.sumOf { it.session.durationMinutes }
                                Text("$subject · ${StudyActivityCalculator.formatDuration(minutes)}")
                                Text(entries.map { it.topicName }.distinct().joinToString(", "),
                                    style = MaterialTheme.typography.labelMedium)
                            }
                            detail.sessions.forEach { item ->
                                if (item.session.summary.isNotBlank() || item.session.notes.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "• ${item.topicName}: ${item.session.summary.ifBlank { item.session.notes }}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        } else {
        // Action Pills: + Add Topic | + Log Session
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        showSessionForm = false
                        showTopicForm = !showTopicForm
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZenTerracotta),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (showTopicForm) "Close Topic" else "Add Topic")
                }
                Button(
                    onClick = {
                        showTopicForm = false
                        if (sessionTopicId.isBlank()) {
                            sessionTopicId = state.allTopics.firstOrNull()?.id.orEmpty()
                        }
                        showSessionForm = !showSessionForm
                    },
                    enabled = state.allTopics.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (showSessionForm) "Close Log" else "Log Session")
                }
            }
        }

        // Collapsible Add/Edit Topic Form
        item {
            AnimatedVisibility(
                visible = showTopicForm,
                enter = fadeIn(tween(420)) + expandVertically(tween(420)),
                exit = fadeOut(tween(320)) + shrinkVertically(tween(320))
            ) {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (editingTopicId != null) "Edit Study Topic" else "Add Study Topic",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = topicName,
                        onValueChange = { topicName = it; topicError = null },
                        label = { Text("Topic name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (topicError != null) {
                        Text(topicError!!, color = ZenRose, style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject / category (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        STUDY_STATUS_OPTIONS.forEach { (key, label) ->
                            FilterChip(
                                selected = status == key,
                                onClick = { status = key },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (topicName.trim().isEmpty()) {
                                    topicError = "Please enter a topic name."
                                } else {
                                    viewModel.saveTopic(editingTopicId, topicName, subject, status)
                                    resetTopicForm()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ZenTerracotta),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(if (editingTopicId != null) "Update" else "Save Topic")
                        }
                        OutlinedButton(onClick = { resetTopicForm() }, shape = RoundedCornerShape(50)) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        // Collapsible Log Study Session Form
        item {
            AnimatedVisibility(
                visible = showSessionForm,
                enter = fadeIn(tween(420)) + expandVertically(tween(420)),
                exit = fadeOut(tween(320)) + shrinkVertically(tween(320))
            ) {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Log Study Session", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Topic", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.allTopics.forEach { t ->
                            FilterChip(
                                selected = sessionTopicId == t.id,
                                onClick = { sessionTopicId = t.id },
                                label = { Text(t.topic) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sessionDate,
                            onValueChange = { sessionDate = it },
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sessionStartTime,
                            onValueChange = { sessionStartTime = it },
                            label = { Text("Time (optional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sessionDuration,
                        onValueChange = { sessionDuration = it.filter(Char::isDigit); sessionError = null },
                        label = { Text("Duration (minutes)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (sessionError != null) {
                        Text(sessionError!!, color = ZenRose, style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sessionSummary,
                        onValueChange = { sessionSummary = it },
                        label = { Text("What was studied") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sessionNotes,
                        onValueChange = { sessionNotes = it },
                        label = { Text("Session notes (optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val mins = sessionDuration.toIntOrNull() ?: 0
                                if (sessionTopicId.isBlank() || mins <= 0) {
                                    sessionError = "Select a topic and enter duration > 0."
                                } else {
                                    viewModel.logStudySession(
                                        topicId = sessionTopicId,
                                        dateIso = sessionDate,
                                        startTime = sessionStartTime,
                                        durationMinutes = mins,
                                        summary = sessionSummary,
                                        notes = sessionNotes
                                    )
                                    resetSessionForm()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("Save Session")
                        }
                        OutlinedButton(onClick = { resetSessionForm() }, shape = RoundedCornerShape(50)) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        // Topic Filter Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.statusFilter == "all",
                    onClick = { viewModel.setFilter("all") },
                    label = { Text("All") }
                )
                STUDY_STATUS_OPTIONS.forEach { (key, label) ->
                    FilterChip(
                        selected = state.statusFilter == key,
                        onClick = { viewModel.setFilter(key) },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Clickable Topic List
        if (state.topics.isEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No study topics yet. Tap + Add Topic to begin your study journal.",
                        color = ZenTextMuted
                    )
                }
            }
        } else {
            items(state.topics, key = { it.topic.id }) { summary ->
                val item = summary.topic
                ZenCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTopicDetail(item.id) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.topic, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StudyStatusBadge(item.status)
                                if (item.subject.isNotBlank()) {
                                    Text(item.subject, style = MaterialTheme.typography.labelMedium, color = ZenTerracotta)
                                }
                            }
                        }
                        IconButton(onClick = {
                            editingTopicId = item.id
                            topicName = item.topic
                            subject = item.subject
                            status = item.status
                            showSessionForm = false
                            showTopicForm = true
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit topic")
                        }
                        ZenDeleteButton(
    contentDescription = "Delete topic",
    onConfirm = {
                            if (editingTopicId == item.id) resetTopicForm()
                            viewModel.deleteTopic(item.id)
                        }
)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${summary.sessionCount} session(s) · ${StudyActivityCalculator.formatDuration(summary.totalMinutes)} · Last studied ${item.lastStudiedIso}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

val STUDY_STATUS_OPTIONS = listOf(
    "not_started" to "Not Started",
    "in_progress" to "In Progress",
    "mastered" to "Mastered"
)

@Composable
fun StudyStatusBadge(status: String) {
    val (label, color) = when (status) {
        "mastered" -> "Mastered" to ZenOlive
        "in_progress" -> "In Progress" to ZenTerracotta
        else -> "Not Started" to ZenGold
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = androidx.compose.foundation.BorderStroke(1.dp, ZenBorder)
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}
