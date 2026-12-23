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
    private val habitDao: HabitDao,
    private val todos: MajorTodoDao,
    private val goals: GoalDao,
    private val journal: JournalDao,
    private val quotes: DailyQuoteService,
    private val preferences: UserPreferencesRepository
) : ViewModel() {
    val selectedDate = androidx.compose.runtime.mutableStateOf<String?>(null)
    val page = combine(localMinutes, preferences.bedtimeMinutesOfDay, goals.observeAllGoals(),
        journal.observeAllEntries()) { now, bed, tasks, entries ->
        val date = now.toLocalDate().toString()
        Notebook(date, inJournalWindow(now.hour * 60 + now.minute, bed),
            tasks, entries)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(0, 0), null)

    val name = preferences.userName
    val water = journal.observeWater()
    val moodCheckIns = journal.observeMoodCheckIns()
    val major = todos.observeAllTodos()
    val completions = habitDao.observeAllCompletions()
    val greeting = localMinutes.map {
        when (it.hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }.distinctUntilChanged()

    val affirmation = MutableStateFlow("")
    val word = MutableStateFlow<com.zenflow.app.core.network.WordOfTheDay?>(null)

    init {
        viewModelScope.launch {
            localDates.collectLatest { day ->
                affirmation.value = ""
                word.value = null
                kotlinx.coroutines.coroutineScope {
                    launch {
                        affirmation.value = (preferences.getCachedAffirmation(day)
                            ?: quotes.fetchDailyAffirmation().also { preferences.cacheAffirmation(day, it) }).text
                    }
                    launch {
                        word.value = preferences.getCachedWordOfTheDay(day)
                            ?: quotes.fetchWordOfTheDay().also { preferences.cacheWordOfTheDay(day, it) }
                    }
                }
            }
        }
    }

    fun water(day: String, delta: Int) {
        viewModelScope.launch { journal.changeWater(day, delta) }
    }

    fun logMood(day: String, moodKey: String) {
        viewModelScope.launch {
            journal.saveMoodCheckIn(
                MoodCheckIn(
                    id = "mood_${UUID.randomUUID()}",
                    dateIso = day,
                    mood = moodKey,
                    enteredAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteMoodCheckIn(id: String) {
        viewModelScope.launch { journal.deleteMoodCheckIn(id) }
    }

    fun tick(todo: MajorTodoEntity) {
        viewModelScope.launch { todos.upsertTodo(todo.copy(completed = !todo.completed)) }
    }

    fun writeGoal(day: String, old: DailyGoalEntity?, text: String, priority: String = "medium") {
        if (text.isBlank()) return
        viewModelScope.launch {
            goals.upsertGoal(old?.copy(text = text.trim(), priority = priority) ?: DailyGoalEntity(
                "goal_${UUID.randomUUID()}", day, text.trim(), priority, false))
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
