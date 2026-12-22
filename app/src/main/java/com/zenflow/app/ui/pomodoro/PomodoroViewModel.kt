package com.zenflow.app.ui.pomodoro

import android.content.Context
import com.zenflow.app.domain.study.BLOCK_MINUTES
import com.zenflow.app.domain.study.title
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.room.withTransaction
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.*
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.zenflow.app.core.audio.ChimePlayer
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.PomodoroDao
import com.zenflow.app.data.local.dao.StudyDao
import com.zenflow.app.data.local.entity.PomodoroSessionEntity
import com.zenflow.app.data.local.entity.StudySessionEntity
import com.zenflow.app.data.local.entity.StudyTopicEntity
import com.zenflow.app.data.local.preferences.UserPreferencesRepository
import com.zenflow.app.domain.analytics.AnalyticsCalculator
import com.zenflow.app.worker.PomodoroAlertWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject

enum class PomodoroPhase { IDLE, WORK, BREAK }

data class PomodoroUiState(
    val phase: PomodoroPhase = PomodoroPhase.IDLE,
    val isRunning: Boolean = false,
    val totalSessionMinutes: Int = 50,
    val skipBreaks: Boolean = false,
    val breakMinutes: Int = 5,
    val plannedBreaks: Int = 1,
    val currentPeriodIndex: Int = 1,
    val totalPeriods: Int = 2,
    val secondsLeft: Int = 25 * 60,
    val totalPhaseSeconds: Int = 25 * 60,
    val taskLabel: String = "",
    val isStudyTagged: Boolean = false,
    val selectedStudyTopicId: String? = null,
    val studyTopics: List<StudyTopicEntity> = emptyList(),
    val todaySessions: List<PomodoroSessionEntity> = emptyList(),
    val todayTotalMinutes: Int = 0,
    val yesterdayMinutes: Int = 0,
    val dailyGoalMinutes: Int = 60,
    val focusStreakDays: Int = 0
)

@HiltViewModel
class PomodoroViewModel @Inject constructor(val engine: FocusEngine) : ViewModel()

