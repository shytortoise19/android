package com.zenflow.app.ui.study

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.domain.study.StudyActivityCalculator
import com.zenflow.app.ui.theme.ZenBackground
import com.zenflow.app.ui.theme.ZenCard
import com.zenflow.app.ui.theme.ZenForest
import com.zenflow.app.ui.theme.ZenRose
import com.zenflow.app.ui.theme.ZenSurfaceVariant
import com.zenflow.app.ui.theme.ZenTerracotta
import com.zenflow.app.ui.theme.ZenTextMuted
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RESOURCE_TYPES = listOf("Documentation", "Article", "Video", "PDF", "Book", "Other")
private val DETAIL_TABS = listOf("Overview", "Notes", "Sources", "History")

@Composable
fun TopicDetailScreen(
    onBack: () -> Unit,
    viewModel: TopicDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val topic = state.topic
    var selectedTab by remember { mutableIntStateOf(0) }

    if (topic == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Topic not found.", color = ZenTextMuted)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(50)) {
                Text("Go Back")
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(topic.topic, style = MaterialTheme.typography.titleLarge)
                if (topic.subject.isNotBlank()) {
                    Text(topic.subject, style = MaterialTheme.typography.labelMedium, color = ZenTerracotta)
                }
            }
            StudyStatusBadge(topic.status)
            Spacer(Modifier.width(8.dp))
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ZenBackground,
            contentColor = ZenForest
        ) {
            DETAIL_TABS.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) }
                )
            }
        }

        Crossfade(
            targetState = selectedTab,
            animationSpec = tween(durationMillis = 450),
            label = "topic_detail_tabs"
        ) { tab ->
            when (tab) {
                0 -> TopicOverviewTab(
                    state = state,
                    onStatusChange = viewModel::updateStatus,
                    onUpdateTopic = viewModel::updateTopicInfo,
                    onDeleteTopic = { viewModel.deleteTopic(onBack) },
                    onJumpToLogSession = { selectedTab = 3 }
                )
                1 -> TopicNotesTab(
                    state = state,
                    onSaveNote = viewModel::saveNote,
                    onDeleteNote = viewModel::deleteNote
                )
                2 -> TopicSourcesTab(
                    state = state,
                    onSaveResource = viewModel::saveResource,
                    onDeleteResource = viewModel::deleteResource
                )
                3 -> TopicHistoryTab(
                    state = state,
                    onSaveSession = viewModel::saveSession,
                    onDeleteSession = viewModel::deleteSession
                )
            }
        }
    }
}

