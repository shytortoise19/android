package com.zenflow.app.ui.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.ui.theme.ZenCard
import com.zenflow.app.ui.theme.ZenOlive
import com.zenflow.app.ui.theme.ZenRose
import com.zenflow.app.ui.theme.ZenSurfaceVariant
import com.zenflow.app.ui.theme.ZenTerracotta
import com.zenflow.app.ui.theme.ZenTextMuted

private val MORNING_ICONS = listOf("☀️", "💧", "🧘", "🏃", "☕", "📔")
private val NIGHT_ICONS = listOf("🌙", "📵", "📖", "🍵", "😴", "✨")

@Composable
fun RoutinesScreen(viewModel: RoutinesViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val isMorning = state.activePeriod == "morning"
    val icons = if (isMorning) MORNING_ICONS else NIGHT_ICONS
    val steps = if (isMorning) state.morningSteps else state.nightSteps

    var editingId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var selectedIcon by remember(state.activePeriod) {
        mutableStateOf(if (isMorning) "☀️" else "🌙")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            TabRow(selectedTabIndex = if (isMorning) 0 else 1) {
                Tab(
                    selected = isMorning,
                    onClick = {
                        editingId = null
                        title = ""
                        viewModel.selectPeriod("morning")
                    },
                    text = { Text("☀️ Morning (${state.morningPct}%)") }
                )
                Tab(
                    selected = !isMorning,
                    onClick = {
                        editingId = null
                        title = ""
                        viewModel.selectPeriod("night")
                    },
                    text = { Text("🌙 Night (${state.nightPct}%)") }
                )
            }
        }

        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (editingId != null) "Edit Routine Step" else "Add Routine Step",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("Step title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    icons.forEach { icon ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (selectedIcon == icon) ZenTerracotta.copy(alpha = 0.2f) else ZenSurfaceVariant)
                                .clickable { selectedIcon = icon }
                        ) {
                            Text(icon, fontSize = 18.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (title.trim().isNotEmpty()) {
                                viewModel.saveStep(editingId, title, selectedIcon)
                                editingId = null
                                title = ""
                                selectedIcon = icons.first()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ZenTerracotta),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(if (editingId != null) "Update" else "Add Step")
                    }
                    if (editingId != null) {
                        OutlinedButton(
                            onClick = {
                                editingId = null
                                title = ""
                                selectedIcon = icons.first()
                            },
                            shape = RoundedCornerShape(50)
                        ) { Text("Cancel") }
                    }
                }
            }
        }

        if (steps.isEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No steps in your ${state.activePeriod} routine yet.", color = ZenTextMuted)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { viewModel.loadStarterRoutine(state.activePeriod) }) {
                        Text("+ Load Starter Routine")
                    }
                }
            }
        } else {
            items(steps, key = { it.step.id }) { item ->
                ZenCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.toggleStep(item.step.id) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (item.completedToday) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (item.completedToday) ZenOlive else ZenTextMuted
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(item.step.icon, fontSize = 20.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.step.title,
                            modifier = Modifier.weight(1f),
                            textDecoration = if (item.completedToday) TextDecoration.LineThrough else TextDecoration.None
                        )
                        IconButton(onClick = {
                            editingId = item.step.id
                            title = item.step.title
                            selectedIcon = item.step.icon
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit step")
                        }
                        IconButton(onClick = {
                            if (editingId == item.step.id) {
                                editingId = null
                                title = ""
                            }
                            viewModel.deleteStep(item.step.id)
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete step", tint = ZenRose)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
