package com.freelauncher.app.data.service

import com.freelauncher.app.data.models.AppCategoryInfo
import com.freelauncher.app.data.models.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale

data class AiCategorizationResult(
    val assignments: Map<String, String>,
    val categorizedCount: Int,
    val errorMessage: String? = null
)

/**
 * Lightweight, zero-bloat literary greeting bank + optional Gemini REST API client
 * for daily AI literary phrases and smart app categorization.
 */
object GeminiService {

    private val LITERARY_BANK = listOf(
        "Sonder — the realization that every passerby lives a life as vivid as your own.",
        "“What we plant in the soil of contemplation, we shall reap in the harvest of action.” — Meister Eckhart",
        "Apricity — the warmth of the sun in winter.",
        "“And once the storm is over, you won't remember how you made it through.” — Haruki Murakami",
        "Vellichor — the strange wistfulness of used bookstores.",
        "“Tell me, what is it you plan to do with your one wild and precious life?” — Mary Oliver",
        "Komorebi — sunlight filtering softly through leaves.",
        "“The soul becomes dyed with the color of its thoughts.” — Marcus Aurelius",
        "Petrichor — the earthy scent after a warm rain.",
        "“You are not a drop in the ocean. You are the entire ocean in a drop.” — Rumi",
        "Eudaimonia — quiet flourishing through purposeful living.",
        "“I have always imagined that Paradise will be a kind of library.” — Jorge Luis Borges",
        "“Which mountain is too high for the seeker whose heart is awake?” — Laxmi Prasad Devkota",
        "Hiraeth — a gentle longing for a home you carry within.",
        "“One cannot think well, love well, sleep well, if one has not dined well.” — Virginia Woolf",
        "“We suffer more often in imagination than in reality.” — Seneca",
        "“Faith is the bird that feels the light when the dawn is still dark.” — Rabindranath Tagore",
        "“Out beyond ideas of wrongdoing and rightdoing, there is a field.” — Rumi"
    )

    fun getOfflineLiteraryGreeting(calendar: Calendar = Calendar.getInstance()): String {
        val dayIndex = calendar.get(Calendar.DAY_OF_YEAR) + (calendar.get(Calendar.HOUR_OF_DAY) / 6)
        return LITERARY_BANK[dayIndex % LITERARY_BANK.size]
    }