@Composable
private fun TopicOverviewTab(
    state: TopicDetailUiState,
    onStatusChange: (String) -> Unit,
    onUpdateTopic: (String, String, String) -> Unit,
    onDeleteTopic: () -> Unit,
    onJumpToLogSession: () -> Unit
) {
    val topic = state.topic ?: return
    var isEditing by remember { mutableStateOf(false) }
    var editName by remember(topic.topic) { mutableStateOf(topic.topic) }
    var editSubject by remember(topic.subject) { mutableStateOf(topic.subject) }
    var editStatus by remember(topic.status) { mutableStateOf(topic.status) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Topic Information", style = MaterialTheme.typography.titleMedium)
                    Row {
                        IconButton(onClick = { isEditing = !isEditing }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit topic")
                        }
                        IconButton(onClick = onDeleteTopic) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete topic", tint = ZenRose)
                        }
                    }
                }
                Text("Created: ${topic.createdAtIso}", style = MaterialTheme.typography.labelMedium)
                Text("Last studied: ${topic.lastStudiedIso}", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(10.dp))
                Text("Status", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    STUDY_STATUS_OPTIONS.forEach { (key, label) ->
                        FilterChip(
                            selected = topic.status == key,
                            onClick = { onStatusChange(key) },
                            label = { Text(label) }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isEditing,
                    enter = fadeIn(tween(380)) + expandVertically(tween(380)),
                    exit = fadeOut(tween(300)) + shrinkVertically(tween(300))
                ) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("Topic name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = editSubject,
                            onValueChange = { editSubject = it },
                            label = { Text("Subject / category") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onUpdateTopic(editName, editSubject, editStatus)
                                    isEditing = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ZenTerracotta),
                                shape = RoundedCornerShape(50)
                            ) { Text("Save") }
                            OutlinedButton(onClick = { isEditing = false }, shape = RoundedCornerShape(50)) {
                                Text("Cancel")
                            }
                        }
                    }
                }
            }
        }

        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Text("Study Statistics", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("${state.totalSessions}", style = MaterialTheme.typography.titleLarge, color = ZenTerracotta)
                        Text("Total Sessions", style = MaterialTheme.typography.labelMedium)
                    }
                    Column {
                        Text(
                            StudyActivityCalculator.formatDuration(state.totalMinutes),
                            style = MaterialTheme.typography.titleLarge,
                            color = ZenForest
                        )
                        Text("Time Spent", style = MaterialTheme.typography.labelMedium)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(state.lastSessionDate ?: "—", style = MaterialTheme.typography.titleMedium)
                        Text("Last Session", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onJumpToLogSession,
                    colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Log Study Session")
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun TopicNotesTab(
    state: TopicDetailUiState,
    onSaveNote: (String?, String, String) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    var showForm by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    fun reset() {
        editingId = null
        title = ""
        content = ""
        showForm = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { showForm = !showForm },
                colors = ButtonDefaults.buttonColors(containerColor = ZenTerracotta),
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(if (showForm) "Close" else "Add Note")
            }
        }

        item {
            AnimatedVisibility(visible = showForm) {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Note title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("What did you learn or want to revisit?") },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (content.trim().isNotEmpty()) {
                                    onSaveNote(editingId, title, content)
                                    reset()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                            shape = RoundedCornerShape(50)
                        ) { Text(if (editingId != null) "Update Note" else "Save Note") }
                        OutlinedButton(onClick = { reset() }, shape = RoundedCornerShape(50)) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        if (state.notes.isEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No notes for this topic yet.", color = ZenTextMuted)
                }
            }
        } else {
            items(state.notes, key = { it.id }) { note ->
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(note.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Updated ${formatTimestamp(note.updatedAtMillis)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        IconButton(onClick = {
                            editingId = note.id
                            title = note.title
                            content = note.content
                            showForm = true
                        }) { Icon(Icons.Default.Edit, contentDescription = "Edit note") }
                        IconButton(onClick = { onDeleteNote(note.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = ZenRose)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(note.content, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun TopicSourcesTab(
    state: TopicDetailUiState,
    onSaveResource: (String?, String, String, String, String) -> Unit,
    onDeleteResource: (String) -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var showForm by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var resourceType by remember { mutableStateOf(RESOURCE_TYPES.first()) }
    var description by remember { mutableStateOf("") }

    fun reset() {
        editingId = null
        title = ""
        url = ""
        resourceType = RESOURCE_TYPES.first()
        description = ""
        showForm = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { showForm = !showForm },
                colors = ButtonDefaults.buttonColors(containerColor = ZenTerracotta),
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(if (showForm) "Close" else "Add Resource")
            }
        }

        item {
            AnimatedVisibility(visible = showForm) {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Resource title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("URL (e.g. https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RESOURCE_TYPES.forEach { type ->
                            FilterChip(
                                selected = resourceType == type,
                                onClick = { resourceType = type },
                                label = { Text(type) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (title.trim().isNotEmpty() && url.trim().isNotEmpty()) {
                                    onSaveResource(editingId, title, url, resourceType, description)
                                    reset()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                            shape = RoundedCornerShape(50)
                        ) { Text(if (editingId != null) "Update" else "Save Resource") }
                        OutlinedButton(onClick = { reset() }, shape = RoundedCornerShape(50)) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        if (state.resources.isEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No saved resources yet.", color = ZenTextMuted)
                }
            }
        } else {
            items(state.resources, key = { it.id }) { res ->
                ZenCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { runCatching { uriHandler.openUri(res.url) } }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(res.title, style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = RoundedCornerShape(50), color = ZenSurfaceVariant) {
                                    Text(
                                        res.resourceType,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(res.createdAtIso, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        IconButton(onClick = { runCatching { uriHandler.openUri(res.url) } }) {
                            Icon(Icons.Default.OpenInNew, contentDescription = "Open resource", tint = ZenForest)
                        }
                        IconButton(onClick = {
                            editingId = res.id
                            title = res.title
                            url = res.url
                            resourceType = res.resourceType
                            description = res.description
                            showForm = true
                        }) { Icon(Icons.Default.Edit, contentDescription = "Edit resource") }
                        IconButton(onClick = { onDeleteResource(res.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete resource", tint = ZenRose)
                        }
                    }
                    if (res.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(res.description, style = MaterialTheme.typography.bodyMedium, color = ZenTextMuted)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun TopicHistoryTab(
    state: TopicDetailUiState,
    onSaveSession: (String?, String, String, Int, String, String) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    var showForm by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var dateIso by remember { mutableStateOf(DateUtils.todayIso()) }
    var startTime by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("30") }
    var summary by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    fun reset() {
        editingId = null
        dateIso = DateUtils.todayIso()
        startTime = ""
        duration = "30"
        summary = ""
        notes = ""
        showForm = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { showForm = !showForm },
                colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(if (showForm) "Close" else "Log Study Session")
            }
        }

        item {
            AnimatedVisibility(visible = showForm) {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dateIso,
                            onValueChange = { dateIso = it },
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = startTime,
                            onValueChange = { startTime = it },
                            label = { Text("Time (optional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { duration = it.filter(Char::isDigit) },
                        label = { Text("Duration (minutes)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = summary,
                        onValueChange = { summary = it },
                        label = { Text("What was studied") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Session notes") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val mins = duration.toIntOrNull() ?: 0
                                if (mins > 0) {
                                    onSaveSession(editingId, dateIso, startTime, mins, summary, notes)
                                    reset()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                            shape = RoundedCornerShape(50)
                        ) { Text(if (editingId != null) "Update Session" else "Save Session") }
                        OutlinedButton(onClick = { reset() }, shape = RoundedCornerShape(50)) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        if (state.sessions.isEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No study sessions logged for this topic yet.", color = ZenTextMuted)
                }
            }
        } else {
            items(state.sessions, key = { it.id }) { session ->
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                buildString {
                                    append(DateUtils.formatDisplayDate(session.dateIso))
                                    if (session.startTime.isNotBlank()) append(" · ${session.startTime}")
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                StudyActivityCalculator.formatDuration(session.durationMinutes),
                                style = MaterialTheme.typography.labelMedium,
                                color = ZenForest
                            )
                        }
                        IconButton(onClick = {
                            editingId = session.id
                            dateIso = session.dateIso
                            startTime = session.startTime
                            duration = session.durationMinutes.toString()
                            summary = session.summary
                            notes = session.notes
                            showForm = true
                        }) { Icon(Icons.Default.Edit, contentDescription = "Edit session") }
                        IconButton(onClick = { onDeleteSession(session.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete session", tint = ZenRose)
                        }
                    }
                    if (session.summary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(session.summary, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (session.notes.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(session.notes, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

private fun formatTimestamp(millis: Long): String {
    val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a", Locale.US)
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formatter)
}
