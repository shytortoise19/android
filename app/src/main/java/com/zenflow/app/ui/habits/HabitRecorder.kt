package com.zenflow.app.ui.habits

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.*
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.HabitTimer
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

class Tracking(mode: String, unit: String, target: String) {
    var mode by mutableStateOf(mode)
    var unit by mutableStateOf(unit)
    var target by mutableStateOf(target)
    private val label get() = when (mode) {
        AMOUNT -> unit.trim()
        TIMER -> "min"
        else -> ""
    }
    private val goal get() = if (mode == CHECK || target.isBlank()) 0.0 else parseAmount(target) ?: -1.0
    val valid get() = validTracking(mode, label, goal)
    fun snapshot() = Tracking(mode, unit, target)
    fun applyTo(habit: HabitEntity) = habit.copy(tracking = mode, unit = label, target = goal)
}

@Composable
fun rememberTracking(original: HabitEntity?) = rememberSaveable(original?.id, saver = listSaver<Tracking, String>(
    save = { listOf(it.mode, it.unit, it.target) },
    restore = { Tracking(it[0], it[1], it[2]) }
)) {
    Tracking(original?.tracking ?: CHECK, original?.unit?.takeIf { original.tracking == AMOUNT } ?: "km",
        original?.target?.takeIf { it > 0 }?.displayAmount().orEmpty())
}

@Composable
private fun NumberField(value: String, label: String, change: (String) -> Unit) {
    OutlinedTextField(value, { if (it.matches(Regex("""\d{0,6}([.,]\d{0,3})?"""))) change(it) },
        Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackingFields(state: Tracking) {
    Text("Track by", style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(CHECK to "Check-off", TIMER to "Timer", AMOUNT to "Amount").forEach { (key, label) ->
            FilterChip(state.mode == key, {
                if (state.mode != key) {
                    state.mode = key
                    state.target = if (key == TIMER) "10" else ""
                }
            }, { Text(label) })
        }
    }
    if (state.mode == AMOUNT) {
        OutlinedTextField(state.unit, { state.unit = it.take(16) }, Modifier.fillMaxWidth(),
            label = { Text("Unit") }, placeholder = { Text("km, pages, reps…") }, singleLine = true)
        NumberField(state.target, "Usual amount (optional)") { state.target = it }
        Text("Log what you did each day. Any positive amount counts.", style = MaterialTheme.typography.bodySmall)
    } else if (state.mode == TIMER) {
        NumberField(state.target, "Default minutes") { state.target = it }
    }
    if (!state.valid) Text(if (state.mode == TIMER) "Choose 1 second to 1,440 minutes." else
        "Enter a unit and leave the amount blank or choose a positive number.", color = MaterialTheme.colorScheme.error)
}

@Composable
fun HabitRecorder(vm: HabitsViewModel) {
    val active by vm.recording.collectAsStateWithLifecycle()
    val (habit, day) = active ?: return
    val timers by vm.timers.collectAsStateWithLifecycle()
    val timer = timers.firstOrNull { it.habitId == habit.id }
    val history by remember(habit.id) { vm.history(habit.id) }.collectAsStateWithLifecycle(emptyList())
    val saved by remember(habit.id, day) { vm.onDay(habit.id, day) }.collectAsStateWithLifecycle(null)
    val timed = habit.tracking == TIMER
    val close = { vm.recording.value = null }
    val initial = saved?.takeIf { it.unit == habit.unit }?.amount ?: habit.target
    var input by rememberSaveable(habit.id, day, initial) { mutableStateOf(initial.takeIf { it > 0 }?.displayAmount().orEmpty()) }
    val value = parseAmount(input)?.takeIf { !timed || validTracking(TIMER, "min", it) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(habit.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(DateUtils.formatDisplayDate(day))
                if (timer != null) {
                    Countdown(timer, vm)
                } else {
                    NumberField(input, if (timed) "Minutes" else "Amount in ${habit.unit}") { input = it }
                    if (!timed) {
                        val max = maxOf(10.0, habit.target * 1.5, initial * 1.5).coerceAtMost(999999.0).toFloat()
                        Slider((value ?: 0.0).toFloat().coerceIn(0f, max), {
                            input = ((it * 10.0).roundToLong() / 10.0).displayAmount()
                        }, valueRange = 0f..max)
                        Text("0 – ${max.toDouble().displayAmount()} ${habit.unit} · Type for a precise amount",
                            style = MaterialTheme.typography.bodySmall)
                    } else if (day == DateUtils.todayIso()) {
                        Button({
                            val duration = ((value ?: return@Button) * 60000).roundToLong()
                            vm.changeTimer(null, HabitTimer(habit.id, day, duration, System.currentTimeMillis() + duration))
                        }, Modifier.fillMaxWidth(), enabled = value != null) { Text("Start timer") }
                    }
                    if (saved != null) {
                        Text("Saving replaces this day’s entry.", style = MaterialTheme.typography.bodySmall)
                        TextButton({ vm.log(habit, day, null) }) { Text("Clear entry") }
                    }
                }
                if (history.isNotEmpty()) {
                    Text("Recent entries", style = MaterialTheme.typography.titleMedium)
                    history.take(7).forEach { row ->
                        Text("${row.dateIso}   ·   " + (row.amount?.let { "${it.displayAmount()} ${row.unit}" } ?: "Done"))
                    }
                }
            }
        },
        confirmButton = {
            if (timer == null) Button({ value?.let { vm.log(habit, day, it) } }, enabled = value != null) {
                Text(if (timed) "Log minutes" else "Save")
            } else TextButton(close) { Text("Minimize") }
        },
        dismissButton = { if (timer == null) TextButton(close) { Text("Cancel") } }
    )
}

@Composable
private fun Countdown(timer: HabitTimer, vm: HabitsViewModel) {
    var now by remember(timer) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer) {
        while (timer.paused == null && now < timer.endsAt) {
            delay(250)
            now = System.currentTimeMillis()
        }
    }
    val left = remainingHabitTime(timer.endsAt, timer.duration, timer.paused, now)
    val seconds = (left + 999) / 1000
    Text("%02d:%02d".format(seconds / 60, seconds % 60), style = MaterialTheme.typography.headlineLarge)
    LinearProgressIndicator(progress = { 1f - left.toFloat() / timer.duration }, modifier = Modifier.fillMaxWidth())
    Row {
        Button({
            val instant = System.currentTimeMillis()
            val remaining = remainingHabitTime(timer.endsAt, timer.duration, timer.paused, instant)
            if (remaining > 0) vm.changeTimer(timer, if (timer.paused == null) timer.copy(paused = remaining)
                else timer.copy(endsAt = instant + remaining, paused = null))
        }, enabled = left > 0) { Text(if (timer.paused == null) "Pause" else "Resume") }
        TextButton({ vm.changeTimer(timer, null) }) { Text("Discard timer") }
    }
    if (timer.duration - left >= 1000 && left > 0) {
        TextButton({ vm.finishEarly(timer) }) {
            Text("Finish now · log ${((timer.duration - left) / 60000.0).displayAmount()} min")
        }
    }
    Text("At zero the timer logs ${(timer.duration / 60000.0).displayAmount()} min for this date. Tap the habit to reopen.")
}
