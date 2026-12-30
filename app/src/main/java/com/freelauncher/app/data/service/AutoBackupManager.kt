package com.freelauncher.app.data.service

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Automated local settings & widget layout backup manager.
 * Saves throttled JSON snapshots into filesDir/autobackups/aether_autobackup_latest.json.
 */
object AutoBackupManager {
    private const val DIR_NAME = "autobackups"
    private const val FILE_NAME = "aether_autobackup_latest.json"
    private const val THROTTLE_MS = 30 * 60_000L

    private fun backupFile(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        return File(dir, FILE_NAME)
    }

    fun lastBackupTimestamp(context: Context): Long {
        val f = backupFile(context)
        return if (f.exists()) f.lastModified() else 0L
    }

    suspend fun maybeAutoBackup(context: Context, force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        try {
            val out = backupFile(context)
            val now = System.currentTimeMillis()
            if (!force && out.exists() && (now - out.lastModified()) < THROTTLE_MS) {
                return@withContext false
            }
            val root = JSONObject()
            root.put("version", 1)
            root.put("timestampMs", now)

            val prefNames = listOf(
                "aether_widgets_prefs",
                "aether_search_bar_prefs",
                "aether_altimeter_prefs",
                "aether_gemini_history"
            )
            val prefsJson = JSONObject()
            prefNames.forEach { name ->
                val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)
                val obj = JSONObject()
                sp.all.forEach { (k, v) ->
                    if (v != null) obj.put(k, v.toString())
                }
                prefsJson.put(name, obj)
            }
            root.put("sharedPrefs", prefsJson)
            out.writeText(root.toString(2))
            AetherDiagnostics.log("AutoBackup", "Saved local snapshot (${out.length()} bytes)")
            true
        } catch (t: Throwable) {
            AetherDiagnostics.log("AutoBackup", "Backup failed: ${t.message}", isError = true)
            false
        }
    }

    suspend fun restoreLatestBackup(context: Context): Boolean = withContext(Dispatchers.IO) {
        try {
            val f = backupFile(context)
            if (!f.exists()) return@withContext false
            val root = JSONObject(f.readText())
            val prefsJson = root.optJSONObject("sharedPrefs") ?: return@withContext false
            val keys = prefsJson.keys()
            while (keys.hasNext()) {
                val prefName = keys.next()
                val obj = prefsJson.optJSONObject(prefName) ?: continue
                val editor = context.getSharedPreferences(prefName, Context.MODE_PRIVATE).edit()
                val innerKeys = obj.keys()
                while (innerKeys.hasNext()) {
                    val k = innerKeys.next()
                    val v = obj.optString(k)
                    when {
                        v == "true" || v == "false" -> editor.putBoolean(k, v.toBoolean())
                        v.toIntOrNull() != null -> editor.putInt(k, v.toInt())
                        v.toFloatOrNull() != null -> editor.putFloat(k, v.toFloat())
                        else -> editor.putString(k, v)
                    }
                }
                editor.apply()
            }
            AetherDiagnostics.log("AutoBackup", "Restored snapshot from ${f.name}")
            true
        } catch (t: Throwable) {
            AetherDiagnostics.log("AutoBackup", "Restore failed: ${t.message}", isError = true)
            false
        }
    }
}
