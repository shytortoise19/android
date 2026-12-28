package com.zenflow.app.ui.routines

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.RoutineEntity
import com.zenflow.app.ui.habits.HABIT_STICKERS
import com.zenflow.app.ui.habits.HabitStickerBadge
import com.zenflow.app.ui.habits.habitStickerFor
import com.zenflow.app.ui.theme.*

val ROUTINE_ICONS = listOf("☀️", "🌙", "🌿", "💧", "🧘", "🏃", "📚", "🍵", "📵", "✨")

/**
 * Clean overflow menu replacing stark side-by-side edit/delete icons on cards.
 */
@Composable
fun CardOverflowMenu(
    itemLabel: String,
    deleteTitle: String = "Delete $itemLabel?",
    deleteMessage: String = "This can't be undone.",
    extraActionLabel: String? = null,
    onExtraAction: (() -> Unit)? = null,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Box {
        IconButton(
            onClick = { menuOpen = true },
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                Icons.Default.MoreVert,
                contentDescription = "Options for $itemLabel",
                tint = ZenTextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            containerColor = ZenSurface
        ) {
            if (extraActionLabel != null && onExtraAction != null) {
                DropdownMenuItem(
                    text = { Text(extraActionLabel) },
                    leadingIcon = { Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp), tint = ZenForest) },
                    onClick = {
                        menuOpen = false
                        onExtraAction()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("Edit") },
                leadingIcon = { Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp), tint = ZenTextPrimary) },
                onClick = {
                    menuOpen = false
                    onEdit()
                }
            )
            DropdownMenuItem(
                text = { Text("Delete", color = ZenRose) },
                leadingIcon = { Icon(Icons.Default.Delete, null, modifier = Modifier.size(18.dp), tint = ZenRose) },
                onClick = {
                    menuOpen = false
                    confirmDelete = true
                }
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(deleteTitle) },
            text = { Text(deleteMessage) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("Delete", color = ZenRose) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun RoutineCard(
    routine: RoutineUi,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleStep: (String) -> Unit,
    onAddStep: () -> Unit,
    onEditStep: (HabitEntity) -> Unit,
    onDeleteStep: (String) -> Unit,
    onLoadStarter: () -> Unit,
    onEditRoutine: () -> Unit,
    onDeleteRoutine: () -> Unit
) {
    val entity = routine.entity
    NotebookCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleExpand),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (routine.isComplete) PastelMint else PastelHoney)
            ) {
                Text(entity.icon, fontSize = 20.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entity.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val countLabel = when {
                        routine.steps.isEmpty() -> "No habits yet"
                        routine.isComplete -> "${routine.completedCount}/${routine.steps.size} done"
                        else -> "${routine.completedCount}/${routine.steps.size} habits"
                    }
                    Text(
                        countLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (routine.isComplete) ZenForest else ZenTextMuted
                    )
                    entity.showAtTime?.let { time ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ZenSurfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(11.dp),
                                    tint = ZenForest
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    time,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        color = ZenForest
                                    )
                                )
                            }
                        }
                    }
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse steps" else "Show steps",
                tint = ZenTextMuted,
                modifier = Modifier.size(22.dp)
            )
            CardOverflowMenu(
                itemLabel = entity.name,
                deleteTitle = "Delete ${entity.name} routine?",
                deleteMessage = "Its habits will be kept and ungrouped from this routine.",
                extraActionLabel = "Add habit",
                onExtraAction = onAddStep,
                onEdit = onEditRoutine,
                onDelete = onDeleteRoutine
            )
        }

        if (routine.steps.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { routine.completedCount.toFloat() / routine.steps.size },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = ZenForest,
                trackColor = ZenSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                HorizontalDivider(color = ZenSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                if (routine.steps.isEmpty()) {
                    Text(
                        "Add habits to this routine or assign existing ones from their editor.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZenTextMuted,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    routine.steps.forEach { stepUi ->
                        val habit = stepUi.habit
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .toggleable(stepUi.completedToday, role = Role.Checkbox) {
                                    onToggleStep(habit.id)
                                }
                                .padding(start = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = stepUi.completedToday,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = ZenForest)
                            )
                            Spacer(Modifier.width(4.dp))
                            HabitStickerBadge(habit.icon, size = 26.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = stepUi.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (stepUi.completedToday) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (stepUi.completedToday) ZenTextMuted else ZenTextPrimary
                                )
                                if (stepUi.currentStreak > 0) {
                                    Text(
                                        "${stepUi.currentStreak}d streak",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ZenForest
                                    )
                                }
                            }
                            CardOverflowMenu(
                                itemLabel = habit.name,
                                onEdit = { onEditStep(habit) },
                                onDelete = { onDeleteStep(habit.id) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = onAddStep,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ZenSurfaceVariant,
                            contentColor = ZenForest
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add habit")
                    }
                    if (routine.steps.isEmpty() && (entity.id == "morning" || entity.id == "night")) {
                        TextButton(onClick = onLoadStarter) {
                            Text("Starter habits")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineEditorSheet(
    original: RoutineEntity?,
    onCancel: () -> Unit,
    onSave: (name: String, icon: String, showAtTime: String?) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(original?.name.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(original?.icon ?: ROUTINE_ICONS.first()) }
    var showOnHome by rememberSaveable { mutableStateOf(original?.showAtTime != null) }
    var time by rememberSaveable { mutableStateOf(original?.showAtTime ?: "07:00") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            if (original == null) "New routine" else "Edit routine",
            style = MaterialTheme.typography.headlineMedium
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(50) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Routine name") },
            placeholder = { Text("Morning, Evening, Workout…") },
            singleLine = true
        )
        Text("Icon", style = MaterialTheme.typography.titleMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ROUTINE_ICONS.forEach { symbol ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (icon == symbol) ZenTerracotta.copy(alpha = 0.22f) else ZenSurfaceVariant)
                        .clickable { icon = symbol }
                ) {
                    Text(symbol, fontSize = 20.sp)
                }
            }
        }
        HorizontalDivider(color = ZenSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Show on Home at time", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Appears on Home today once this time is reached.",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZenTextMuted
                )
            }
            Switch(checked = showOnHome, onCheckedChange = { showOnHome = it })
        }
        if (showOnHome) {
            TimeButton("Show at", time, Modifier.fillMaxWidth()) { time = it }
        }
        Button(
            onClick = { onSave(name.trim(), icon, if (showOnHome) time else null) },
            enabled = name.isNotBlank(),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text(if (original == null) "Create routine" else "Save changes")
        }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("Cancel")
        }
        Spacer(Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineStepEditorSheet(
    routineName: String,
    original: HabitEntity?,
    onCancel: () -> Unit,
    onSave: (title: String, icon: String, tracking: com.zenflow.app.ui.habits.Tracking) -> Unit
) {
    val tracking = com.zenflow.app.ui.habits.rememberTracking(original)
    var title by rememberSaveable { mutableStateOf(original?.name.orEmpty()) }
    var icon by rememberSaveable {
        mutableStateOf(habitStickerFor(original?.icon ?: HABIT_STICKERS.first().key).key)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            if (original == null) "Add habit · $routineName" else "Edit habit",
            style = MaterialTheme.typography.headlineMedium
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(60) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Habit name") },
            placeholder = { Text("Drink a glass of water") },
            singleLine = true
        )
        com.zenflow.app.ui.habits.TrackingFields(tracking)
        Text("Sticker", style = MaterialTheme.typography.titleMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HABIT_STICKERS.forEach { sticker ->
                HabitStickerBadge(
                    iconValue = sticker.key,
                    size = 42.dp,
                    selected = icon == sticker.key,
                    onClick = { icon = sticker.key }
                )
            }
        }
        Button(
            onClick = { onSave(title.trim(), icon, tracking.snapshot()) },
            enabled = tracking.valid && title.isNotBlank(),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text(if (original == null) "Add to $routineName" else "Save changes")
        }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("Cancel")
        }
        Spacer(Modifier.height(8.dp))
    }
}
