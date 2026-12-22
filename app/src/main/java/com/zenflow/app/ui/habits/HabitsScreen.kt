package com.zenflow.app.ui.habits

import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.FilterChip
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.ui.theme.ActivityHeatmapGrid
import com.zenflow.app.ui.theme.ZenBackground
import com.zenflow.app.ui.theme.ZenCard
import com.zenflow.app.ui.theme.ZenDeleteButton
import com.zenflow.app.ui.theme.ZenForest
import com.zenflow.app.ui.theme.ZenGold
import com.zenflow.app.ui.theme.ZenProgressRing
import com.zenflow.app.ui.theme.ZenRose
import com.zenflow.app.ui.theme.ZenSage
import com.zenflow.app.ui.theme.ZenSurfaceVariant
import com.zenflow.app.ui.theme.ZenTerracotta
import com.zenflow.app.ui.theme.ZenTextMuted
import com.zenflow.app.ui.theme.parseHexColor

private val HABIT_EMOJIS = listOf("🌿", "💧", "🏃", "📚", "🧘", "😴", "🥗", "✍️", "🎯", "☀️")
private val HABIT_COLORS = listOf("#7CA378", "#C0785C", "#D4A843", "#1B4D42", "#C47070", "#7C9EB2")

@Composable
fun HabitsScreen(viewModel: HabitsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showForm by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf(HABIT_EMOJIS.first()) }
    var selectedColor by remember { mutableStateOf(HABIT_COLORS.first()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun resetForm() {
        editingId = null
        name = ""
        selectedIcon = HABIT_EMOJIS.first()
        selectedColor = HABIT_COLORS.first()
        errorMsg = null
        showForm = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-tabs: Today | Weekly | Overall
        TabRow(
            selectedTabIndex = state.selectedTab.ordinal,
            containerColor = ZenBackground,
            contentColor = ZenForest
        ) {
            HabitsSubTab.entries.forEach { tab ->
                Tab(
                    selected = state.selectedTab == tab,
                    onClick = { viewModel.selectTab(tab) },
                    text = {
                        Text(
                            tab.label,
                            fontWeight = if (state.selectedTab == tab) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                )
            }
        }

        // Slower, calm crossfade between Today / Weekly / Overall
        Crossfade(
            targetState = state.selectedTab,
            animationSpec = tween(durationMillis = 500),
            label = "habits_subtab_transition"
        ) { tab ->
            when (tab) {
                HabitsSubTab.TODAY -> TodayHabitsTab(
                    state = state,
                    showForm = showForm,
                    editingId = editingId,
                    name = name,
                    selectedIcon = selectedIcon,
                    selectedColor = selectedColor,
                    errorMsg = errorMsg,
                    onToggleForm = { if (showForm) resetForm() else showForm = true },
                    onNameChange = {
                        if (it.length <= 60) name = it
                        errorMsg = null
                    },
                    onIconSelect = { selectedIcon = it },
                    onColorSelect = { selectedColor = it },
                    onSave = {
                        if (name.trim().isEmpty()) {
                            errorMsg = "Please enter a habit name."
                        } else {
                            viewModel.saveHabit(editingId, name, selectedIcon, selectedColor)
                            resetForm()
                        }
                    },
                    onCancel = { resetForm() },
                    onEdit = { item ->
                        editingId = item.entity.id
                        name = item.entity.name
                        selectedIcon = item.entity.icon
                        selectedColor = item.entity.colorHex
                        showForm = true
                    },
                    onDelete = { id ->
                        if (editingId == id) resetForm()
                        viewModel.deleteHabit(id)
                    },
                    onToggle = { id, date -> viewModel.toggleHabit(id, date) }
                )

                HabitsSubTab.WEEKLY -> WeeklyHabitsTab(
                    state = state,
                    onToggle = { id, date -> viewModel.toggleHabit(id, date) }
                )

                HabitsSubTab.OVERALL -> OverallHabitsTab(state = state)
            }
        }
    }
}

@Composable
private fun TodayHabitsTab(
    state: HabitsUiState,
    showForm: Boolean,
    editingId: String?,
    name: String,
    selectedIcon: String,
    selectedColor: String,
    errorMsg: String?,
    onToggleForm: () -> Unit,
    onNameChange: (String) -> Unit,
    onIconSelect: (String) -> Unit,
    onColorSelect: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onEdit: (HabitItemUi) -> Unit,
    onDelete: (String) -> Unit,
    onToggle: (String, String) -> Unit
) {
    var remainingOnly by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(showForm, editingId) {
        if (showForm) listState.scrollToItem(1)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZenProgressRing(percent = state.completionPct, color = ZenForest, size = 66.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(state.displayDate, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${state.completedTodayCount} of ${state.totalCount} habits completed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZenTextMuted
                        )
                    }
                    Button(
                        onClick = onToggleForm,
                        colors = ButtonDefaults.buttonColors(containerColor = ZenForest)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (showForm) "Close" else "Add")
                    }
                }
            }
        }

        item {
            AnimatedVisibility(
                visible = showForm,
                enter = fadeIn(tween(420)) + expandVertically(tween(420)),
                exit = fadeOut(tween(350)) + shrinkVertically(tween(350))
            ) {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (editingId != null) "Edit Habit" else "Create a Habit",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = onNameChange,
                        label = { Text("Habit name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorMsg != null) {
                        Text(errorMsg, color = ZenRose, style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Icon", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HABIT_EMOJIS.forEach { emoji ->
                            val selected = emoji == selectedIcon
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) ZenForest.copy(alpha = 0.16f) else ZenSurfaceVariant)
                                    .clickable { onIconSelect(emoji) }
                            ) {
                                Text(emoji, fontSize = 20.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Color", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HABIT_COLORS.forEach { hex ->
                            val selected = hex == selectedColor
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(hex))
                                    .border(
                                        width = if (selected) 3.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { onColorSelect(hex) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onSave,
                            colors = ButtonDefaults.buttonColors(containerColor = ZenForest)
                        ) {
                            Text(if (editingId != null) "Save Changes" else "Create Habit")
                        }
                        OutlinedButton(onClick = onCancel) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        if (state.habits.isEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No habits yet. Tap + Add to start building calm daily consistency.",
                        color = ZenTextMuted
                    )
                }
            }
        } else {
            item {
                FilterChip(
                    selected = remainingOnly,
                    onClick = { remainingOnly = !remainingOnly },
                    label = { Text("Still to do · ${state.totalCount - state.completedTodayCount}") }
                )
            }
            val visible = state.habits.filter { !remainingOnly || !it.completedToday }
            if (visible.isEmpty()) {
                item { Text("All done for today. Tap the filter to see every habit.", color = ZenTextMuted) }
            }
            items(visible, key = { it.entity.id }) { item ->
                val accent = parseHexColor(item.entity.colorHex)
                ZenCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = item.completedToday, role = Role.Checkbox) {
                            onToggle(item.entity.id, state.todayIso)
                        }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (item.completedToday) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (item.completedToday) accent else ZenTextMuted
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(item.entity.icon, fontSize = 22.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.entity.name,
                                style = MaterialTheme.typography.titleMedium,
                                textDecoration = if (item.completedToday) TextDecoration.LineThrough else TextDecoration.None
                            )
                            val days = item.currentStreak
                            Text(when (days) {
                                0 -> "Start a streak today"
                                1 -> "1 day streak"
                                else -> "$days day streak"
                            }, style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(onClick = { onEdit(item) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit habit")
                        }
                        ZenDeleteButton(
    contentDescription = "Delete habit",
    onConfirm = { onDelete(item.entity.id) }
)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun WeeklyHabitsTab(
    state: HabitsUiState,
    onToggle: (String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Weekly Rhythm", style = MaterialTheme.typography.titleLarge)
                        Text("Tap any day to toggle completion", style = MaterialTheme.typography.labelMedium)
                    }
                    ZenProgressRing(percent = state.weeklyOverallPct, color = ZenSage, size = 56.dp)
                }
            }
        }

        if (state.habits.isEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Add habits in the Today tab to track your weekly rhythm.", color = ZenTextMuted)
                }
            }
        } else {
            items(state.habits, key = { it.entity.id }) { item ->
                val accent = parseHexColor(item.entity.colorHex)
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${item.entity.icon} ${item.entity.name}", style = MaterialTheme.typography.titleMedium)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                "${item.weeklyPct}%",
                                color = accent,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        item.last7DaysCompleted.forEach { (dateIso, done) ->
                            val isToday = dateIso == state.todayIso
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggle(item.entity.id, dateIso) }
                                    .padding(4.dp)
                            ) {
                                Text(
                                    DateUtils.weekdayInitial(dateIso),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isToday) ZenForest else ZenTextMuted
                                )
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (done) accent else ZenSurfaceVariant)
                                        .border(
                                            width = if (isToday && !done) 1.5.dp else 0.dp,
                                            color = if (isToday && !done) ZenForest else Color.Transparent,
                                            shape = CircleShape
                                        )
                                ) {
                                    if (done) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun OverallHabitsTab(state: HabitsUiState) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ZenCard(modifier = Modifier.weight(1f)) {
                    Text("Best Streak", style = MaterialTheme.typography.labelMedium)
                    Text("${state.bestAllTimeStreak} days", style = MaterialTheme.typography.titleLarge, color = ZenTerracotta)
                }
                ZenCard(modifier = Modifier.weight(1f)) {
                    Text("Total Check-ins", style = MaterialTheme.typography.labelMedium)
                    Text("${state.totalAllTimeCompletions}", style = MaterialTheme.typography.titleLarge, color = ZenForest)
                }
            }
        }

        // Activity Map (12 weeks / 84 days)
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Text("Activity Map (Last 12 Weeks)", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Daily habit completion intensity across all active habits",
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(14.dp))
                ActivityHeatmapGrid(
                    daysWithIntensity = state.activityMapDays,
                    accentColor = ZenForest
                )
            }
        }

        item {
            Text("All-Time Habit Breakdown", style = MaterialTheme.typography.titleMedium)
        }

        if (state.habits.isEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No habits tracked yet.", color = ZenTextMuted)
                }
            }
        } else {
            items(state.habits, key = { it.entity.id }) { item ->
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.entity.icon, fontSize = 22.sp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(item.entity.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${item.totalCompletions} total check-ins",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Best: ${item.longestStreak}d", style = MaterialTheme.typography.titleMedium, color = ZenGold)
                            Text("Current: ${item.currentStreak}d", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
