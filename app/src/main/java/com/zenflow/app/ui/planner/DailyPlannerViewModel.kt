package com.zenflow.app.ui.planner

import com.zenflow.app.core.util.inJournalWindow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.GoalDao
import com.zenflow.app.data.local.dao.JournalDao
import com.zenflow.app.data.local.dao.ReminderDao
import com.zenflow.app.data.local.dao.TimeBlockDao
import com.zenflow.app.data.repository.GoogleCalendarEvent
import com.zenflow.app.data.repository.GoogleCalendarRepository
import com.zenflow.app.data.local.entity.DailyGoalEntity
import com.zenflow.app.data.local.entity.JournalEntryEntity
import com.zenflow.app.data.local.entity.ReminderEntity
import com.zenflow.app.data.local.entity.TimeBlockEntity
import com.zenflow.app.data.local.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject
import kotlin.math.roundToInt

data class UpcomingEventUi(
    val title: String,
    val dateLabel: String,
    val timeLabel: String,
    val isReminder: Boolean = false
)

data class DailyPlannerUiState(
    val todayIso: String = DateUtils.todayIso(),
    val displayDate: String = DateUtils.formatDisplayDate(DateUtils.todayIso()),
    val todayGoals: List<DailyGoalEntity> = emptyList(),
    val uncarriedYesterdayGoals: List<DailyGoalEntity> = emptyList(),
    val completedGoalsCount: Int = 0,
    val totalGoalsCount: Int = 0,
    val goalPct: Int = 0,
    val bannerDismissed: Boolean = false,
    val timeBlocks: List<TimeBlockEntity> = emptyList(),
    val calendarEvents: List<GoogleCalendarEvent> = emptyList(),
    val calendarConnected: Boolean = false,
    val calendarSyncing: Boolean = false,
    val calendarError: String? = null,
    val upcomingEvent: UpcomingEventUi? = null,
    val isNearBedtime: Boolean = false,
    val todayJournal: JournalEntryEntity? = null
)

