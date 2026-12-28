package com.zenflow.app.ui.library

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.zenflow.app.core.security.KeystoreManager
import com.zenflow.app.data.local.ZenFlowDatabase
import com.zenflow.app.data.local.dao.Book
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.MajorTodoEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.*
import kotlinx.serialization.json.Json
import java.net.InetAddress
import java.net.URL
import java.security.KeyStore
import java.security.cert.CertificateFactory
import javax.inject.Inject
import javax.net.ssl.*

@Serializable
private data class DeskData(val books: List<Book>, val goals: List<DailyGoalEntity>, val todos: List<MajorTodoEntity>)

@Serializable
private data class Transfer(val data: DeskData, val receipt: String)

@Serializable
private data class PairFile(val host: String, val certificate: String, val token: String) {
    fun validate() {
        require(host.matches(Regex("""([0-9]{1,3}\.){3}[0-9]{1,3}""")))
        require(InetAddress.getByName(host).isSiteLocalAddress)
        require(token.matches(Regex("[a-f0-9]{64}")))
    }

    fun exchange(data: Transfer): Transfer {
        validate()
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(Base64.decode(certificate, Base64.DEFAULT).inputStream())
        val trust = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null)
            setCertificateEntry("desktop", cert)
        }
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(trust)
        val tls = SSLContext.getInstance("TLS").apply { init(null, factory.trustManagers, null) }
        val request = URL("https://$host:8743/sync").openConnection(java.net.Proxy.NO_PROXY) as HttpsURLConnection
        try {
            request.sslSocketFactory = tls.socketFactory
            request.instanceFollowRedirects = false
            request.connectTimeout = 6000
            request.readTimeout = 15000
            request.requestMethod = "POST"
            request.doOutput = true
            request.setRequestProperty("Authorization", "Bearer $token")
            request.setRequestProperty("Content-Type", "application/json")
            val bytes = Json { encodeDefaults = true }.encodeToString(data).toByteArray()
            require(bytes.size <= 8_388_608)
            request.setFixedLengthStreamingMode(bytes.size)
            request.outputStream.use { it.write(bytes) }
            if (request.responseCode == 409) error("conflict")
            require(request.responseCode == 200 && request.contentLength in 1..8_388_608)
            val result = ByteArray(request.contentLength)
            java.io.DataInputStream(request.inputStream).use { it.readFully(result) }
            return Json.decodeFromString(result.decodeToString())
        } finally { request.disconnect() }
    }
}

@HiltViewModel
class DeskModel @Inject constructor(
    private val db: ZenFlowDatabase,
    private val keys: KeystoreManager,
    @ApplicationContext private val context: Context
) : ViewModel() {
    val books = db.bookDao().observe()
    fun save(book: Book) { if (book.valid()) viewModelScope.launch { db.bookDao().save(book) } }
    fun remove(id: String) { viewModelScope.launch { db.bookDao().remove(id) } }

    private val prefs = context.getSharedPreferences("desk", Context.MODE_PRIVATE)
    val paired = MutableStateFlow(prefs.contains("pair"))
    val message = MutableStateFlow("")
    val busy = MutableStateFlow(false)

    fun forget() {
        prefs.edit().clear().apply()
        paired.value = false
        message.value = "PC disconnected."
    }

    private suspend fun snapshot() = DeskData(db.bookDao().all(),
        db.goalDao().getAllGoalsOnce().sortedBy { it.id },
        db.majorTodoDao().getAllTodosOnce().sortedBy { it.id })

    fun connect(file: Uri? = null) {
        if (!busy.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (file != null) {
                    val bytes = requireNotNull(context.contentResolver.openInputStream(file)).use {
                        val buffer = ByteArray(8192)
                        val n = java.io.DataInputStream(it).run {
                            var count = 0
                            while (count < buffer.size) {
                                val read = read(buffer, count, buffer.size - count)
                                if (read < 0) break
                                count += read
                            }
                            count
                        }
                        require(n < buffer.size)
                        buffer.copyOf(n)
                    }
                    val config = Json.decodeFromString<PairFile>(bytes.decodeToString())
                    config.validate()
                    check(prefs.edit().putString("pair", keys.encryptPassphrase(bytes)).commit())
                    paired.value = true
                    message.value = "Ready for ${config.host}. Sync only with your own PC."
                    return@launch
                }
                val key = requireNotNull(prefs.getString("pair", null))
                val config = Json.decodeFromString<PairFile>(keys.decryptPassphrase(key).decodeToString())
                val before = db.withTransaction { snapshot() }
                val response = config.exchange(Transfer(before, prefs.getString("receipt", "").orEmpty()))
                val after = response.data
                require(after.books.all { it.valid() })
                require(after.goals.all { it.text.isNotBlank() && java.time.LocalDate.parse(it.dateIso).toString() == it.dateIso })
                require(after.todos.all { it.text.isNotBlank() })
                db.withTransaction {
                    check(snapshot() == before) { "changed" }
                    after.books.filterNot { it in before.books }.forEach { db.bookDao().save(it) }
                    after.goals.filterNot { it in before.goals }.forEach { db.goalDao().upsertGoal(it) }
                    after.todos.filterNot { it in before.todos }.forEach { db.majorTodoDao().upsertTodo(it) }
                }
                prefs.edit().putString("receipt", response.receipt).apply()
                message.value = "Synced ${after.books.size} books and ${after.goals.size + after.todos.size} tasks."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message.value = when (e.message) {
                    "conflict" -> "Both devices edited the same item. Resolve it on the PC and sync again."
                    "changed" -> "Phone changed during sync. Please retry."
                    else -> "Check the PC server, Wi-Fi and pairing file. Phone records are unchanged."
                }
            } finally { busy.value = false }
        }
    }
}
