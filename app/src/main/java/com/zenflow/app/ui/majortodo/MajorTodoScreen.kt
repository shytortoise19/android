package com.zenflow.app.ui.majortodo

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.*
import com.zenflow.app.ui.theme.*
import java.time.LocalDate

@Composable
fun MajorTodoScreen(vm: MajorTodoViewModel = hiltViewModel()) {
    val groups by vm.groups.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<PlannerTask?>(null) }
    var show by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Button(onClick = { editing = null; show = true }) { Text("Add task") }
        }
        if (groups.isEmpty()) item { Text("No upcoming tasks. Leave the date blank to keep a task for later.") }
        groups.forEach { (label, rows) ->
            if (label != "Completed" || completed) {
                item { Text(if (validDeadline(label)) DateUtils.formatDisplayDate(label) else label,
                    style = MaterialTheme.typography.titleLarge) }
                items(rows, key = { it.id }) { task ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(task.done, {
                            vm.save(task, task.title, task.date, task.priority, it, task.block?.startTime, task.block?.endTime)
                        })
                        Column(Modifier.weight(1f).clickable { editing = task; show = true }.padding(vertical = 10.dp)) {
                            Text(task.title)
                            Text(task.block?.let { "${it.startTime} – ${it.endTime}" } ?: task.priority, color = ZenTextMuted)
                        }
                        ZenDeleteButton("Delete ${task.title}", { vm.remove(task) })
                    }
                    HorizontalDivider(color = ZenBorder)
                }
            }
        }
        if ("Completed" in groups) item {
            TextButton(onClick = { completed = !completed }) { Text(if (completed) "Hide completed" else "Show completed") }
        }
    }
    if (!show) return
    val context = LocalContext.current
    var title by remember { mutableStateOf(editing?.title.orEmpty()) }
    var date by remember { mutableStateOf(editing?.date.orEmpty()) }
    var timed by remember { mutableStateOf(editing?.block != null) }
    var start by remember { mutableStateOf(editing?.block?.startTime ?: "09:00") }
    var end by remember { mutableStateOf(editing?.block?.endTime ?: "10:00") }
    var priority by remember { mutableStateOf(editing?.priority ?: "medium") }
    AlertDialog(onDismissRequest = { show = false }, title = { Text("Task") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            OutlinedTextField(title, { title = it.take(120) }, label = { Text("What needs doing?") })
            TextButton(onClick = {
                val d = if (date.isBlank()) LocalDate.now() else DateUtils.parseIso(date)
                DatePickerDialog(context, { _, y, m, day -> date = LocalDate.of(y, m + 1, day).toString() },
                    d.year, d.monthValue - 1, d.dayOfMonth).show()
            }) { Text(date.ifBlank { "Choose date" }) }
            if (date.isNotEmpty()) {
                TextButton(onClick = { date = ""; timed = false }) { Text("Remove date") }
                FilterChip(timed, { timed = !timed }, { Text("Schedule as a time block") })
            }
            if (timed) {
                TimeButton("Start", start) { start = it }
                TimeButton("End", end) { end = it }
                if (!validTimeBlock(start, end)) Text("End must be after start.")
            } else {
                Text("Priority")
                listOf("high","medium","low").forEach { option ->
                    FilterChip(priority == option, { priority = option }, { Text(option) })
                }
            }
        }
    }, confirmButton = {
        Button(enabled = title.isNotBlank() && (!timed || validTimeBlock(start, end)), onClick = {
            vm.save(editing, title.trim(), date, priority, editing?.done ?: false,
                start.takeIf { timed }, end.takeIf { timed })
            show = false
        }) { Text("Save") }
    }, dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel") } })
}