@HiltViewModel
class DailyPlannerViewModel @Inject constructor(
    private val goalDao: GoalDao,
    private val timeBlockDao: TimeBlockDao,
    private val journalDao: JournalDao,
    private val reminderDao: ReminderDao,
    private val calendarRepository: GoogleCalendarRepository,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val bannerDismissed = MutableStateFlow(false)
    private val calendarEvents = MutableStateFlow<List<GoogleCalendarEvent>>(emptyList())
    private val calendarConnected = MutableStateFlow(false)
    private val calendarSyncing = MutableStateFlow(false)
    private val calendarError = MutableStateFlow<String?>(null)

    fun syncCalendar(accessToken: String) {
        if (accessToken.isBlank()) return
        viewModelScope.launch {
            calendarSyncing.value = true
            calendarError.value = null
            try {
                calendarEvents.value = calendarRepository.getEvents(accessToken, DateUtils.todayIso())
                calendarConnected.value = true
            } catch (error: Exception) {
                calendarError.value = error.message ?: "Couldn't sync Google Calendar."
            } finally {
                calendarSyncing.value = false
            }
        }
    }

    fun disconnectCalendar() {
        calendarEvents.value = emptyList()
        calendarConnected.value = false
        calendarError.value = null
    }

    private val plannerExtras = combine(
        reminderDao.observeAllReminders(),
        preferencesRepository.bedtimeMinutesOfDay,
        flow {
            while (true) {
                emit(LocalTime.now())
                delay(60_000L - System.currentTimeMillis() % 60_000L)
            }
        }
    ) { reminders, bedtimeMins, now ->
        Triple(reminders, bedtimeMins, now)
    }

    private val plannerState = combine(
        goalDao.observeAllGoals(),
        bannerDismissed,
        timeBlockDao.observeBlocksForDate(DateUtils.todayIso()),
        journalDao.observeEntryForDate(DateUtils.todayIso()),
        plannerExtras
    ) { allGoals, dismissed, blocks, journal, extras ->
        val today = DateUtils.todayIso()
        val yesterday = DateUtils.yesterdayIso(today)
        val priorityRank = mapOf("high" to 0, "medium" to 1, "low" to 2)

        val todayGoals = allGoals
            .filter { it.dateIso == today }
            .sortedBy { priorityRank[it.priority] ?: 3 }

        val todayNormalized = todayGoals.map { it.text.trim().lowercase() }.toSet()
        val uncarried = allGoals.filter {
            it.dateIso == yesterday && !it.completed && it.text.trim().lowercase() !in todayNormalized
        }

        val done = todayGoals.count { it.completed }
        val total = todayGoals.size
        val pct = if (total > 0) ((done.toFloat() / total) * 100f).roundToInt() else 0

        val now = extras.third
        val nowHhMm = "%02d:%02d".format(now.hour, now.minute)
        val nowMins = now.hour * 60 + now.minute
        val bedtimeMins = extras.second
        val nearBedtime = inJournalWindow(nowMins, bedtimeMins)

        val sortedBlocks = blocks.sortedBy { it.startTime }
        val nextBlock = sortedBlocks.firstOrNull { !it.completed && it.startTime >= nowHhMm }
            ?: sortedBlocks.firstOrNull { !it.completed }

        val reminders: List<ReminderEntity> = extras.first
        val nextReminder = reminders.firstOrNull { it.enabled && it.timeLabel >= nowHhMm }
            ?: reminders.firstOrNull { it.enabled }

        val upcoming = when {
            nextBlock != null -> UpcomingEventUi(
                title = nextBlock.title,
                dateLabel = DateUtils.formatDisplayDate(today),
                timeLabel = "${nextBlock.startTime} – ${nextBlock.endTime}",
                isReminder = false
            )
            nextReminder != null -> UpcomingEventUi(
                title = nextReminder.title,
                dateLabel = DateUtils.formatDisplayDate(today),
                timeLabel = nextReminder.timeLabel,
                isReminder = true
            )
            else -> null
        }

        DailyPlannerUiState(
            todayIso = today,
            displayDate = DateUtils.formatDisplayDate(today),
            todayGoals = todayGoals,
            uncarriedYesterdayGoals = uncarried,
            completedGoalsCount = done,
            totalGoalsCount = total,
            goalPct = pct,
            bannerDismissed = dismissed,
            timeBlocks = sortedBlocks,
            upcomingEvent = upcoming,
            isNearBedtime = nearBedtime,
            todayJournal = journal
        )
    }

    val uiState: StateFlow<DailyPlannerUiState> = combine(
        plannerState, calendarEvents, calendarConnected, calendarSyncing, calendarError
    ) { planner, events, connected, syncing, error ->
        planner.copy(
            calendarEvents = events,
            calendarConnected = connected,
            calendarSyncing = syncing,
            calendarError = error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DailyPlannerUiState())

    // Daily Goals
    fun saveGoal(editingId: String?, text: String, priority: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val existing = if (editingId != null) {
                goalDao.getAllGoalsOnce().firstOrNull { it.id == editingId }
            } else null
            goalDao.upsertGoal(
                existing?.copy(text = clean, priority = priority)
                    ?: DailyGoalEntity(
                        id = "goal_${UUID.randomUUID()}",
                        dateIso = DateUtils.todayIso(),
                        text = clean,
                        priority = priority,
                        completed = false
                    )
            )
        }
    }

    fun toggleGoal(goal: DailyGoalEntity) {
        viewModelScope.launch { goalDao.upsertGoal(goal.copy(completed = !goal.completed)) }
    }

    fun deleteGoal(id: String) {
        viewModelScope.launch { goalDao.deleteGoalById(id) }
    }

    fun carryOverOne(goal: DailyGoalEntity) {
        viewModelScope.launch {
            goalDao.upsertGoal(
                DailyGoalEntity(
                    id = "goal_${UUID.randomUUID()}",
                    dateIso = DateUtils.todayIso(),
                    text = goal.text,
                    priority = goal.priority,
                    completed = false
                )
            )
        }
    }

    fun carryOverAll() {
        val list = uiState.value.uncarriedYesterdayGoals
        if (list.isEmpty()) return
        viewModelScope.launch {
            val today = DateUtils.todayIso()
            goalDao.upsertGoals(
                list.map {
                    DailyGoalEntity(
                        id = "goal_${UUID.randomUUID()}",
                        dateIso = today,
                        text = it.text,
                        priority = it.priority,
                        completed = false
                    )
                }
            )
        }
    }

    fun dismissBanner() {
        bannerDismissed.value = true
    }

    // Time Blocks
    fun addTimeBlock(title: String, startTime: String, endTime: String, colorHex: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            timeBlockDao.upsertBlock(
                TimeBlockEntity(
                    id = "tb_${UUID.randomUUID()}",
                    dateIso = DateUtils.todayIso(),
                    startTime = startTime.trim().ifEmpty { "09:00" },
                    endTime = endTime.trim().ifEmpty { "10:00" },
                    title = cleanTitle,
                    colorHex = colorHex
                )
            )
        }
    }

    fun toggleTimeBlock(block: TimeBlockEntity) {
        viewModelScope.launch {
            timeBlockDao.upsertBlock(block.copy(completed = !block.completed))
        }
    }

    fun deleteTimeBlock(id: String) {
        viewModelScope.launch { timeBlockDao.deleteBlockById(id) }
    }

    // Journal & End-of-Day Reset
    fun saveJournalAndReset(
        mood: Int,
        content: String,
        dayRating: Int,
        win: String,
        happyMoment: String,
        improve: String,
        tomorrowPriority: String
    ) {
        val today = DateUtils.todayIso()
        val existing = uiState.value.todayJournal
        viewModelScope.launch {
            val entity = existing?.copy(
                mood = mood.coerceIn(1, 5),
                content = content.trim(),
                dayRating = dayRating.coerceIn(1, 5),
                win = win.trim(),
                happyMoment = happyMoment.trim(),
                improve = improve.trim(),
                tomorrowPriority = tomorrowPriority.trim(),
                updatedAtMillis = System.currentTimeMillis()
            ) ?: JournalEntryEntity(
                id = "journal-${UUID.randomUUID()}",
                dateIso = today,
                mood = mood.coerceIn(1, 5),
                content = content.trim(),
                gratitude = happyMoment.trim(),
                dayRating = dayRating.coerceIn(1, 5),
                win = win.trim(),
                happyMoment = happyMoment.trim(),
                improve = improve.trim(),
                tomorrowPriority = tomorrowPriority.trim()
            )
            journalDao.upsertEntry(entity)
        }
    }
}