@javax.inject.Singleton
class FocusEngine @Inject constructor(
    private val database: com.zenflow.app.data.local.ZenFlowDatabase,
    private val keys: com.zenflow.app.core.security.KeystoreManager,
    @ApplicationContext private val context: Context,
    private val pomodoroDao: PomodoroDao,
    private val studyDao: StudyDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val chimePlayer: ChimePlayer
) {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences("focus-runtime", Context.MODE_PRIVATE)
    private val service get() = android.content.Intent(context, FocusService::class.java)
    private var finishing = false

    @kotlinx.serialization.Serializable

    private data class FocusSetup(val minutes: Int, val label: String, val tagged: Boolean, val topicId: String?)

    @kotlinx.serialization.Serializable
    private data class TimerRuntime(
        val priorSetup: FocusSetup? = null,
        val session: String = "",
        val endsAt: Long = 0L,
        val phase: PomodoroPhase = PomodoroPhase.IDLE,
        val isRunning: Boolean = false,
        val totalSessionMinutes: Int = 50,
        val skipBreaks: Boolean = false,
        val breakMinutes: Int = 5,
        val currentPeriodIndex: Int = 1,
        val totalPeriods: Int = 1,
        val periodDurationsMinutes: List<Int> = listOf(50),
        val secondsLeft: Int = 50 * 60,
        val totalPhaseSeconds: Int = 50 * 60,
        val taskLabel: String = "",
        val isStudyTagged: Boolean = false,
        val selectedStudyTopicId: String? = null,
        val dailyGoalMinutes: Int = 60
    )

    private val runtime = MutableStateFlow(prefs.getString("state", null)?.let {
        try {
            Json.decodeFromString<TimerRuntime>(keys.decryptPassphrase(it).decodeToString())
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "Couldn’t recover the last timer.", 1).show()
            null
        }
    } ?: TimerRuntime())

    private fun persist() {
        val state = runtime.value
        val editor = prefs.edit()
        if (state.phase == PomodoroPhase.IDLE) editor.remove("state")
        else editor.putString("state", keys.encryptPassphrase(Json.encodeToString(state).toByteArray()))
        if (!editor.commit()) android.widget.Toast.makeText(context, "Timer recovery unavailable. Check storage.", 1).show()
    }

    val active get() = runtime.value.phase != PomodoroPhase.IDLE
    val running get() = runtime.value.isRunning
    val deadline get() = runtime.value.endsAt
    val remaining get() = runtime.value.secondsLeft

    private fun notifyService() {
        runCatching { androidx.core.content.ContextCompat.startForegroundService(context, service) }
            .onFailure {
                android.widget.Toast.makeText(context, "Background timer unavailable. Reopen the app to recover.", 1).show()
            }
    }

    private var tickerJob: Job? = null
    private var targetEndElapsedMs: Long = 0L

    val uiState: StateFlow<PomodoroUiState> = combine(
        runtime,
        pomodoroDao.observeAllSessions(),
        studyDao.observeAllTopics(),
        com.zenflow.app.core.util.localDates
    ) { rt, allSessions, topics, today ->
        val yesterday = DateUtils.yesterdayIso(today)
        val todaySessions = allSessions.filter { it.dateIso == today }
        val yesterdayMins = allSessions.filter { it.dateIso == yesterday }.sumOf { it.durationMinutes }
        val sessionDates = allSessions.filter { it.durationMinutes > 0 }.map { it.dateIso }.toSet()
        val streak = AnalyticsCalculator.calculateCurrentStreak(sessionDates, today)
        val plannedBreaks = computeBreakCount(rt.totalSessionMinutes, rt.skipBreaks)
        val selectedTopicId = rt.selectedStudyTopicId ?: topics.firstOrNull()?.id

        PomodoroUiState(
            phase = rt.phase,
            isRunning = rt.isRunning,
            totalSessionMinutes = rt.totalSessionMinutes,
            skipBreaks = rt.skipBreaks,
            breakMinutes = rt.breakMinutes,
            plannedBreaks = plannedBreaks,
            currentPeriodIndex = rt.currentPeriodIndex,
            totalPeriods = rt.totalPeriods,
            secondsLeft = rt.secondsLeft,
            totalPhaseSeconds = rt.totalPhaseSeconds,
            taskLabel = rt.taskLabel,
            isStudyTagged = rt.isStudyTagged,
            selectedStudyTopicId = selectedTopicId,
            studyTopics = topics,
            todaySessions = todaySessions,
            todayTotalMinutes = todaySessions.sumOf { it.durationMinutes },
            yesterdayMinutes = yesterdayMins,
            dailyGoalMinutes = rt.dailyGoalMinutes,
            focusStreakDays = streak
        )
    }.stateIn(engineScope, SharingStarted.WhileSubscribed(5_000), PomodoroUiState())

    init {
        val saved = runtime.value
        if (saved.isRunning) startTicker(saved.secondsLeft, saved.phase, saved.endsAt)
        engineScope.launch {
            val work = preferencesRepository.pomodoroWorkMinutes.first()
            val brk = preferencesRepository.pomodoroBreakMinutes.first()
            if (runtime.value.phase != PomodoroPhase.IDLE) return@launch
            runtime.value = runtime.value.copy(
                totalSessionMinutes = work,
                breakMinutes = brk,
                secondsLeft = work * 60,
                totalPhaseSeconds = work * 60
            )
        }
    }

    fun adjustSessionMinutes(delta: Int) {
        if (runtime.value.phase != PomodoroPhase.IDLE) return
        val next = (runtime.value.totalSessionMinutes + delta).coerceIn(5, 240)
        runtime.value = runtime.value.copy(
            totalSessionMinutes = next,
            secondsLeft = next * 60,
            totalPhaseSeconds = next * 60
        )
        engineScope.launch {
            preferencesRepository.savePomodoroDurations(next, runtime.value.breakMinutes)
        }
    }

    fun toggleSkipBreaks(skip: Boolean) {
        if (runtime.value.phase != PomodoroPhase.IDLE) return
        runtime.value = runtime.value.copy(skipBreaks = skip)
    }

    fun updateDailyGoalMinutes(minutes: Int) {
        runtime.value = runtime.value.copy(dailyGoalMinutes = minutes.coerceIn(15, 480))
    }

    fun updateTaskLabel(label: String) {
        if (runtime.value.phase == PomodoroPhase.IDLE) {
            runtime.value = runtime.value.copy(taskLabel = label.take(120))
        }
    }

    fun setStudyTagged(tagged: Boolean) {
        if (runtime.value.phase == PomodoroPhase.IDLE) {
            runtime.value = runtime.value.copy(isStudyTagged = tagged)
        }
    }

    fun selectStudyTopic(topicId: String) {
        if (runtime.value.phase == PomodoroPhase.IDLE) {
            runtime.value = runtime.value.copy(selectedStudyTopicId = topicId)
        }
    }

    fun startStudy(topic: StudyTopicEntity, short: Boolean) {
        if (runtime.value.phase != PomodoroPhase.IDLE) return
        val minutes = if (short) 2 else BLOCK_MINUTES
        runtime.value = runtime.value.copy(
            priorSetup = runtime.value.run { FocusSetup(totalSessionMinutes, taskLabel, isStudyTagged, selectedStudyTopicId) },
            totalSessionMinutes = minutes, secondsLeft = minutes * 60,
            totalPhaseSeconds = minutes * 60, taskLabel = topic.title(),
            isStudyTagged = true, selectedStudyTopicId = topic.id
        )
        startOrPause()
    }

    fun startOrPause() {
        if (finishing) return
        val current = runtime.value
        if (current.isRunning) {
            tickerJob?.cancel()
            cancelBackgroundAlert()
            runtime.value = current.copy(isRunning = false, endsAt = 0L)
            persist()
            notifyService()
            return
        }

        if (current.phase == PomodoroPhase.IDLE) {
            val breaks = computeBreakCount(current.totalSessionMinutes, current.skipBreaks)
            val periods = breaks + 1
            val perPeriod = splitMinutesIntoPeriods(current.totalSessionMinutes, periods)
            val firstSecs = perPeriod.first() * 60
            runtime.value = current.copy(
                session = UUID.randomUUID().toString(),
                selectedStudyTopicId = if (current.isStudyTagged) current.selectedStudyTopicId ?: uiState.value.selectedStudyTopicId else null,
                phase = PomodoroPhase.WORK,
                isRunning = true,
                currentPeriodIndex = 1,
                totalPeriods = periods,
                periodDurationsMinutes = perPeriod,
                secondsLeft = firstSecs,
                totalPhaseSeconds = firstSecs
            )
            startTicker(firstSecs, PomodoroPhase.WORK)
        } else {
            runtime.value = current.copy(isRunning = true)
            startTicker(current.secondsLeft, current.phase)
        }
    }

    fun reset() {
        if (!finishing) finishSession()
    }

    private fun finishSession() {
        tickerJob?.cancel()
        cancelBackgroundAlert()
        val current = runtime.value
        val setup = current.priorSetup
        val minutes = setup?.minutes ?: current.totalSessionMinutes
        val resetSecs = minutes * 60
        runtime.value = current.copy(
            priorSetup = null,
            totalSessionMinutes = minutes,
            taskLabel = setup?.label ?: current.taskLabel,
            isStudyTagged = setup?.tagged ?: current.isStudyTagged,
            selectedStudyTopicId = if (setup != null) setup.topicId else current.selectedStudyTopicId,
            phase = PomodoroPhase.IDLE,
            isRunning = false,
            currentPeriodIndex = 1,
            totalPeriods = 1,
            secondsLeft = resetSecs,
            totalPhaseSeconds = resetSecs
        )
        persist()
        context.stopService(service)
    }

    private fun startTicker(initialSecondsLeft: Int, activePhase: PomodoroPhase, end: Long = System.currentTimeMillis() + initialSecondsLeft * 1000L) {
        tickerJob?.cancel()
        val left = com.zenflow.app.core.util.remainingMillis(end, System.currentTimeMillis(), initialSecondsLeft)
        targetEndElapsedMs = SystemClock.elapsedRealtime() + left
        runtime.value = runtime.value.copy(endsAt = end, secondsLeft = ((left + 999) / 1000).toInt())
        persist()
        notifyService()
        if (left > 0) scheduleBackgroundAlert(runtime.value.secondsLeft, activePhase)

        tickerJob = engineScope.launch {
            yield()
            while (true) {
                val remainingMs = targetEndElapsedMs - SystemClock.elapsedRealtime()
                if (remainingMs <= 0L) {
                    finishing = true
                    try {
                        onPhaseCompleted(activePhase)
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(context, "Could not save focus. Retrying…", 1).show()
                        delay(5000)
                    } finally { finishing = false }
                    continue
                }
                val secs = ((remainingMs + 999L) / 1_000L).toInt()
                if (runtime.value.secondsLeft != secs) {
                    runtime.value = runtime.value.copy(secondsLeft = secs)
                }
                delay(250L)
            }
        }
    }

    private suspend fun onPhaseCompleted(completedPhase: PomodoroPhase) {
        if (System.currentTimeMillis() - deadline < 10000) chimePlayer.playCompletionChime()
        val current = runtime.value
        if (completedPhase == PomodoroPhase.WORK) {
            val completedAt = java.time.Instant.ofEpochMilli(current.endsAt).atZone(java.time.ZoneId.systemDefault())
            val today = completedAt.toLocalDate().toString()
            val nowLabel = completedAt.format(DateTimeFormatter.ofPattern("hh:mm a", Locale.US))
            val completedMins = current.periodDurationsMinutes
                .getOrElse(current.currentPeriodIndex - 1) { current.totalSessionMinutes }
            val periodId = "${current.session}-${current.currentPeriodIndex}"
            database.withTransaction {
                val topicId = current.selectedStudyTopicId?.takeIf { studyDao.getTopicByIdOnce(it) != null }
                pomodoroDao.insertSession(
                    PomodoroSessionEntity(
                        id = "pom-$periodId",
                        dateIso = today,
                        durationMinutes = completedMins,
                        label = current.taskLabel.trim().ifEmpty { "Focus session" },
                        completedAtLabel = nowLabel,
                        completedAtMillis = current.endsAt,
                        isStudyTagged = current.isStudyTagged && topicId != null,
                        studyTopicId = topicId
                    )
                )

                if (current.isStudyTagged && topicId != null) {
                    val startTimeLabel = completedAt
                        .minusMinutes(completedMins.toLong())
                        .format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
                    studyDao.saveSessionAndUpdateTopic(
                        StudySessionEntity(
                            id = "ss_$periodId",
                            topicId = topicId,
                            dateIso = today,
                            startTime = startTimeLabel,
                            durationMinutes = completedMins,
                            summary = current.taskLabel.trim().ifEmpty { "Focus session" },
                            notes = "Logged automatically from Focus Session"
                        )
                    )
                }

            }

            if (current.currentPeriodIndex < current.totalPeriods) {
                val breakSecs = current.breakMinutes * 60
                runtime.value = current.copy(
                    phase = PomodoroPhase.BREAK,
                    isRunning = true,
                    secondsLeft = breakSecs,
                    totalPhaseSeconds = breakSecs
                )
                startTicker(breakSecs, PomodoroPhase.BREAK, current.endsAt + breakSecs * 1000L)
            } else {
                finishSession()
            }
        } else {
            val nextPeriod = current.currentPeriodIndex + 1
            val nextMins = current.periodDurationsMinutes.getOrElse(nextPeriod - 1) { 25 }
            val workSecs = nextMins * 60
            runtime.value = current.copy(
                phase = PomodoroPhase.WORK,
                isRunning = true,
                currentPeriodIndex = nextPeriod,
                secondsLeft = workSecs,
                totalPhaseSeconds = workSecs
            )
            startTicker(workSecs, PomodoroPhase.WORK, current.endsAt + workSecs * 1000L)
        }
    }

    private fun computeBreakCount(totalMinutes: Int, skipBreaks: Boolean): Int {
        if (skipBreaks || totalMinutes <= 30) return 0
        return ((totalMinutes - 1) / 30).coerceAtLeast(1)
    }

    private fun splitMinutesIntoPeriods(totalMinutes: Int, periods: Int): List<Int> {
        if (periods <= 1) return listOf(totalMinutes)
        val base = totalMinutes / periods
        val rem = totalMinutes % periods
        return (0 until periods).map { idx -> if (idx < rem) base + 1 else base }
    }

    private fun scheduleBackgroundAlert(delaySeconds: Int, phase: PomodoroPhase) {
        val title = if (phase == PomodoroPhase.WORK) "Focus Period Complete" else "Break Complete"
        val body = if (phase == PomodoroPhase.WORK) {
            "Great work! Time to recharge."
        } else {
            "Ready for your next focus period."
        }
        val request = OneTimeWorkRequestBuilder<PomodoroAlertWorker>()
            .setInitialDelay(delaySeconds.toLong(), TimeUnit.SECONDS)
            .setInputData(
                workDataOf(
                    PomodoroAlertWorker.KEY_TITLE to title,
                    PomodoroAlertWorker.KEY_BODY to body
                )
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            PomodoroAlertWorker.WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun cancelBackgroundAlert() {
        WorkManager.getInstance(context).cancelUniqueWork(PomodoroAlertWorker.WORK_NAME)
    }

}
