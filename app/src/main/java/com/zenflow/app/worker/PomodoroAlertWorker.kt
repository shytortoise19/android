package com.zenflow.app.worker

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
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Posts a notification when a Pomodoro focus or break session completes while backgrounded.
 */
@HiltWorker
class PomodoroAlertWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission && android.os.Build.VERSION.SDK_INT >= 33) {
            return Result.success()
        }

        val title = inputData.getString(KEY_TITLE) ?: "Pomodoro Complete"
        val body = inputData.getString(KEY_BODY) ?: "Great work! Time for a mindful break."

        val notification = NotificationCompat.Builder(context, ZenFlowApplication.CHANNEL_POMODORO)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "zenflow_pomodoro_alert"
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"
        private const val NOTIFICATION_ID = 2002
    }
}