    suspend fun verifyApiKey(apiKey: String): Boolean = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) return@withContext false
        if (trimmed.startsWith("gsk_")) {
            return@withContext try {
                val conn = (URL("https://api.groq.com/openai/v1/models").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("Authorization", "Bearer $trimmed")
                }
                val ok = conn.responseCode in 200..299
                conn.disconnect()
                ok
            } catch (_: Exception) {
                false
            }
        }
        discoverGenerateContentModels(trimmed).isNotEmpty()
    }

    /**
     * Dynamically queries /v1beta/models?key=... and returns the exact models
     * enabled for generateContent on this API key (preferring fast flash models).
     */
    private fun discoverGenerateContentModels(apiKey: String): List<String> {
        return try {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models?key=${apiKey.trim()}"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return emptyList()
            }
            val resp = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(resp).optJSONArray("models") ?: return emptyList()
            val discovered = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").removePrefix("models/")
                val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                var supportsGenerate = false
                for (m in 0 until methods.length()) {
                    if (methods.optString(m) == "generateContent") {
                        supportsGenerate = true
                        break
                    }
                }
                if (supportsGenerate && name.contains("gemini", ignoreCase = true) && !name.contains("embedding")) {
                    discovered.add(name)
                }
            }
            // Prefer latest flash models first
            discovered.sortedBy { name ->
                when {
                    name.contains("2.5-flash") && !name.contains("preview") -> 0
                    name.contains("2.5-flash") -> 1
                    name.contains("2.0-flash-lite") -> 2
                    name.contains("2.0-flash") -> 3
                    name.contains("flash-latest") -> 4
                    name.contains("flash") -> 5
                    else -> 10
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun shouldRefreshGeminiGreeting(
        lastUpdatedMs: Long,
        nowMs: Long,
        intervalMinutes: Int,
        cachedGreeting: String,
        force: Boolean
    ): Boolean {
        if (force) return true
        val trimmed = cachedGreeting.trim()
        if (trimmed.isBlank() || trimmed.startsWith("AI Error:")) return true
        if (lastUpdatedMs <= 0L) return true
        val thresholdMs = intervalMinutes.coerceAtLeast(15).toLong() * 60_000L
        return (nowMs - lastUpdatedMs) >= thresholdMs
    }

    data class GreetingFetchResult(
        val text: String,
        val isFromApi: Boolean
    )

    private val curatedLiteraryFallbacks = listOf(
        "Petrichor — the earthy scent after rain falls on warm soil.",
        "Sonder — the realization that every passerby lives a vivid, complex life.",
        "Vellichor — the wistful atmosphere of secondhand bookshops.",
        "Komorebi — sunlight filtering through the leaves of trees.",
        "Hiraeth — a deep homesickness for a home you cannot return to.",
        "Ephemeral — lasting for only a very short, fleeting time.",
        "Liminal — occupying a threshold between what was and what is next.",
        "Numinous — having a strong spiritual quality; suggesting the presence of divinity.",
        "Halcyon — denoting a period of time in the past that was idyllically happy and peaceful.",
        "Solstice — a quiet turning point of light and season.",
        "Saudade — a tender, nostalgic longing for someone or something distant.",
        "Mellifluous — sweet or musical; pleasant to hear.",
        "Ineffable — too great or extreme to be expressed or described in words.",
        "Serendipity — the occurrence of finding valuable things by pleasant chance.",
        "Fernweh — an ache for distant places you have never visited.",
        "Chiaroscuro — the interplay of light and shadow.",
        "\"We are all in the gutter, but some of us are looking at the stars.\" — Oscar Wilde",
        "\"In the midst of winter, I found there was, within me, an invincible summer.\" — Albert Camus",
        "\"Not all those who wander are lost.\" — J.R.R. Tolkien",
        "\"To live is the rarest thing in the world. Most people exist, that is all.\" — Oscar Wilde",
        "\"Beware; for I am fearless, and therefore powerful.\" — Mary Shelley",
        "\"Time is the longest distance between two places.\" — Tennessee Williams",
        "\"The unexamined life is not worth living.\" — Socrates",
        "\"Simplicity is the ultimate sophistication.\" — Leonardo da Vinci",
        "\"Do not go gentle into that good night.\" — Dylan Thomas",
        "\"I took the one less traveled by, and that has made all the difference.\" — Robert Frost",
        "\"We are such stuff as dreams are made on.\" — William Shakespeare",
        "\"A room without books is like a body without a soul.\" — Marcus Tullius Cicero"
    )

    private fun isLowQualityGreeting(candidate: String, recentHistory: List<String>): Boolean {
        val norm = candidate.trim().lowercase(java.util.Locale.ROOT)
        if (norm.length < 12) return true
        val bannedPrefixes = listOf(
            "hello world", "good morning", "good afternoon", "good evening",
            "good night", "hello,", "hello!", "hi there", "welcome back",
            "\"hello", "\"good morning", "\"good afternoon", "\"good evening"
        )
        if (bannedPrefixes.any { norm.startsWith(it) }) return true
        if (norm.contains("hello world")) return true
        val normHistory = recentHistory.map { it.trim().lowercase(java.util.Locale.ROOT) }
        if (normHistory.any { it == norm }) return true
        val leadWord = norm.substringBefore("—").substringBefore("-").trim()
        if (leadWord.length in 3..22 && !leadWord.contains(" ")) {
            if (normHistory.any { h ->
                val hLead = h.substringBefore("—").substringBefore("-").trim()
                hLead == leadWord
            }) return true
        }
        return false
    }

    suspend fun fetchGeminiLiteraryGreeting(
        apiKey: String,
        previousGreeting: String = "",
        recentHistory: List<String> = emptyList(),
        calendar: Calendar = Calendar.getInstance()
    ): GreetingFetchResult? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext null
        val allRecent = (recentHistory + previousGreeting)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .takeLast(60)
        val eras = listOf("ancient philosophy", "19th-century literature", "20th-century poetry", "classical Japanese/Persian/Sanskrit/European prose", "astronomy & naturalism", "rare etymology")
        val eraHint = eras[kotlin.random.Random.nextInt(eras.size)]
        val themes = listOf(
            "one genuine, uncommon English or world dictionary word (related to $eraHint) with its accurate concise definition formatted strictly as 'Word — brief meaning'",
            "one authentic, famous, verified literary quote from $eraHint formatted strictly as '\"Exact Quote\" — Author Name'"
        )
        val themeIdx = kotlin.random.Random.nextInt(themes.size)
        val avoidClause = if (allRecent.isNotEmpty()) {
            " NEVER repeat or reuse any word or quote from this recent list: ${allRecent.joinToString(" | ")}."
        } else {
            ""
        }
        val seedNonce = kotlin.random.Random.nextInt(1000, 9999)
        val prompt = "[Seed #$seedNonce] Return ${themes[themeIdx]} (max 18 words). STRICT RULES: NEVER output casual greetings like 'Hello world', 'Good morning', or fake quotes attributed to authors. ONLY return a real verified literary quote or a real uncommon dictionary word with its meaning.$avoidClause Output ONLY the single line, no markdown, no bullets."
        val raw = callGeminiText(apiKey, prompt)
            ?.lineSequence()
            ?.firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.removePrefix("*")
            ?.removePrefix("-")
            ?.trim()
        if (!raw.isNullOrBlank() && !raw.startsWith("AI Error:") && !isLowQualityGreeting(raw, allRecent)) {
            return@withContext GreetingFetchResult(text = raw, isFromApi = true)
        }
        val freshFallback = curatedLiteraryFallbacks.shuffled().firstOrNull { !isLowQualityGreeting(it, allRecent) }
            ?: curatedLiteraryFallbacks.random()
        GreetingFetchResult(text = freshFallback, isFromApi = false)
    }

    /**
     * Uses Gemini to classify installed apps into the user's configured categories in batches of 70.
     */
    suspend fun categorizeAppsWithGemini(
        apiKey: String,
        apps: List<AppItem>,
        categories: List<AppCategoryInfo>
    ): AiCategorizationResult = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            return@withContext AiCategorizationResult(emptyMap(), 0, "Gemini API key is empty.")
        }
        if (apps.isEmpty()) {
            return@withContext AiCategorizationResult(emptyMap(), 0, "No apps available to categorize.")
        }
        if (categories.isEmpty()) {
            return@withContext AiCategorizationResult(emptyMap(), 0, "No categories available.")
        }

        val activeCategories = categories.filter { !it.isHidden }.ifEmpty { categories }
        val categoryListing = activeCategories.joinToString("\n") { "- ${it.id} (${it.title})" }
        val merged = linkedMapOf<String, String>()
        var lastError: String? = null

        val batches = apps.chunked(70)
        for (batch in batches) {
            val appListing = batch.joinToString("\n") { "${it.packageName}|${it.label}" }
            val prompt = """
                You are an Android app organization engine. Assign every Android app below to the single best category ID from the allowed list.
                Recognize regional/South Asian/Nepali apps accurately (e.g. eSewa/Khalti/IME Pay/ConnectIPS/banking -> FINANCE, Pathao/inDrive/Maps -> TRAVEL, Daraz/SastoDeal -> SHOPPING, Hamro Patro -> UTILITIES or NEWS, games -> GAMES).

                Allowed Categories (use the exact ID before the parenthesis):
                $categoryListing

                Apps (format: packageName|App Label):
                $appListing

                Respond ONLY with a single raw valid JSON object mapping each packageName string to its exact category ID string, with NO markdown fences and NO extra text:
                {"com.example.app":"TOOLS"}
            """.trimIndent()

            val raw = callGeminiText(trimmedKey, prompt)
            if (raw.isNullOrBlank()) {
                lastError = "No response from Gemini API. Check your internet connection."
                continue
            }
            if (raw.startsWith("AI Error:")) {
                lastError = raw
                continue
            }

            val parsed = parseCategorizationJson(raw, categories)
            if (parsed.isEmpty()) {
                lastError = "Gemini returned an unexpected format."
            } else {
                merged.putAll(parsed)
            }
        }

        AiCategorizationResult(
            assignments = merged,
            categorizedCount = merged.size,
            errorMessage = if (merged.isEmpty()) (lastError ?: "Could not categorize apps.") else null
        )
    }

    /**
     * Parses a raw JSON (or fenced JSON) response from Gemini mapping packageName -> category ID or title.
     * Uses pure Kotlin string scanning so it works reliably on both Android runtime and pure JVM unit tests.
     */
    fun parseCategorizationJson(raw: String, categories: List<AppCategoryInfo>): Map<String, String> {
        if (raw.isBlank() || categories.isEmpty()) return emptyMap()
        val idLookup = mutableMapOf<String, String>()
        categories.forEach { cat ->
            idLookup[cat.id.lowercase(Locale.ROOT)] = cat.id
            idLookup[cat.title.lowercase(Locale.ROOT)] = cat.id
        }

        val cleaned = raw
            .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
            .replace("```", "")
            .trim()
        val startIdx = cleaned.indexOf('{')
        val endIdx = cleaned.lastIndexOf('}')
        if (startIdx == -1 || endIdx <= startIdx) return emptyMap()
        val jsonSlice = cleaned.substring(startIdx, endIdx + 1)

        val pairRegex = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        val result = linkedMapOf<String, String>()
        for (match in pairRegex.findAll(jsonSlice)) {
            val pkg = match.groupValues[1]
                .replace("\\\"", "\"")
                .replace("\\/", "/")
                .replace("\\\\", "\\")
                .trim()
            val rawCat = match.groupValues[2]
                .replace("\\\"", "\"")
                .replace("\\/", "/")
                .replace("\\\\", "\\")
                .trim()
            if (pkg.isBlank() || rawCat.isBlank()) continue
            val resolvedId = idLookup[rawCat.lowercase(Locale.ROOT)]
            if (resolvedId != null) {
                result[pkg] = resolvedId
            }
        }
        return result
    }

    internal fun callGeminiText(apiKey: String, prompt: String): String? {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.startsWith("gsk_")) {
            return callGroqText(trimmedKey, prompt)
        }

        val discovered = discoverGenerateContentModels(trimmedKey)
        val fallback = listOf("gemini-2.5-flash", "gemini-2.0-flash", "gemini-2.0-flash-lite", "gemini-flash-latest")
        val models = (discovered + fallback).distinct().take(6)

        val payload = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
        }.toString()

        var lastError: String? = null
        for (model in models) {
            try {
                val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$trimmedKey"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 15000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }

                val code = conn.responseCode
                if (code in 200..299) {
                    val resp = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    val root = JSONObject(resp)
                    val text = root.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text")
                    if (!text.isNullOrBlank()) return text
                } else {
                    val err = try { conn.errorStream?.bufferedReader()?.use { it.readText() } } catch (_: Exception) { null }
                    lastError = "HTTP $code ($model): ${err?.take(80) ?: "error"}"
                    conn.disconnect()
                }
            } catch (e: Exception) {
                lastError = e.message
            }
        }
        return lastError?.let { "AI Error: $it" }
    }

    private fun callGroqText(apiKey: String, prompt: String): String? {
        return try {
            val conn = (URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val payload = JSONObject().apply {
                put("model", "llama-3.3-70b-versatile")
                put("messages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", prompt)
                    })
                })
            }.toString()
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
            val code = conn.responseCode
            if (code in 200..299) {
                val resp = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                JSONObject(resp)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
            } else {
                conn.disconnect()
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
