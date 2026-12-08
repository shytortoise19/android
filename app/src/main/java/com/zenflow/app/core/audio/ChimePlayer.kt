package com.zenflow.app.core.audio

import android.media.AudioManager
import android.media.ToneGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Plays a gentle two-tone chime when a Pomodoro focus or break phase completes.
 */
@Singleton
class ChimePlayer @Inject constructor() {
    suspend fun playCompletionChime() = withContext(Dispatchers.Default) {
        var generator: ToneGenerator? = null
        try {
            generator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            generator.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
            delay(220)
            generator.startTone(ToneGenerator.TONE_PROP_ACK, 240)
            delay(280)
        } catch (_: Exception) {
            // Audio device may be unavailable on some emulators/muted profiles.
        } finally {
            generator?.release()
        }
    }
}
