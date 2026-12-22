package com.zenflow.app.ui.dashboard

import com.zenflow.app.core.util.dueOn
import com.zenflow.app.core.util.streaks
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.network.DailyAffirmation
import com.zenflow.app.core.network.DailyQuoteService
import com.zenflow.app.core.network.WordOfTheDay
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.GoalDao
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.dao.JournalDao
import com.zenflow.app.data.local.dao.PomodoroDao
import com.zenflow.app.data.local.dao.RoutineDao
import com.zenflow.app.data.local.entity.HabitEntity
import com.zenflow.app.data.local.entity.JournalEntryEntity
import com.zenflow.app.data.local.entity.RoutineCompletionEntity
import com.zenflow.app.data.local.entity.RoutineStepEntity
import com.zenflow.app.data.local.preferences.UserPreferencesRepository
import com.zenflow.app.domain.analytics.AnalyticsCalculator
import com.zenflow.app.domain.analytics.DailyMetricPoint
import com.zenflow.app.ui.routines.RoutineStepUi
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

data class DashboardHabitItem(
    val habit: HabitEntity,
    val completedToday: Boolean,
    val streak: Int
)

data class DashboardUiState(
    val greeting: String = DateUtils.timeOfDayGreeting(),
    val formattedDate: String = DateUtils.formatDisplayDate(DateUtils.todayIso()),
    val completedHabitsCount: Int = 0,
    val totalHabitsCount: Int = 0,
    val completedGoalsCount: Int = 0,
    val totalGoalsCount: Int = 0,
    val goalPercent: Int = 0,
    val todayMood: Int? = null,
    val focusMinutesToday: Int = 0,
    val focusSessionsToday: Int = 0,
    val todayHabits: List<DashboardHabitItem> = emptyList(),
    val habit7DayBars: List<DailyMetricPoint> = emptyList(),
    val wordOfTheDay: WordOfTheDay? = null,
    val isWotdLoading: Boolean = false,
    val affirmation: DailyAffirmation? = null,
    val isAffirmationLoading: Boolean = false,
    val isAffirmationStarred: Boolean = false,
    val starredAffirmations: List<DailyAffirmation> = emptyList(),
    val activeRoutinePeriod: String = "morning",
    val activeRoutineSteps: List<RoutineStepUi> = emptyList()
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val habitDao: HabitDao,
    private val goalDao: GoalDao,
    private val journalDao: JournalDao,
    private val pomodoroDao: PomodoroDao,
    private val routineDao: RoutineDao,
    private val quoteService: DailyQuoteService,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val wotdState = MutableStateFlow<Pair<WordOfTheDay?, Boolean>>(null to true)
    private val affirmationState = MutableStateFlow<Pair<DailyAffirmation?, Boolean>>(null to true)

    private val routineCombined = combine(
        routineDao.observeAllSteps(),
        routineDao.observeAllCompletions(),
        preferencesRepository.bedtimeMinutesOfDay
    ) { steps, completions, bedtimeMins ->
        Triple(steps, completions, bedtimeMins)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        habitDao.observeActiveHabits(),
        habitDao.observeAllCompletions(),
        goalDao.observeGoalsForDate(DateUtils.todayIso()),
        journalDao.observeEntryForDate(DateUtils.todayIso()),
        pomodoroDao.observeSessionsForDate(DateUtils.todayIso()),
        wotdState,
        affirmationState,
        preferencesRepository.userName,
        preferencesRepository.starredAffirmations,
        routineCombined
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val habits = values[0] as List<HabitEntity>
        @Suppress("UNCHECKED_CAST")
        val completions = values[1] as List<com.zenflow.app.data.local.entity.HabitCompletionEntity>
        @Suppress("UNCHECKED_CAST")
        val goals = values[2] as List<com.zenflow.app.data.local.entity.DailyGoalEntity>
        val todayEntry = values[3] as JournalEntryEntity?
        @Suppress("UNCHECKED_CAST")
        val sessions = values[4] as List<com.zenflow.app.data.local.entity.PomodoroSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val wotdPair = values[5] as Pair<WordOfTheDay?, Boolean>
        @Suppress("UNCHECKED_CAST")
        val affPair = values[6] as Pair<DailyAffirmation?, Boolean>
        val userName = values[7] as String
        @Suppress("UNCHECKED_CAST")
        val starred = values[8] as List<DailyAffirmation>
        @Suppress("UNCHECKED_CAST")
        val routineTriple = values[9] as Triple<List<RoutineStepEntity>, List<RoutineCompletionEntity>, Int>

        val today = DateUtils.todayIso()
        val completionsByHabit = completions.groupBy { it.habitId }
            .mapValues { (_, list) -> list.map { it.dateIso }.toSet() }

        val todayHabitItems = habits.filter { it.dueOn(java.time.LocalDate.parse(today)) }.map { h ->
            val dates = completionsByHabit[h.id].orEmpty()
            DashboardHabitItem(
                habit = h,
                completedToday = today in dates,
                streak = h.streaks(dates, java.time.LocalDate.parse(today)).first
            )
        }

        val completedHabits = todayHabitItems.count { it.completedToday }
        val totalHabits = todayHabitItems.size

        val completedGoals = goals.count { it.completed }
        val totalGoals = goals.size
        val goalPct = if (totalGoals > 0) ((completedGoals.toFloat() / totalGoals) * 100f).roundToInt() else 0

        val last7Days = DateUtils.lastNDaysIso(7, today)
        val habit7DayBars = last7Days.map { day ->
            val scheduled = habits.filter { it.dueOn(java.time.LocalDate.parse(day)) }
            val doneOnDay = scheduled.count { h -> day in completionsByHabit[h.id].orEmpty() }
            val pct = if (scheduled.isNotEmpty()) ((doneOnDay.toFloat() / scheduled.size) * 100f).roundToInt().toFloat() else 0f
            DailyMetricPoint(
                dateIso = day,
                shortLabel = DateUtils.weekdayInitial(day),
                value = pct,
                count = doneOnDay,
                total = scheduled.size
            )
        }

        val currentAff = affPair.first
        val isStarred = currentAff != null && starred.any { it.text == currentAff.text }

        // Show Night Routine within 3 hours of bedtime (or late night before 4 AM), else Morning/Day Routine
        val nowTime = LocalTime.now()
        val nowMins = nowTime.hour * 60 + nowTime.minute
        val bedtimeMins = routineTriple.third
        val windDownStart = (bedtimeMins - 180).coerceAtLeast(0)
        val activePeriod = if (nowMins >= windDownStart || nowMins < 240) "night" else "morning"
        val doneRoutineIds = routineTriple.second.filter { it.dateIso == today }.map { it.stepId }.toSet()
        val activeRoutineSteps = routineTriple.first
            .filter { it.period == activePeriod }
            .map { RoutineStepUi(it, it.id in doneRoutineIds) }

        DashboardUiState(
            greeting = DateUtils.timeOfDayGreeting(userName),
            formattedDate = DateUtils.formatDisplayDate(today),
            completedHabitsCount = completedHabits,
            totalHabitsCount = totalHabits,
            completedGoalsCount = completedGoals,
            totalGoalsCount = totalGoals,
            goalPercent = goalPct,
            todayMood = todayEntry?.mood,
            focusMinutesToday = sessions.sumOf { it.durationMinutes },
            focusSessionsToday = sessions.size,
            todayHabits = todayHabitItems,
            habit7DayBars = habit7DayBars,
            wordOfTheDay = wotdPair.first,
            isWotdLoading = wotdPair.second,
            affirmation = currentAff,
            isAffirmationLoading = affPair.second,
            isAffirmationStarred = isStarred,
            starredAffirmations = starred,
            activeRoutinePeriod = activePeriod,
            activeRoutineSteps = activeRoutineSteps
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    init {
        loadWordOfTheDay(forceRefresh = false)
        loadAffirmation(forceRefresh = false)
    }

    fun toggleHabitToday(habitId: String) {
        viewModelScope.launch {
            habitDao.toggleCompletion(habitId, DateUtils.todayIso())
        }
    }

    fun toggleRoutineStep(stepId: String) {
        viewModelScope.launch {
            routineDao.toggleCompletion(stepId, DateUtils.todayIso())
        }
    }

    fun logQuickMood(mood: Int) {
        viewModelScope.launch {
            val today = DateUtils.todayIso()
            val existing = journalDao.getAllEntriesOnce().firstOrNull { it.dateIso == today }
            val entry = existing?.copy(
                mood = mood.coerceIn(1, 5),
                updatedAtMillis = System.currentTimeMillis()
            ) ?: JournalEntryEntity(
                id = "journal-${UUID.randomUUID()}",
                dateIso = today,
                mood = mood.coerceIn(1, 5),
                content = "",
                gratitude = ""
            )
            journalDao.upsertEntry(entry)
        }
    }

    fun toggleStarCurrentAffirmation() {
        val aff = uiState.value.affirmation ?: return
        viewModelScope.launch {
            preferencesRepository.toggleStarAffirmation(aff)
        }
    }

    fun removeStarredAffirmation(affirmation: DailyAffirmation) {
        viewModelScope.launch {
            preferencesRepository.toggleStarAffirmation(affirmation)
        }
    }

    fun loadWordOfTheDay(forceRefresh: Boolean) {
        viewModelScope.launch {
            val today = DateUtils.todayIso()
            wotdState.value = wotdState.value.first to true
            if (!forceRefresh) {
                val cached = preferencesRepository.getCachedWordOfTheDay(today)
                if (cached != null) {
                    wotdState.value = cached to false
                    return@launch
                }
            }
            val fetched = quoteService.fetchWordOfTheDay()
            preferencesRepository.cacheWordOfTheDay(today, fetched)
            wotdState.value = fetched to false
        }
    }

    fun loadAffirmation(forceRefresh: Boolean) {
        viewModelScope.launch {
            val today = DateUtils.todayIso()
            affirmationState.value = affirmationState.value.first to true
            if (!forceRefresh) {
                val cached = preferencesRepository.getCachedAffirmation(today)
                if (cached != null) {
                    affirmationState.value = cached to false
                    return@launch
                }
            }
            val fetched = quoteService.fetchDailyAffirmation()
            preferencesRepository.cacheAffirmation(today, fetched)
            affirmationState.value = fetched to false
        }
    }
}
