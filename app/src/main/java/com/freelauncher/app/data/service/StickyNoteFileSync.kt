package com.freelauncher.app.data.service

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * File-linked Sticky Notes sync helper (#8).
 * Links a Sticky Note to a local/synced UTF-8 `.md` or `.txt` document via SAF URI
 * (max 2 MiB) and detects external modifications so the UI can show a conflict prompt.
 */
object StickyNoteFileSync {

    private const val PREFS_NAME = "aether_sticky_sync_prefs"
    private const val KEY_URI = "linked_uri"
    private const val KEY_LAST_SYNCED_TEXT = "last_synced_text"
    private const val MAX_FILE_BYTES = 256 * 1024 // 256 KiB plain-text note safety cap

    private fun isLikelyBinary(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        // Reject PDF header explicitly
        if (bytes.size >= 5 &&
            bytes[0] == '%'.code.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[4] == '-'.code.toByte()
        ) return true
        // Reject any file containing NUL bytes or excessive control characters in the first 1 KB
        val sampleLen = minOf(bytes.size, 1024)
        var weird = 0
        for (i in 0 until sampleLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return true
            if (b < 0x09 || (b in 0x0E..0x1F && b != 0x1B)) weird++
        }
        return weird > sampleLen / 10
    }

    sealed class ReadResult {
        data class Ok(val text: String) : ReadResult()
        data class Conflict(val diskText: String, val localText: String) : ReadResult()
        data class Error(val reason: String) : ReadResult()
        data object NotLinked : ReadResult()
    }

    fun getLinkedUri(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_URI, null)
            ?.takeIf { it.isNotBlank() }

    fun setLinkedUri(context: Context, uri: String?, initialText: String = "") {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            if (uri.isNullOrBlank()) {
                remove(KEY_URI)
                remove(KEY_LAST_SYNCED_TEXT)
            } else {
                putString(KEY_URI, uri)
                putString(KEY_LAST_SYNCED_TEXT, initialText)
            }
            apply()
        }
    }

    suspend fun readFromLinkedFile(context: Context, currentLocalText: String): ReadResult =
        withContext(Dispatchers.IO) {
            val rawUri = getLinkedUri(context) ?: return@withContext ReadResult.NotLinked
            val lastSynced = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_SYNCED_TEXT, currentLocalText) ?: currentLocalText
            try {
                val uri = Uri.parse(rawUri)
                val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                    val buf = stream.readBytes()
                    if (buf.size > MAX_FILE_BYTES) {
                        setLinkedUri(context, null)
                        return@withContext ReadResult.Error("File exceeds 256 KiB limit (only .txt/.md supported)")
                    }
                    if (isLikelyBinary(buf)) {
                        setLinkedUri(context, null)
                        return@withContext ReadResult.Error("Binary/PDF files are not supported. Pick a .txt or .md file.")
                    }
                    buf
                } ?: return@withContext ReadResult.Error("Cannot open linked file")
                val diskText = bytes.toString(Charsets.UTF_8)
                if (diskText != lastSynced && currentLocalText != lastSynced && diskText != currentLocalText) {
                    ReadResult.Conflict(diskText = diskText, localText = currentLocalText)
                } else {
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().putString(KEY_LAST_SYNCED_TEXT, diskText).apply()
                    ReadResult.Ok(diskText)
                }
            } catch (e: Throwable) {
                ReadResult.Error(e.message ?: "Read failed")
            }
        }

    suspend fun writeToLinkedFile(context: Context, text: String): Boolean =
        withContext(Dispatchers.IO) {
            val rawUri = getLinkedUri(context) ?: return@withContext false
            try {
                val uri = Uri.parse(rawUri)
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                } ?: return@withContext false
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putString(KEY_LAST_SYNCED_TEXT, text).apply()
                true
            } catch (_: Throwable) {
                false
            }
        }
}
