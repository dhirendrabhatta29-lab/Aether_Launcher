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

data class AiWidgetSpec(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val badge: String = "AI",
    val items: List<String> = emptyList(),
    val footer: String = "",
    val pinnedToHome: Boolean = false,
    val widgetType: String = "auto", // "auto", "checklist", "counter", "timer", "habit_grid", "quote", "quick_links"
    val targetCount: Int = 8,
    val timerMinutes: Int = 25,
    val accentHex: String = "",
    val actionUrl: String = ""
)

/**
 * Lightweight, zero-bloat literary greeting bank + optional Gemini REST API client
 * for daily AI literary phrases and native Compose AI Widget creation.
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

    private val curatedLiteraryFallbacks = listOf(
        "Petrichor — the earthy scent after rain falls on warm soil.",
        "Sonder — the realization that every passerby lives a vivid, complex life.",
        "Vellichor — the wistful atmosphere of secondhand bookshops.",
        "Apricity — the warmth of the sun in winter.",
        "Komorebi — sunlight filtering through the leaves of trees.",
        "Hiraeth — a deep homesickness for a home you cannot return to.",
        "Ephemeral — lasting for only a very short, fleeting time.",
        "Liminal — occupying a threshold between what was and what is next.",
        "\"We are all in the gutter, but some of us are looking at the stars.\" — Oscar Wilde",
        "\"In the midst of winter, I found there was, within me, an invincible summer.\" — Albert Camus",
        "\"Not all those who wander are lost.\" — J.R.R. Tolkien",
        "\"To live is the rarest thing in the world. Most people exist, that is all.\" — Oscar Wilde",
        "\"Beware; for I am fearless, and therefore powerful.\" — Mary Shelley",
        "\"Time is the longest distance between two places.\" — Tennessee Williams",
        "\"The unexamined life is not worth living.\" — Socrates",
        "\"Simplicity is the ultimate sophistication.\" — Leonardo da Vinci"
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
        // Also reject if the leading word (for "Word — meaning") was already shown recently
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
    ): String? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext null
        val allRecent = (recentHistory + previousGreeting).map { it.trim() }.filter { it.isNotBlank() }.distinct().takeLast(20)
        val themes = listOf(
            "one genuine, uncommon English dictionary word (not petrichor/sonder/serendipity if listed below) with its accurate concise definition formatted strictly as 'Word — brief meaning'",
            "one authentic, famous, verified literary quote from a real classical or modern author/philosopher formatted strictly as '\"Exact Quote\" — Author Name'"
        )
        val themeIdx = (kotlin.random.Random.nextInt(themes.size))
        val avoidClause = if (allRecent.isNotEmpty()) {
            " NEVER repeat or reuse any word or quote from this recent list: ${allRecent.joinToString(" | ")}."
        } else {
            ""
        }
        val prompt = "Return ${themes[themeIdx]} (max 18 words). STRICT RULES: NEVER output casual greetings like 'Hello world', 'Good morning', or fake quotes attributed to authors. ONLY return a real verified literary quote or a real uncommon dictionary word with its meaning.$avoidClause Output ONLY the single line, no markdown, no bullets."
        val raw = callGeminiText(apiKey, prompt)
            ?.lineSequence()
            ?.firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.removePrefix("*")
            ?.removePrefix("-")
            ?.trim()
        if (!raw.isNullOrBlank() && !raw.startsWith("AI Error:") && !isLowQualityGreeting(raw, allRecent)) {
            return@withContext raw
        }
        // Fallback to a non-repeating verified literary quote or rare word
        val freshFallback = curatedLiteraryFallbacks.firstOrNull { !isLowQualityGreeting(it, allRecent) }
            ?: curatedLiteraryFallbacks.random()
        freshFallback
    }

    suspend fun generateAiWidget(
        apiKey: String,
        userPrompt: String,
        preferredType: String = "auto",
        pinToHome: Boolean = false
    ): AiWidgetSpec = withContext(Dispatchers.IO) {
        val id = "aiw_${System.currentTimeMillis()}"
        val lower = userPrompt.lowercase(Locale.ROOT)
        val inferredType = if (preferredType != "auto") preferredType else when {
            listOf("timer", "pomodoro", "countdown", "meditat", "breath", "focus session").any { lower.contains(it) } -> "timer"
            listOf("counter", "water", "glasses", "reps", "tally", "track").any { lower.contains(it) } -> "counter"
            listOf("habit", "streak", "7-day", "7 day", "weekly").any { lower.contains(it) } -> "habit_grid"
            listOf("check", "todo", "task", "step", "morning", "goal").any { lower.contains(it) } -> "checklist"
            else -> "quote"
        }

        if (apiKey.isBlank()) {
            val fallbackItems = when (inferredType) {
                "timer" -> listOf("Eliminate notifications before starting", "Breathe steadily when the bell rings")
                "counter" -> listOf("Tap + after each completed rep", "Aim for steady daily consistency")
                "habit_grid" -> listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                else -> listOf("Focused, calm, distraction-free", "Tap widget to interact or regenerate")
            }
            return@withContext AiWidgetSpec(
                id = id,
                title = userPrompt.take(26).replaceFirstChar { it.uppercase() },
                subtitle = when (inferredType) {
                    "timer" -> "Interactive Pomodoro Sprint"
                    "counter" -> "Tap + / - to log progress"
                    "habit_grid" -> "Tap circles below to mark days"
                    else -> "Add your Gemini API key in Widgets & Glass for live generation"
                },
                badge = inferredType.uppercase(Locale.ROOT).take(8),
                items = fallbackItems,
                footer = if (inferredType == "timer") "Tap Start" else "Local Interactive Widget",
                pinnedToHome = pinToHome,
                widgetType = inferredType,
                targetCount = Regex("(\\d+)").find(userPrompt)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(2, 30) ?: 8,
                timerMinutes = Regex("(\\d+)\\s*min").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 90) ?: 25
            )
        }

        val systemPrompt = """
            Create a compact, genuinely interactive Android home widget for this request: "$userPrompt".
            Preferred widgetType: "$inferredType" (one of: "checklist", "counter", "timer", "habit_grid", "quote", "quick_links").
            Respond ONLY with valid raw JSON (no markdown fences) in this exact schema:
            {"title":"short title max 24 chars","subtitle":"brief subtitle","badge":"1 word tag","widgetType":"$inferredType","targetCount":8,"timerMinutes":25,"actionUrl":"","items":["item 1","item 2","item 3"],"footer":"short footer"}
            If widgetType is "habit_grid", items should be 5-7 short day/step labels. Keep all lines concise.
        """.trimIndent()

        val raw = callGeminiText(apiKey, systemPrompt)
        if (raw != null) {
            try {
                val jsonText = raw.substringAfter("{").substringBeforeLast("}")
                val obj = JSONObject("{$jsonText}")
                val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                val items = (0 until itemsArr.length()).mapNotNull { idx ->
                    itemsArr.optString(idx)?.takeIf { it.isNotBlank() }
                }.take(7)
                return@withContext AiWidgetSpec(
                    id = id,
                    title = obj.optString("title", userPrompt.take(24)).ifBlank { "AI Widget" },
                    subtitle = obj.optString("subtitle", ""),
                    badge = obj.optString("badge", "GEMINI").uppercase().take(10),
                    items = items,
                    footer = obj.optString("footer", "Generated with Gemini"),
                    pinnedToHome = pinToHome,
                    widgetType = obj.optString("widgetType", inferredType),
                    targetCount = obj.optInt("targetCount", 8).coerceIn(1, 100),
                    timerMinutes = obj.optInt("timerMinutes", 25).coerceIn(1, 120),
                    accentHex = obj.optString("accentHex", ""),
                    actionUrl = obj.optString("actionUrl", "")
                )
            } catch (_: Exception) {}
        }

        AiWidgetSpec(
            id = id,
            title = userPrompt.take(24).replaceFirstChar { it.uppercase() },
            subtitle = raw?.take(120) ?: "Could not reach Gemini API. Check your key & connection.",
            badge = "GEMINI",
            items = emptyList(),
            footer = "Aether AI Widget",
            pinnedToHome = pinToHome,
            widgetType = inferredType
        )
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

    private fun callGeminiText(apiKey: String, prompt: String): String? {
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

    fun serializeWidgets(widgets: List<AiWidgetSpec>): String {
        val arr = JSONArray()
        widgets.forEach { w ->
            arr.put(JSONObject().apply {
                put("id", w.id)
                put("title", w.title)
                put("subtitle", w.subtitle)
                put("badge", w.badge)
                put("items", JSONArray(w.items))
                put("footer", w.footer)
                put("pinnedToHome", w.pinnedToHome)
                put("widgetType", w.widgetType)
                put("targetCount", w.targetCount)
                put("timerMinutes", w.timerMinutes)
                put("accentHex", w.accentHex)
                put("actionUrl", w.actionUrl)
            })
        }
        return arr.toString()
    }

    fun deserializeWidgets(raw: String?): List<AiWidgetSpec> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                val items = (0 until itemsArr.length()).mapNotNull { j -> itemsArr.optString(j) }
                AiWidgetSpec(
                    id = obj.optString("id", "aiw_$i"),
                    title = obj.optString("title", "AI Widget"),
                    subtitle = obj.optString("subtitle", ""),
                    badge = obj.optString("badge", "GEMINI"),
                    items = items,
                    footer = obj.optString("footer", ""),
                    pinnedToHome = obj.optBoolean("pinnedToHome", false),
                    widgetType = obj.optString("widgetType", "auto"),
                    targetCount = obj.optInt("targetCount", 8),
                    timerMinutes = obj.optInt("timerMinutes", 25),
                    accentHex = obj.optString("accentHex", ""),
                    actionUrl = obj.optString("actionUrl", "")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
