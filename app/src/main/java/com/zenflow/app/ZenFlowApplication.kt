package com.zenflow.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.zenflow.app.data.local.ZenFlowDatabaseFactory
import com.zenflow.app.worker.DailyReminderWorker
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class ZenFlowApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var databaseFactory: ZenFlowDatabaseFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        databaseFactory.warmUp()
        createNotificationChannels()
        scheduleDailyReminder()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Daily Wellness Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Gentle daily reminders for habits, goals, and mindful journaling."
        }
        val focusChannel = NotificationChannel(
            CHANNEL_POMODORO,
            "Focus Timer Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifications when a Pomodoro focus or break session completes."
        }
        manager.createNotificationChannels(listOf(reminderChannel, focusChannel))
    }

    private fun scheduleDailyReminder() {
        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(
            24, TimeUnit.HOURS
        ).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            DailyReminderWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val CHANNEL_REMINDERS = "zenflow_reminders"
        const val CHANNEL_POMODORO = "zenflow_pomodoro"
    }
}
