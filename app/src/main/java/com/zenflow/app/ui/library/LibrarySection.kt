package com.zenflow.app.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.data.local.dao.Book
import com.zenflow.app.ui.theme.NotebookCard
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Composable
fun DeskSettings(vm: DeskModel = hiltViewModel()) {
    val paired by vm.paired.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) vm.connect(it)
    }
    NotebookCard(Modifier.fillMaxWidth()) {
        Text("Local PC", style = MaterialTheme.typography.titleLarge)
        Text("Sync books, daily goals and to-dos over Wi-Fi. Only use a pairing file from your own computer.")
        if (paired) {
            Button({ vm.connect() }, enabled = !busy) { Text(if (busy) "Syncing…" else "Sync now") }
            TextButton(vm::forget, enabled = !busy) { Text("Forget PC") }
        } else OutlinedButton({ picker.launch(arrayOf("*/*")) }, enabled = !busy) { Text("Load pairing file") }
        if (message.isNotBlank()) Text(message)
    }
}

@Composable
fun LibrarySection(vm: DeskModel = hiltViewModel()) {
    var section by rememberSaveable { mutableStateOf("") }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ section = "Books" }, Modifier.weight(1f)) { Text("Books") }
        OutlinedButton({ section = "90 Days of Technical Mastery" }, Modifier.weight(1f)) { Text("90 Days") }
    }
    if (section.isEmpty()) return
    Dialog({ section = "" }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(18.dp)) {
                Row {
                    Text(section, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    TextButton({ section = "" }) { Text("Close") }
                }
                if (section == "Books") Shelf(vm) else Mastery()
            }
        }
    }
}

@Composable
private fun Shelf(vm: DeskModel) {
    val books by vm.books.collectAsStateWithLifecycle(emptyList())
    var edit by remember { mutableStateOf<Book?>(null) }
    Button({ edit = Book(UUID.randomUUID().toString(), "") }) { Text("Add book") }
    if (books.isEmpty()) Text("Add a book to track your place and keep reading notes.")
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(books, key = { it.id }) { book ->
            NotebookCard(Modifier.fillMaxWidth()) {
                Text(book.title, style = MaterialTheme.typography.titleLarge)
                if (book.author.isNotBlank()) Text(book.author)
                Text(when {
                    book.finished -> "Finished"
                    book.pages > 0 -> "Page ${book.page} of ${book.pages}"
                    else -> "Page ${book.page}"
                })
                if (book.notes.isNotBlank()) Text(book.notes, maxLines = 3)
                TextButton({ edit = book }) { Text("Update reading") }
            }
        }
    }
    edit?.let { original ->
        var book by remember { mutableStateOf(original) }
        var page by remember { mutableStateOf(original.page.takeIf { it > 0 }?.toString().orEmpty()) }
        var total by remember { mutableStateOf(original.pages.takeIf { it > 0 }?.toString().orEmpty()) }
        var deleting by remember { mutableStateOf(false) }
        val draft = book.copy(title = book.title.trim(), page = page.toIntOrNull() ?: 0, pages = total.toIntOrNull() ?: 0)
        AlertDialog(onDismissRequest = { edit = null }, title = { Text(if (deleting) "Remove this book?" else "Reading log") },
            text = {
                if (deleting) Text(original.title) else Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(book.title, { book = book.copy(title = it) }, label = { Text("Title") })
                    OutlinedTextField(book.author, { book = book.copy(author = it) }, label = { Text("Author") })
                    OutlinedTextField(page, { page = it.filter(Char::isDigit).take(7) }, label = { Text("Current page") })
                    OutlinedTextField(total, { total = it.filter(Char::isDigit).take(7) }, label = { Text("Total pages (optional)") })
                    if (draft.pages > 0 && draft.page > draft.pages) Text("Current page exceeds the total.")
                    OutlinedTextField(book.notes, { book = book.copy(notes = it) }, label = { Text("Notes") })
                    Row { Checkbox(book.finished, { book = book.copy(finished = it) }); Text("Finished", Modifier.padding(top = 12.dp)) }
                    if (original.title.isNotEmpty()) TextButton({ deleting = true }) { Text("Remove book") }
                }
            }, confirmButton = {
                Button({
                    if (deleting) vm.remove(original.id) else vm.save(draft)
                    edit = null
                }, enabled = deleting || draft.valid()) { Text(if (deleting) "Remove" else "Save") }
            }, dismissButton = { TextButton({ edit = null }) { Text("Cancel") } })
    }
}

@Serializable
private data class Lesson(val title: String, val body: String, val url: String)

@Composable
private fun Mastery() {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val file = remember { java.io.File(context.noBackupFilesDir, "mastery.enc") }
    val keys = remember { com.zenflow.app.core.security.KeystoreManager() }
    var days by remember { mutableStateOf(emptyList<Lesson>()) }
    var current by rememberSaveable { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    fun read(source: android.net.Uri?) {
        scope.launch {
            try {
                days = withContext(Dispatchers.IO) {
                    val bytes = if (source == null) keys.decryptPassphrase(file.readText()) else {
                        requireNotNull(context.contentResolver.openInputStream(source)).bufferedReader().use {
                            val buf = CharArray(500000)
                            var n = 0
                            while (n < buf.size) {
                                val count = it.read(buf, n, buf.size - n)
                                if (count < 0) break
                                n += count
                            }
                            require(n < buf.size)
                            String(buf, 0, n).toByteArray()
                        }
                    }
                    val plan = Json.decodeFromString<List<Lesson>>(bytes.decodeToString())
                    require(plan.size == 91 && plan.all { it.url.matches(Regex("https://app[.]notion[.]com/p/[a-f0-9]{32}")) })
                    if (source != null) file.writeText(keys.encryptPassphrase(bytes))
                    plan
                }
                message = ""
            } catch (e: Exception) { message = "Could not read the plan. Choose Mastery.json." }
        }
    }
    LaunchedEffect(Unit) { if (file.exists()) read(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) read(it) }
    Row {
        TextButton({ picker.launch(arrayOf("*/*")) }) { Text("Load offline plan") }
        TextButton({
            runCatching { uri.openUri(days.getOrNull(current)?.url ?: "https://app.notion.com/p/4407183f7ffe8101b1abda6cc0c33164") }
                .onFailure { message = "No browser available." }
        }) { Text("Open Notion") }
    }
    if (message.isNotEmpty()) Text(message)
    if (days.isEmpty()) Text("Choose Mastery.json to read all 90 days offline. Use Notion for live updates.")
    else {
        Row {
            TextButton({ current-- }, enabled = current > 0) { Text("Previous") }
            TextButton({ current = 0 }) { Text("Overview") }
            TextButton({ current++ }, enabled = current < 90) { Text("Next") }
        }
        key(current) {
            LazyColumn {
                item { Text(days[current].title, style = MaterialTheme.typography.titleLarge) }
                item { androidx.compose.foundation.text.selection.SelectionContainer { Text(days[current].body) } }
                if (current == 0) items(90) { index ->
                    TextButton({ current = index + 1 }) { Text(days[index + 1].title) }
                }
            }
        }
    }
}
