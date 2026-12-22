package com.zenflow.app.ui.planner

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.zenflow.app.ui.theme.ZenCard

@Composable
internal fun CalendarSection(
    state: DailyPlannerUiState,
    sync: (String) -> Unit,
    clear: () -> Unit
) {
    val context = LocalContext.current
    val client = remember(context) { Identity.getAuthorizationClient(context) }
    var pending by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun accept(token: String?) {
        pending = false
        failed = token.isNullOrBlank()
        if (!token.isNullOrBlank()) sync(token)
    }
    val consent = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        pending = false
        if (result.resultCode == Activity.RESULT_OK) {
            accept(runCatching { client.getAuthorizationResultFromIntent(result.data).accessToken }.getOrNull())
        }
    }

    ZenCard(modifier = Modifier.fillMaxWidth()) {
        Text("Google Calendar")
        Text("View today’s events from your primary calendar. Read only.")
        TextButton(
            enabled = !pending && !state.calendarSyncing,
            onClick = {
                failed = false
                pending = true
                val request = AuthorizationRequest.builder()
                    .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/calendar.events.readonly")))
                    .build()
                client.authorize(request).addOnSuccessListener { result ->
                    val resolution = result.pendingIntent
                    if (result.hasResolution() && resolution != null) {
                        runCatching { consent.launch(IntentSenderRequest.Builder(resolution).build()) }
                            .onFailure { accept(null) }
                    } else {
                        accept(result.accessToken)
                    }
                }.addOnFailureListener { accept(null) }
            }
        ) {
            Text(when {
                pending || state.calendarSyncing -> "Loading…"
                state.calendarConnected -> "Refresh events"
                else -> "Connect Google Calendar"
            })
        }
        if (failed || state.calendarError != null) {
            Text("Couldn’t load events. Check your connection and calendar access.")
        }
        if (state.calendarConnected) {
            if (state.calendarEvents.isEmpty()) Text("No events today")
            state.calendarEvents.forEach { event ->
                val time = if (event.isAllDay) "All day" else "${event.startTime} – ${event.endTime}"
                Text("$time  ${event.title}")
            }
            TextButton(onClick = clear, enabled = !pending && !state.calendarSyncing) {
                Text("Hide events")
            }
        }
    }
}
