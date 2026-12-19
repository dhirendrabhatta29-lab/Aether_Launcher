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
    private const val MAX_FILE_BYTES = 2 * 1024 * 1024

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
                        return@withContext ReadResult.Error("File exceeds 2 MiB limit")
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
