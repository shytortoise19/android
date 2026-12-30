package com.zenflow.app.ui.notebook

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.zenflow.app.data.local.ZenFlowDatabase
import com.zenflow.app.data.local.dao.*
import com.zenflow.app.data.local.entity.MajorTodoEntity
import com.zenflow.app.ui.theme.NotebookCard
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.launch

fun quickItems(raw: String) = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

@HiltViewModel
class NotebookModel @Inject constructor(private val db: ZenFlowDatabase) : ViewModel() {
    private val dao = db.notebookDao()
    val lists = dao.lists()
    val tasks = dao.tasks()
    fun month(prefix: String) = dao.month(prefix)
    fun save(entry: MoneyEntry) {
        if (entry.valid()) viewModelScope.launch { dao.save(entry) }
    }
    fun delete(entry: MoneyEntry) { viewModelScope.launch { dao.deleteEntry(entry.id) } }
    fun rename(old: String?, name: String) {
        viewModelScope.launch {
            db.withTransaction {
                if (name.isNotEmpty()) dao.addList(NamedList(name))
                if (!old.isNullOrEmpty()) {
                    dao.moveList(old, name)
                    dao.removeList(old)
                }
            }
        }
    }
    fun add(raw: String, list: String) {
        val today = LocalDate.now().toString()
        val rows = quickItems(raw).map {
            MajorTodoEntity(UUID.randomUUID().toString(), it, "medium", "", list, false, today)
        }
        if (rows.isNotEmpty()) viewModelScope.launch { dao.addTasks(rows) }
    }
    fun check(row: MajorTodoEntity, done: Boolean) { viewModelScope.launch { dao.check(row.id, done) } }
    fun edit(row: MajorTodoEntity) {
        viewModelScope.launch {
            dao.edit(row.id, row.text, row.category, row.status, row.dueDateIso, row.completed)
        }
    }
    fun remove(row: MajorTodoEntity) { viewModelScope.launch { db.majorTodoDao().deleteTodoById(row.id) } }
}

@Composable
internal fun DateButton(date: String, change: (String) -> Unit) {
    val context = LocalContext.current
    TextButton({
        val start = runCatching { LocalDate.parse(date) }.getOrElse { LocalDate.now() }
        DatePickerDialog(context, { _, year, month, day ->
            change(LocalDate.of(year, month + 1, day).toString())
        }, start.year, start.monthValue - 1, start.dayOfMonth).show()
    }) { Text(date.ifBlank { "Add deadline" }) }
}

@Composable
private fun ListTabs(names: List<String>, selected: String, choose: (String) -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(names.size, selected) {
        if (selected == names.lastOrNull()) scroll.animateScrollTo(scroll.maxValue)
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEach { name ->
            FilterChip(selected == name, { choose(name) }, { Text(name.ifBlank { "Inbox" }) })
        }
    }
}

@Composable
fun ListsScreen(vm: NotebookModel = hiltViewModel()) {
    val lists by vm.lists.collectAsStateWithLifecycle(emptyList())
    val rows by vm.tasks.collectAsStateWithLifecycle(emptyList())
    val names = (listOf("") + lists.map { it.name } + rows.map { it.category }).distinct()
    var selected by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var naming by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var input by rememberSaveable { mutableStateOf("") }
    var multiline by rememberSaveable { mutableStateOf(false) }
    val visible = rows.filter { it.category == selected }.sortedBy { it.completed }
    fun submit() {
        if (input.isNotBlank()) {
            vm.add(input, selected)
            input = ""
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("My lists", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            if (selected.isNotBlank()) TextButton({
                title = selected
                renaming = true
                naming = true
            }) { Text("Manage") }
            TextButton({ title = ""; renaming = false; naming = true }) { Text("+ New list") }
        }
        ListTabs(names, selected) { selected = it }
        OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(),
            label = { Text(if (multiline) "One item per line" else "Add to " + selected.ifBlank { "Inbox" }) },
            singleLine = !multiline, maxLines = if (multiline) 5 else 1,
            keyboardOptions = KeyboardOptions(imeAction = if (multiline) ImeAction.Default else ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ multiline = !multiline }) { Text(if (multiline) "Single item" else "Paste a list") }
            Button({ submit() }, enabled = input.isNotBlank()) { Text("Add") }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (visible.isEmpty()) item { Text("Add an item above. Tap its name later for status and deadline.") }
            items(visible, key = { it.id }) { row ->
                NotebookCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(row.completed, { vm.check(row, it) })
                        Column(Modifier.weight(1f).clickable { editing = row.id }.heightIn(min = 48.dp),
                            verticalArrangement = Arrangement.Center) {
                            Text(row.text)
                            val detail = listOf(if (row.completed) "Done" else row.status, row.dueDateIso)
                                .filter { it.isNotBlank() }.joinToString(" · ")
                            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
    if (naming) {
        var removing by remember { mutableStateOf(false) }
        val name = title.trim()
        val valid = name.isNotEmpty() && !name.equals("Inbox", true) && names.none { it.equals(name, true) }
        AlertDialog(onDismissRequest = { naming = false },
            title = { Text(if (removing) "Remove this list?" else if (renaming) "Manage list" else "New list") },
            text = {
                if (removing) Text("Items will move to Inbox.") else Column {
                    OutlinedTextField(title, { title = it.take(48) }, label = { Text("List name") },
                        placeholder = { Text("Things to buy") }, singleLine = true)
                    if (!valid && name.isNotBlank() && name != selected) Text("Choose a different name.")
                    if (renaming) TextButton({ removing = true }) { Text("Remove list") }
                }
            }, confirmButton = {
                Button({
                    val destination = if (removing) "" else name
                    vm.rename(if (renaming) selected else null, destination)
                    selected = destination
                    naming = false
                }, enabled = valid || removing) { Text(if (removing) "Move to Inbox" else "Save") }
            }, dismissButton = { TextButton({ naming = false }) { Text("Cancel") } })
    }
    rows.find { it.id == editing }?.let { row ->
        key(row.id) { EditListItem(row, names, vm) { editing = null } }
    }
}

@Composable
private fun EditListItem(row: MajorTodoEntity, names: List<String>, vm: NotebookModel, close: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(row.text) }
    var list by rememberSaveable { mutableStateOf(row.category) }
    var status by rememberSaveable { mutableStateOf(row.status) }
    var deadline by rememberSaveable { mutableStateOf(row.dueDateIso) }
    var deleting by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = close, title = { Text(if (deleting) "Delete item?" else "Edit item") },
        text = {
            if (deleting) Text(row.text) else Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(title, { title = it }, label = { Text("Item") })
                ListTabs(names, list) { list = it }
                OutlinedTextField(status, { status = it.take(48) }, label = { Text("Status (optional)") },
                    placeholder = { Text("In progress, waiting…") }, singleLine = true)
                Row {
                    DateButton(deadline) { deadline = it }
                    if (deadline.isNotBlank()) TextButton({ deadline = "" }) { Text("Clear") }
                }
                TextButton({ deleting = true }) { Text("Delete item") }
            }
        }, confirmButton = {
            Button({
                if (deleting) vm.remove(row) else vm.edit(row.copy(text = title.trim(), category = list,
                    status = status.trim(), dueDateIso = deadline))
                close()
            }, enabled = deleting || title.isNotBlank()) { Text(if (deleting) "Delete" else "Save") }
        }, dismissButton = { TextButton(close) { Text("Cancel") } })
}
