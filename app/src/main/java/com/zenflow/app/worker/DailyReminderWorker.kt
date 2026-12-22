package com.zenflow.app.worker

import com.zenflow.app.core.util.dueOn
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.zenflow.app.ZenFlowApplication
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.data.local.dao.GoalDao
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.preferences.UserPreferencesRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * Periodic WorkManager job that checks daily habit & goal progress and posts
 * a gentle wellness reminder if the user has pending items and reminders enabled.
 */
@HiltWorker
class DailyReminderWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val preferencesRepository: UserPreferencesRepository,
    private val habitDao: HabitDao,
    private val studyDao: com.zenflow.app.data.local.dao.StudyDao,
    private val goalDao: GoalDao
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = preferencesRepository.securitySettings.first()
        if (!settings.remindersEnabled) return Result.success()

        val hasNotificationPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasNotificationPermission && android.os.Build.VERSION.SDK_INT >= 33) {
            return Result.success()
        }

        val today = DateUtils.todayIso()
        val habits = habitDao.getAllHabitsOnce().filter { it.dueOn(java.time.LocalDate.parse(today)) }
        val completedHabitIds = habitDao.getAllCompletionsOnce()
            .filter { it.dateIso == today }
            .map { it.habitId }
            .toSet()
        val pendingHabits = habits.count { it.id !in completedHabitIds }
        val pendingGoals = goalDao.getAllGoalsOnce().count { it.dateIso == today && !it.completed }

        val day = java.time.LocalDate.parse(today)
        val log = com.zenflow.app.domain.study.StudyLog(
            topics = studyDao.getAllTopicsOnce(), sessions = studyDao.getAllSessionsOnce()
        )
        val revisions = log.revisions(day)
        val sunday = day.dayOfWeek == java.time.DayOfWeek.SUNDAY &&
            studyDao.recordsOnce().none { it.id == "review-${day.minusDays(6)}" }
        val reminders = buildList {
            if (revisions.isNotEmpty()) add("Review ${revisions.first().topic.topic}" +
                if (revisions.size > 1) " and ${revisions.size - 1} more" else "")
            if (sunday) add("Take 5 minutes for your weekly review")
            if (pendingHabits > 0 || pendingGoals > 0) add("$pendingHabits habits and $pendingGoals goals left")
        }
        if (reminders.isEmpty()) return Result.success()
        val message = reminders.joinToString(" · ")
        val open = android.app.PendingIntent.getActivity(context, 0,
            android.content.Intent(context, com.zenflow.app.MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)

        val notification = NotificationCompat.Builder(context, ZenFlowApplication.CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("ZenFlow Daily Check-in")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "zenflow_daily_reminder"
        private const val NOTIFICATION_ID = 1001
    }
}
