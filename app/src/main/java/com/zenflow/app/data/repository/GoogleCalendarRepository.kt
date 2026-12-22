package com.zenflow.app.data.repository

import kotlinx.coroutines.Dispatchers
import javax.inject.Inject
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class GoogleCalendarEvent(
    val id: String,
    val title: String,
    val startTime: String,
    val endTime: String,
    val isAllDay: Boolean,
    val htmlLink: String?
)

class GoogleCalendarRepository @Inject constructor() {

    suspend fun getEvents(accessToken: String, dateIso: String): List<GoogleCalendarEvent> =
        withContext(Dispatchers.IO) {
            val date = LocalDate.parse(dateIso)
            val zone = ZoneId.systemDefault()
            val timeMin = date.atStartOfDay(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            val timeMax = date.plusDays(1).atStartOfDay(zone)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            val url = URL(
                "https://www.googleapis.com/calendar/v3/calendars/primary/events" +
                    "?singleEvents=true&orderBy=startTime&maxResults=100" +
                    "&timeMin=${encode(timeMin)}&timeMax=${encode(timeMax)}"
            )
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
            }

            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    val details = connection.errorStream?.bufferedReader()?.use { it.readText() }
                    throw IOException("Google Calendar request failed ($code). ${details.orEmpty()}")
                }
                val payload = connection.inputStream.bufferedReader().use { it.readText() }
                val items = JSONObject(payload).optJSONArray("items")
                    ?: return@withContext emptyList()

                buildList {
                    for (index in 0 until items.length()) {
                        val event = items.optJSONObject(index) ?: continue
                        if (event.optString("status") == "cancelled") continue
                        val start = event.optJSONObject("start") ?: continue
                        val end = event.optJSONObject("end") ?: continue
                        val isAllDay = start.has("date") && !start.isNull("date")
                        val startValue = start.optString(if (isAllDay) "date" else "dateTime")
                        val endValue = end.optString(if (isAllDay) "date" else "dateTime")
                        if (startValue.isBlank() || endValue.isBlank()) continue
                        add(
                            GoogleCalendarEvent(
                                id = event.optString("id"),
                                title = event.optString("summary").ifBlank { "Untitled event" },
                                startTime = if (isAllDay) "All day" else formatTime(startValue),
                                endTime = if (isAllDay) "" else formatTime(endValue),
                                isAllDay = isAllDay,
                                htmlLink = event.optString("htmlLink").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            } finally {
                connection.disconnect()
            }
        }

    private fun formatTime(value: String): String = runCatching {
        OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    }.recoverCatching {
        LocalDateTime.parse(value).format(DateTimeFormatter.ofPattern("HH:mm"))
    }.getOrDefault(value)

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())
}
