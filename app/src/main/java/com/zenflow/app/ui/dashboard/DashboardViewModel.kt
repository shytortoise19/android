package com.zenflow.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.network.DailyQuoteService
import com.zenflow.app.core.util.*
import com.zenflow.app.data.local.dao.*
import com.zenflow.app.data.local.entity.*
import com.zenflow.app.data.local.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Notebook(
    val date: String,
    val evening: Boolean,
    val goals: List<DailyGoalEntity>,
    val entries: List<JournalEntryEntity>
) {
    fun entry(day: String) = entries.firstOrNull { it.dateIso == day }
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    backups: com.zenflow.app.data.repository.BackupRepository,
    private val goals: GoalDao,
    private val journal: JournalDao,
    private val quotes: DailyQuoteService,
    private val preferences: UserPreferencesRepository
) : ViewModel() {
    val page = combine(localMinutes, preferences.bedtimeMinutesOfDay, goals.observeAllGoals(),
        journal.observeAllEntries()) { now, bed, tasks, entries ->
        val date = now.toLocalDate().toString()
        Notebook(date, inJournalWindow(now.hour * 60 + now.minute, bed),
            tasks.filter { it.dateIso == date }.take(3), entries)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(0, 0), null)

    val affirmation = MutableStateFlow("")
    fun loadAffirmation(day: String) {
        viewModelScope.launch {
            val item = preferences.getCachedAffirmation(day) ?: quotes.fetchDailyAffirmation().also {
                preferences.cacheAffirmation(day, it)
            }
            affirmation.value = item.text
        }
    }

    fun writeGoal(day: String, old: DailyGoalEntity?, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            goals.upsertGoal(old?.copy(text = text.trim()) ?: DailyGoalEntity(
                "goal_${UUID.randomUUID()}", day, text.trim(), "medium", false))
        }
    }

    fun tick(goal: DailyGoalEntity) {
        viewModelScope.launch { goals.upsertGoal(goal.copy(completed = !goal.completed)) }
    }

    private val lock = Mutex()
    val drafts = androidx.compose.runtime.mutableStateMapOf<String, JournalEntryEntity>()
    val status = androidx.compose.runtime.mutableStateMapOf<String, String>()

    init {
        viewModelScope.launch {
            backups.restoreGeneration.drop(1).collect {
                drafts.clear()
                status.clear()
            }
        }
    }

    fun draft(day: String, book: Notebook) = drafts[day] ?: book.entry(day)
        ?: JournalEntryEntity("journal-$day", day, 3, "", "")

    fun save(entry: JournalEntryEntity) {
        val day = entry.dateIso
        val edit = entry.copy(updatedAtMillis = System.currentTimeMillis())
        drafts[day] = edit
        status[day] = "Saving…"
        viewModelScope.launch {
            lock.withLock {
                if (drafts[day] !== edit) return@withLock
                try {
                    journal.upsertEntry(edit)
                    if (drafts[day] === edit) status[day] = "Saved"
                } catch (e: Exception) {
                    status[day] = "Couldn’t save. Tap to retry."
                }
            }
        }
    }
}
