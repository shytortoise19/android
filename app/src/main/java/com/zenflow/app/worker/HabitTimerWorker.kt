package com.zenflow.app.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.*
import com.zenflow.app.core.audio.ChimePlayer
import com.zenflow.app.data.local.dao.HabitDao
import com.zenflow.app.data.local.entity.HabitTimer
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class HabitTimerAlarm @Inject constructor(@ApplicationContext private val context: Context) {
    fun schedule(row: HabitTimer) {
        val worker = OneTimeWorkRequestBuilder<HabitTimerWorker>()
            .setInitialDelay((row.endsAt - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("habit" to row.habitId))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("habit-timer-${row.habitId}", ExistingWorkPolicy.REPLACE, worker)
    }
}

@HiltWorker
class HabitTimerWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val dao: HabitDao,
    private val chime: ChimePlayer
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString("habit") ?: return Result.failure()
        val row = dao.timer(id) ?: return Result.success()
        val now = System.currentTimeMillis()
        if (dao.finishTimer(id, now) && now - row.endsAt < 60000) chime.playCompletionChime()
        return Result.success()
    }
}
