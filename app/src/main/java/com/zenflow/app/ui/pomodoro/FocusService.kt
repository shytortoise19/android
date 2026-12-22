package com.zenflow.app.ui.pomodoro

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.zenflow.app.MainActivity
import com.zenflow.app.ZenFlowApplication
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class FocusService : Service() {
    @Inject lateinit var timer: FocusEngine
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!timer.active) {
            stopSelf()
            return START_NOT_STICKY
        }
        val action = if (timer.running) "Pause" else "Resume"
        if (intent?.action == action) {
            timer.startOrPause()
            return START_STICKY
        }
        val immutable = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(this, 10, Intent(this, MainActivity::class.java), immutable)
        val control = PendingIntent.getService(this, 11, Intent(this, FocusService::class.java).setAction(action), immutable)
        val notification = NotificationCompat.Builder(this, ZenFlowApplication.CHANNEL_POMODORO)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (timer.running) "ZenFlow timer" else "Paused · ${timer.remaining / 60}m ${timer.remaining % 60}s")
            .setWhen(timer.deadline).setShowWhen(timer.running)
            .setUsesChronometer(timer.running).setChronometerCountDown(true)
            .setSilent(true).setOngoing(true).setContentIntent(open)
            .addAction(android.R.drawable.ic_media_play, action, control).build()
        startForeground(7302, notification)
        return START_STICKY
    }
}
