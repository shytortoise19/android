package com.zenflow.app.ui.majortodo

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.core.util.formatTaskSchedule
import com.zenflow.app.core.util.validTimeBlock
import com.zenflow.app.ui.routines.CardOverflowMenu
import com.zenflow.app.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class TaskDraft(
    val title: String,
    val mode: String, // "today" | "date" | "undated" | "daily" | "weekly" | "monthly"
    val dateIso: String,
    val schedule: String, // "once" | "daily" | "weekly:..." | "monthly:..."
    val priority: String,
    val deadlineIso: String?,
    val note: String,
    val startTime: String?,
    val endTime: String?
)

@Composable
fun PlannerTaskCard(
    task: PlannerTask,
    todayIso: String,
    onToggleDone: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val pColor = priorityColor(task.priority)
    val isHigh = !task.done && task.priority.equals("high", ignoreCase = true)
    val isOverdue = !task.done && task.deadline != null && task.deadline < todayIso
    val scheduleLabel = formatTaskSchedule(task.schedule)
    val cardBg = if (isHigh) Color(0xFFFCEEEB) else ZenSurface

    NotebookCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = cardBg,
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (task.done) ZenSurfaceVariant else pColor)
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .toggleable(task.done, role = Role.Checkbox) { onToggleDone(!task.done) },
                contentAlignment = Alignment.Center
            ) {
                Checkbox(
                    checked = task.done,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(checkedColor = ZenForest)
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (isHigh) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (task.done) ZenTextMuted else ZenTextPrimary,
                    textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                task.todo?.let { todo ->
                    val details = listOf(todo.category, if (task.done) "" else todo.status)
                        .filter { it.isNotBlank() }.joinToString(" · ")
                    if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.labelMedium, color = ZenTextMuted)
                }
                if (task.note.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Outlined.Notes,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp).padding(top = 2.dp),
                            tint = ZenTextMuted
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = task.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = ZenTextMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.block != null) {
                        MetaPill(
                            text = "${task.block.startTime} – ${task.block.endTime}",
                            bg = ZenSurfaceVariant,
                            fg = ZenForest,
                            icon = Icons.Outlined.Schedule
                        )
                    } else {
                        PriorityBadge(task.priority)
                    }
                    if (scheduleLabel.isNotEmpty()) {
                        MetaPill(
                            text = scheduleLabel,
                            bg = PastelMint,
                            fg = ZenForest,
                            icon = Icons.Outlined.Repeat
                        )
                    }
                    task.deadline?.takeIf { it.isNotBlank() }?.let { dl ->
                        MetaPill(
                            text = (if (isOverdue) "Overdue · " else "Due ") + DateUtils.formatShortDate(dl),
                            bg = if (isOverdue) ZenRose.copy(alpha = 0.16f) else PastelHoney,
                            fg = if (isOverdue) ZenRose else ZenTerracotta,
                            icon = Icons.Outlined.CalendarToday
                        )
                    }
                }
            }
            CardOverflowMenu(
                itemLabel = task.title,
                onEdit = onEdit,
                onDelete = onDelete
            )
        }
    }
}

