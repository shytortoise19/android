package com.zenflow.app.worker

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.zenflow.app.MainActivity
import com.zenflow.app.ZenFlowApplication
import com.zenflow.app.core.util.dueOn
import com.zenflow.app.core.util.nextAlert
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.entity.HabitEntity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class HabitAlerts @Inject constructor(@ApplicationContext private val context: Context) {
    private val work get() = WorkManager.getInstance(context)

    fun cancel(id: String) {
        work.cancelAllWorkByTag("habit-$id")
        NotificationManagerCompat.from(context).cancel(id, 1)
    }

    fun schedule(habit: HabitEntity, now: ZonedDateTime = ZonedDateTime.now()) {
        val next = habit.nextAlert(now) ?: return
        val tag = "habit-${habit.id}"
        val request = OneTimeWorkRequestBuilder<HabitReminderWorker>()
            .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
            .addTag(tag)
            .setInputData(workDataOf("id" to habit.id, "date" to next.toLocalDate().toString(),
                "time" to habit.reminderTime))
            .build()
        work.enqueueUniqueWork("$tag-$next", ExistingWorkPolicy.KEEP, request)
    }
}

@HiltWorker
class HabitReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val dao: HabitDao,
    private val alerts: HabitAlerts
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.success()
        val habit = dao.getAllHabitsOnce().firstOrNull { it.id == id } ?: return Result.success()
        if (habit.reminderTime == null || habit.reminderTime != inputData.getString("time")) return Result.success()
        val now = ZonedDateTime.now()
        alerts.schedule(habit, now)
        val date = now.toLocalDate()
        if (date.toString() != inputData.getString("date") || !habit.dueOn(date) ||
            dao.isCompletedOnDate(id, date.toString()) != 0) return Result.success()
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, ZenFlowApplication.CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Habit reminder")
            .setContentText("${habit.icon} ${habit.name}")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, 1, notification)
        return Result.success()
    }
}
