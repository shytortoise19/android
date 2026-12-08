package com.zenflow.app.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class WordOfTheDay(
    val word: String,
    val phonetic: String = "",
    val partOfSpeech: String = "",
    val definition: String,
    val example: String = ""
)

@Serializable
data class DailyAffirmation(
    val text: String,
    val author: String = ""
)

/**
 * Fetches daily Word of the Day and Daily Affirmation from public APIs with offline fallbacks.
 */
@Singleton
class DailyQuoteService @Inject constructor() {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchWordOfTheDay(): WordOfTheDay = withContext(Dispatchers.IO) {
        repeat(4) {
            try {
                val randomWordBody = httpGet("https://random-word-api.herokuapp.com/word")
                val candidate = json.parseToJsonElement(randomWordBody)
                    .jsonArray.firstOrNull()?.jsonPrimitive?.content ?: return@repeat
                val dictBody = httpGet("https://api.dictionaryapi.dev/api/v2/entries/en/$candidate")
                val entry = json.parseToJsonElement(dictBody).jsonArray.firstOrNull()?.jsonObject
                    ?: return@repeat
                val word = entry["word"]?.jsonPrimitive?.content ?: candidate
                val phonetic = entry["phonetic"]?.jsonPrimitive?.content.orEmpty()
                val meaning = entry["meanings"]?.jsonArray?.firstOrNull()?.jsonObject
                val partOfSpeech = meaning?.get("partOfSpeech")?.jsonPrimitive?.content.orEmpty()
                val defObj = meaning?.get("definitions")?.jsonArray?.firstOrNull()?.jsonObject
                val definition = defObj?.get("definition")?.jsonPrimitive?.content.orEmpty()
                val example = defObj?.get("example")?.jsonPrimitive?.content.orEmpty()
                if (definition.isNotBlank()) {
                    return@withContext WordOfTheDay(
                        word = word,
                        phonetic = phonetic,
                        partOfSpeech = partOfSpeech,
                        definition = definition,
                        example = example
                    )
                }
            } catch (_: Exception) {
                // Retry next random word or fall back offline.
            }
        }
        FALLBACK_WORD
    }

    suspend fun fetchDailyAffirmation(): DailyAffirmation = withContext(Dispatchers.IO) {
        try {
            val body = httpGet("https://dummyjson.com/quotes/random")
            val obj = json.parseToJsonElement(body).jsonObject
            val quote = obj["quote"]?.jsonPrimitive?.content.orEmpty()
            val author = obj["author"]?.jsonPrimitive?.content.orEmpty()
            if (quote.isNotBlank()) {
                return@withContext DailyAffirmation(text = quote, author = author)
            }
        } catch (_: Exception) {
            // Fall through to secondary source.
        }

        try {
            val body = httpGet("https://api.adviceslip.com/advice")
            val slip = json.parseToJsonElement(body).jsonObject["slip"]?.jsonObject
            val advice = slip?.get("advice")?.jsonPrimitive?.content.orEmpty()
            if (advice.isNotBlank()) {
                return@withContext DailyAffirmation(text = advice, author = "")
            }
        } catch (_: Exception) {
            // Fall back offline.
        }

        FALLBACK_AFFIRMATION
    }

    private fun httpGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 5_000
        }
        return try {
            if (connection.responseCode !in 200..299) {
                error("HTTP ${connection.responseCode}")
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private val FALLBACK_WORD = WordOfTheDay(
            word = "equanimity",
            phonetic = "/ˌɛkwəˈnɪmɪti/",
            partOfSpeech = "noun",
            definition = "Mental calmness, composure, and evenness of temper, especially in a difficult situation.",
            example = "She accepted both praise and criticism with quiet equanimity."
        )
        private val FALLBACK_AFFIRMATION = DailyAffirmation(
            text = "Small, consistent steps taken calmly each day build lasting momentum.",
            author = "ZenFlow"
        )
    }
}
