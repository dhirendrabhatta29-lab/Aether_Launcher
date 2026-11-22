package com.freelauncher.app.data.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

data class AiWidgetSpec(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val badge: String = "AI",
    val items: List<String> = emptyList(),
    val footer: String = "",
    val pinnedToHome: Boolean = true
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
        try {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models?key=$trimmed"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
            }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchGeminiLiteraryGreeting(apiKey: String): String? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext null
        val prompt = "Give ONE short, inspiring literary greeting (max 18 words): either a rare evocative English word with its brief meaning, OR a short authentic quote from a renowned writer (e.g. Murakami, Devkota, Borges, Woolf, Rumi, Marcus Aurelius, Tagore). Output ONLY the single line, no markdown."
        callGeminiText(apiKey, prompt)?.trim()?.trim('"')
    }

    suspend fun generateAiWidget(apiKey: String, userPrompt: String): AiWidgetSpec = withContext(Dispatchers.IO) {
        val id = "aiw_${System.currentTimeMillis()}"
        if (apiKey.isBlank()) {
            // Instant local fallback if user hasn't added a Gemini API key yet
            return@withContext AiWidgetSpec(
                id = id,
                title = userPrompt.take(28).replaceFirstChar { it.uppercase() },
                subtitle = "Add your Gemini API key in Settings → AI to generate live AI content",
                badge = "AETHER",
                items = listOf(
                    "Focused, calm, distraction-free",
                    "Tap + to customize or regenerate with Gemini"
                ),
                footer = "Local Glass Widget"
            )
        }

        val systemPrompt = """
            Create a compact minimalist Android home screen widget for this request: "$userPrompt".
            Respond ONLY with valid raw JSON (no markdown fences) in this exact schema:
            {"title":"short title max 24 chars","subtitle":"optional brief subtitle","badge":"1 word tag","items":["bullet 1","bullet 2","bullet 3"],"footer":"short footer"}
            Keep every line concise and clean for a 4x2 mobile glass widget.
        """.trimIndent()

        val raw = callGeminiText(apiKey, systemPrompt)
        if (raw != null) {
            try {
                val jsonText = raw.substringAfter("{").substringBeforeLast("}")
                val obj = JSONObject("{$jsonText}")
                val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                val items = (0 until itemsArr.length()).mapNotNull { idx ->
                    itemsArr.optString(idx)?.takeIf { it.isNotBlank() }
                }.take(4)
                return@withContext AiWidgetSpec(
                    id = id,
                    title = obj.optString("title", userPrompt.take(24)).ifBlank { "AI Widget" },
                    subtitle = obj.optString("subtitle", ""),
                    badge = obj.optString("badge", "GEMINI").uppercase().take(10),
                    items = items,
                    footer = obj.optString("footer", "Generated with Gemini")
                )
            } catch (_: Exception) {}
        }

        AiWidgetSpec(
            id = id,
            title = userPrompt.take(24).replaceFirstChar { it.uppercase() },
            subtitle = raw?.take(120) ?: "Could not reach Gemini API. Check your key & connection.",
            badge = "GEMINI",
            items = emptyList(),
            footer = "Aether AI Widget"
        )
    }

    private fun callGeminiText(apiKey: String, prompt: String): String? {
        val models = listOf(
            "gemini-2.5-flash",
            "gemini-2.0-flash",
            "gemini-2.0-flash-lite",
            "gemini-1.5-flash"
        )
        val payload = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
        }.toString()

        for (model in models) {
            try {
                val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${apiKey.trim()}"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 14000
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
                    conn.disconnect()
                }
            } catch (_: Exception) {
            }
        }
        return null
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
                    pinnedToHome = obj.optBoolean("pinnedToHome", true)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
