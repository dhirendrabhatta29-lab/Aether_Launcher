package com.freelauncher.app.data.service

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedDeque

/**
 * Structured ring-buffer diagnostics logger for tracking cold startup, frame drops,
 * battery/memory snapshots, and integration behavior without blocking the UI thread.
 */
object AetherDiagnostics {
    data class Entry(
        val timestampMs: Long,
        val tag: String,
        val message: String,
        val isError: Boolean = false
    )

    private const val MAX_ENTRIES = 100
    private val entries = ConcurrentLinkedDeque<Entry>()

    @Volatile
    var coldStartMs: Long = 0L
        private set

    fun recordColdStart(durationMs: Long) {
        coldStartMs = durationMs.coerceAtLeast(0L)
        log("Startup", "Cold start ready in ${coldStartMs}ms")
    }

    fun log(tag: String, message: String, isError: Boolean = false) {
        entries.addLast(Entry(System.currentTimeMillis(), tag, message, isError))
        while (entries.size > MAX_ENTRIES) {
            entries.pollFirst()
        }
        if (isError) {
            android.util.Log.w("AetherDiag", "[$tag] $message")
        }
    }

    fun snapshotText(): String {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        return buildString {
            appendLine("ColdStart: ${coldStartMs}ms")
            entries.forEach { e ->
                val lvl = if (e.isError) "ERR" else "INF"
                appendLine("${fmt.format(Date(e.timestampMs))} [$lvl/${e.tag}] ${e.message}")
            }
        }
    }
}