@Composable
private fun MetaPill(
    text: String,
    bg: Color,
    fg: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, Modifier.size(11.dp), tint = fg)
            Spacer(Modifier.width(3.dp))
            Text(
                text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, color = fg),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    original: PlannerTask?,
    defaultMode: String = "today",
    todayIso: String = DateUtils.todayIso(),
    onCancel: () -> Unit,
    onSave: (TaskDraft) -> Unit
) {
    val context = LocalContext.current
    val today = remember(todayIso) { DateUtils.parseIso(todayIso) }

    val initialMode = remember(original) {
        when {
            original == null -> defaultMode
            original.block != null -> if (original.date == todayIso) "today" else "date"
            original.schedule == "daily" -> "daily"
            original.schedule.startsWith("weekly:") -> "weekly"
            original.schedule.startsWith("monthly:") -> "monthly"
            original.goal != null -> if (original.date == todayIso) "today" else "date"
            else -> "undated"
        }
    }

    var title by rememberSaveable { mutableStateOf(original?.title.orEmpty()) }
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var pickedDate by rememberSaveable {
        mutableStateOf(
            original?.date?.takeIf { it.isNotBlank() } ?: today.plusDays(1).toString()
        )
    }
    var weekdays by rememberSaveable {
        mutableStateOf(
            original?.schedule?.takeIf { it.startsWith("weekly:") }?.substringAfter(':')
                ?: today.dayOfWeek.value.toString()
        )
    }
    var monthDay by rememberSaveable {
        mutableStateOf(
            original?.schedule?.takeIf { it.startsWith("monthly:") }?.substringAfter(':')
                ?: today.dayOfMonth.toString()
        )
    }
    var priority by rememberSaveable { mutableStateOf(original?.priority ?: "medium") }
    var deadline by rememberSaveable { mutableStateOf(original?.deadline.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(original?.note.orEmpty()) }
    var asTimeBlock by rememberSaveable { mutableStateOf(original?.block != null) }
    var start by rememberSaveable { mutableStateOf(original?.block?.startTime ?: "09:00") }
    var end by rememberSaveable { mutableStateOf(original?.block?.endTime ?: "10:00") }

    val canTimeBlock = mode == "today" || mode == "date"
    val validTime = !asTimeBlock || !canTimeBlock || validTimeBlock(start, end)
    val validSchedule = when (mode) {
        "weekly" -> weekdays.isNotBlank()
        "monthly" -> (monthDay.toIntOrNull() ?: 0) in 1..31
        else -> true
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
            if (original == null) "New task" else "Edit task",
            style = MaterialTheme.typography.headlineMedium
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(120) },
            label = { Text("What needs doing?") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("When / Repeat", style = MaterialTheme.typography.titleMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                "today" to "Today",
                "undated" to "Undated",
                "daily" to "Daily",
                "weekly" to "Weekly",
                "monthly" to "Monthly",
                "date" to "Pick date"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = mode == key,
                    onClick = {
                        mode = key
                        if (key != "today" && key != "date") asTimeBlock = false
                    },
                    label = { Text(label) },
                    shape = RoundedCornerShape(50)
                )
            }
        }

        if (mode == "date") {
            OutlinedButton(
                onClick = {
                    val d = DateUtils.parseIso(pickedDate)
                    DatePickerDialog(context, { _, y, m, day ->
                        pickedDate = LocalDate.of(y, m + 1, day).toString()
                    }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.CalendarToday, null, Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Date: ${DateUtils.formatDisplayDate(pickedDate)}")
            }
        }

        if (mode == "weekly") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.values().forEach { day ->
                    val key = day.value.toString()
                    val selectedDays = weekdays.split(',').filter { it.isNotEmpty() }
                    FilterChip(
                        selected = key in selectedDays,
                        onClick = {
                            weekdays = (if (key in selectedDays) selectedDays - key else selectedDays + key)
                                .sorted()
                                .joinToString(",")
                        },
                        label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }
        }

        if (mode == "monthly") {
            OutlinedTextField(
                value = monthDay,
                onValueChange = { monthDay = it.filter(Char::isDigit).take(2) },
                label = { Text("Day of month (1–31)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = (monthDay.toIntOrNull() ?: 0) !in 1..31,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (canTimeBlock) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Schedule as time block", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(checked = asTimeBlock, onCheckedChange = { asTimeBlock = it })
            }
            if (asTimeBlock) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeButton("Start", start, Modifier.weight(1f)) { start = it }
                    TimeButton("End", end, Modifier.weight(1f)) { end = it }
                }
                if (!validTime) {
                    Text("End time must be after start time.", color = ZenRose, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (!asTimeBlock || !canTimeBlock) {
            Text("Priority", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("high", "medium", "low").forEach { option ->
                    val active = priority == option
                    val tint = priorityColor(option)
                    FilterChip(
                        selected = active,
                        onClick = { priority = option },
                        label = {
                            Text(
                                option.replaceFirstChar { it.uppercase() },
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tint.copy(alpha = 0.22f),
                            selectedLabelColor = ZenTextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = active,
                            selectedBorderColor = tint,
                            borderColor = ZenBorder
                        )
                    )
                }
            }
        }

        // Optional Deadline
        Text("Deadline (optional)", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val d = if (deadline.isBlank()) today else DateUtils.parseIso(deadline)
                    DatePickerDialog(context, { _, y, m, day ->
                        deadline = LocalDate.of(y, m + 1, day).toString()
                    }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (deadline.isNotBlank()) ZenTerracotta else ZenBorder),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.CalendarToday, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (deadline.isBlank()) "Add deadline"
                    else DateUtils.formatDisplayDate(deadline)
                )
            }
            if (deadline.isNotBlank()) {
                IconButton(onClick = { deadline = "" }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear deadline", tint = ZenTextMuted)
                }
            }
        }

        // Optional Note
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(500) },
            label = { Text("Note (optional)") },
            placeholder = { Text("Add details, links, or context…") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val resolvedDate = when (mode) {
                    "today" -> todayIso
                    "date" -> pickedDate
                    else -> ""
                }
                val resolvedSchedule = when (mode) {
                    "daily" -> "daily"
                    "weekly" -> "weekly:$weekdays"
                    "monthly" -> "monthly:${monthDay.toInt()}"
                    else -> "once"
                }
                onSave(
                    TaskDraft(
                        title = title.trim(),
                        mode = mode,
                        dateIso = resolvedDate,
                        schedule = resolvedSchedule,
                        priority = priority,
                        deadlineIso = deadline.takeIf { it.isNotBlank() },
                        note = note.trim(),
                        startTime = start.takeIf { asTimeBlock && canTimeBlock },
                        endTime = end.takeIf { asTimeBlock && canTimeBlock }
                    )
                )
            },
            enabled = title.isNotBlank() && validTime && validSchedule,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text(if (original == null) "Add task" else "Save changes")
        }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("Cancel")
        }
        Spacer(Modifier.height(8.dp))
    }
}
