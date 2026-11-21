package com.freelauncher.app.data.service

import android.content.Context
import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

data class CachedArticleContent(
    val url: String,
    val title: String,
    val paragraphs: List<String>,
    val cachedAtMs: Long = System.currentTimeMillis()
)

/**
 * Battery-efficient on-demand & lazy-foreground article reader cache.
 * - Uses in-memory map + lightweight disk cache in cacheDir (auto-expires after 24h).
 * - Never schedules background wakelocks or polling; only caches when the user is actively viewing News Feed.
 */
object ArticleCacheService {

    private const val CACHE_DIR_NAME = "aether_article_cache"
    private const val TTL_MS = 24L * 60L * 60L * 1000L
    private val memoryCache = ConcurrentHashMap<String, CachedArticleContent>()

    private fun hashUrl(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    private fun cacheFileFor(context: Context, url: String): File {
        val dir = File(context.cacheDir, CACHE_DIR_NAME).apply { if (!exists()) mkdirs() }
        return File(dir, "${hashUrl(url)}.txt")
    }

    fun getCachedIfAvailable(context: Context, url: String, fallbackTitle: String): CachedArticleContent? {
        memoryCache[url]?.let { return it }
        val file = cacheFileFor(context, url)
        if (!file.exists()) return null
        if (System.currentTimeMillis() - file.lastModified() > TTL_MS) {
            file.delete()
            return null
        }
        return try {
            val lines = file.readLines()
            if (lines.isEmpty()) return null
            val title = lines.first().ifBlank { fallbackTitle }
            val paragraphs = lines.drop(1).filter { it.isNotBlank() }
            if (paragraphs.isEmpty()) return null
            val item = CachedArticleContent(url, title, paragraphs, file.lastModified())
            memoryCache[url] = item
            item
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchOrLoadArticle(
        context: Context,
        url: String,
        fallbackTitle: String,
        fallbackSnippet: String = ""
    ): CachedArticleContent = withContext(Dispatchers.IO) {
        getCachedIfAvailable(context, url, fallbackTitle)?.let { return@withContext it }

        val extracted = try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 7000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14; SM-S911B) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val html = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                extractReadableParagraphs(html)
            } else {
                conn.disconnect()
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }

        val finalParagraphs = if (extracted.isNotEmpty()) {
            extracted
        } else if (fallbackSnippet.isNotBlank()) {
            listOf(stripHtml(fallbackSnippet))
        } else {
            listOf("Could not extract full article body from this publisher. Tap 'Open in Browser' below to read the original page.")
        }

        val content = CachedArticleContent(
            url = url,
            title = fallbackTitle,
            paragraphs = finalParagraphs
        )
        memoryCache[url] = content
        try {
            val file = cacheFileFor(context, url)
            file.writeText(buildString {
                appendLine(fallbackTitle)
                finalParagraphs.forEach { appendLine(it) }
            })
        } catch (_: Exception) {}
        content
    }

    /**
     * Lazily pre-caches only the top few visible articles while user is on News Feed.
     * Skips already cached items immediately.
     */
    suspend fun preCacheTopArticles(context: Context, articles: List<Pair<String, String>>) = withContext(Dispatchers.IO) {
        articles.take(4).forEach { (url, title) ->
            if (getCachedIfAvailable(context, url, title) == null) {
                try {
                    fetchOrLoadArticle(context, url, title)
                } catch (_: Exception) {}
            }
        }
    }

    private fun extractReadableParagraphs(rawHtml: String): List<String> {
        // Remove scripts, styles, nav, header, footer blocks
        val cleaned = rawHtml
            .replace(Regex("(?is)<(script|style|noscript|nav|footer|header|aside|iframe|form)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?is)<!--.*?-->"), " ")

        val pMatches = Regex("(?is)<p[^>]*>(.*?)</p>").findAll(cleaned)
        val paragraphs = mutableListOf<String>()
        val seen = HashSet<String>()

        for (match in pMatches) {
            val text = stripHtml(match.groupValues[1])
            if (text.length >= 45 && !text.startsWith("Copyright", ignoreCase = true) && seen.add(text)) {
                paragraphs.add(text)
                if (paragraphs.size >= 35) break
            }
        }
        return paragraphs
    }

    private fun stripHtml(html: String): String {
        val plain = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString()
        return plain.replace(Regex("\\s+"), " ").trim()
    }
}
