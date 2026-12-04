package com.freelauncher.app.data.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class ParsedRecentTask(
    val taskId: Int,
    val packageName: String,
    val componentName: String?
)

data class RecentTaskEntry(
    val taskId: Int,
    val packageName: String,
    val componentName: String?,
    val label: String,
    val snapshot: Bitmap?,
    val dominantColor: Int,
    val isLocked: Boolean
)

/**
 * Root-powered (su) Recents task, snapshot, and lifecycle manager.
 * Zero hidden @SystemApi stubs; all shell/file IO executes on Dispatchers.IO.
 */
object PrivilegedRecentsManager {

    private const val PREFS_NAME = "aether_recents_prefs"
    private const val KEY_LOCKED_PACKAGES = "locked_packages"
    private val EXCLUDED_PACKAGES = setOf(
        "com.aether.launcher",
        "com.freelauncher.app",
        "com.android.systemui"
    )

    fun getLockedPackages(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_LOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()
    }

    fun setPackageLocked(context: Context, packageName: String, locked: Boolean): Set<String> {
        val current = getLockedPackages(context).toMutableSet()
        if (locked) current.add(packageName) else current.remove(packageName)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_LOCKED_PACKAGES, current)
            .apply()
        return current
    }

    suspend fun testRootAccess(): Boolean = withContext(Dispatchers.IO) {
        val out = runSuText("id") ?: return@withContext false
        out.contains("uid=0")
    }

    suspend fun fetchRecentTasks(
        context: Context,
        maxTasks: Int = 18,
        targetWidthPx: Int = 540,
        targetHeightPx: Int = 960
    ): List<RecentTaskEntry> = withContext(Dispatchers.IO) {
        val raw = runSuText("dumpsys activity recents") ?: return@withContext emptyList()
        val parsed = parseDumpsysRecents(raw).take(maxTasks)
        val locked = getLockedPackages(context)
        val pm = context.packageManager

        parsed.mapNotNull { item ->
            val appInfo = try {
                pm.getApplicationInfo(item.packageName, 0)
            } catch (_: Throwable) {
                null
            } ?: return@mapNotNull null

            val label = try {
                pm.getApplicationLabel(appInfo).toString().ifBlank { item.packageName }
            } catch (_: Throwable) {
                item.packageName
            }
            val iconDrawable = try {
                pm.getApplicationIcon(appInfo)
            } catch (_: Throwable) {
                null
            }
            val dominantColor = extractDominantColor(iconDrawable)
            val snapshot = loadTaskSnapshot(item.taskId, targetWidthPx, targetHeightPx)
            RecentTaskEntry(
                taskId = item.taskId,
                packageName = item.packageName,
                componentName = item.componentName,
                label = label,
                snapshot = snapshot,
                dominantColor = dominantColor,
                isLocked = item.packageName in locked
            )
        }
    }

    internal fun parseDumpsysRecents(rawOutput: String): List<ParsedRecentTask> {
        val results = mutableListOf<ParsedRecentTask>()
        val seenTaskIds = HashSet<Int>()
        val headerRegex = Regex("""\*?\s*Recent\s+#\d+:""")
        val taskIdRegex = Regex("""(?:\b(?:id|taskId)=|Task\{[^}]*?#)([0-9]+)\b""")
        val cmpRegex = Regex("""(?:realActivity|origActivity|cmp)=([a-zA-Z0-9._$]+/[a-zA-Z0-9._$]+)""")
        val pkgRegex = Regex("""\bpackageName=([a-zA-Z0-9._]+)""")

        val lines = rawOutput.lineSequence().toList()
        var currentBlock = StringBuilder()
        var inRecentBlock = false

        fun flushBlock() {
            if (!inRecentBlock || currentBlock.isEmpty()) return
            val block = currentBlock.toString()
            val taskId = taskIdRegex.find(block)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val cmp = cmpRegex.find(block)?.groupValues?.getOrNull(1)
            val pkg = cmp?.substringBefore('/')?.takeIf { it.isNotBlank() }
                ?: pkgRegex.find(block)?.groupValues?.getOrNull(1)
            if (taskId != null && taskId > 0 && !pkg.isNullOrBlank() && pkg !in EXCLUDED_PACKAGES && seenTaskIds.add(taskId)) {
                results.add(ParsedRecentTask(taskId = taskId, packageName = pkg, componentName = cmp))
            }
            currentBlock.clear()
        }

        for (line in lines) {
            if (headerRegex.containsMatchIn(line)) {
                flushBlock()
                inRecentBlock = true
                currentBlock.append(line).append('\n')
            } else if (inRecentBlock) {
                if (line.isBlank() || (line.startsWith("  ") && line.trimStart().startsWith("TASK ")) || line.startsWith("ACTIVITY MANAGER")) {
                    // Keep collecting lines of current Recent # block until next Recent # or section header
                    if (line.startsWith("ACTIVITY MANAGER") || line.startsWith("Visible recent tasks")) {
                        flushBlock()
                        inRecentBlock = false
                        continue
                    }
                }
                currentBlock.append(line).append('\n')
            }
        }
        flushBlock()
        return results
    }

    suspend fun loadTaskSnapshot(
        taskId: Int,
        targetWidthPx: Int = 540,
        targetHeightPx: Int = 960
    ): Bitmap? = withContext(Dispatchers.IO) {
        val reducedPath = "/data/system_ce/0/snapshots/${taskId}_reduced.jpg"
        val fullPath = "/data/system_ce/0/snapshots/${taskId}.jpg"
        val bytes = runSuBytes("if [ -f $reducedPath ]; then cat $reducedPath; elif [ -f $fullPath ]; then cat $fullPath; fi")
            ?: return@withContext null
        if (bytes.isEmpty()) return@withContext null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetWidthPx, targetHeightPx)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun switchToTask(context: Context, entry: RecentTaskEntry): Boolean = withContext(Dispatchers.IO) {
        val intent = buildSwitchIntent(context, entry)
        if (intent != null) {
            val launched = withContext(Dispatchers.Main) {
                try {
                    context.startActivity(intent)
                    true
                } catch (_: Throwable) {
                    false
                }
            }
            if (launched) return@withContext true
        }
        val cmp = entry.componentName
        if (!cmp.isNullOrBlank()) {
            val ok = runSuExit("am start -n $cmp -f 0x10020000")
            if (ok) return@withContext true
        }
        false
    }

    private fun buildSwitchIntent(context: Context, entry: RecentTaskEntry): Intent? {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        val cmp = entry.componentName
        if (!cmp.isNullOrBlank()) {
            val cn = ComponentName.unflattenFromString(cmp)
            if (cn != null) {
                return Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = cn
                    this.flags = flags
                }
            }
        }
        return context.packageManager.getLaunchIntentForPackage(entry.packageName)?.apply {
            this.flags = flags
        }
    }

    suspend fun dismissTask(taskId: Int, packageName: String): Boolean = withContext(Dispatchers.IO) {
        runSuExit("cmd activity remove-task $taskId 2>/dev/null || am stack remove $taskId 2>/dev/null || am force-stop $packageName")
    }

    suspend fun clearAllUnlocked(tasks: List<RecentTaskEntry>): Int = withContext(Dispatchers.IO) {
        var cleared = 0
        for (task in tasks) {
            if (!task.isLocked) {
                if (dismissTask(task.taskId, task.packageName)) cleared++
            }
        }
        cleared
    }

    fun releaseBitmaps(tasks: List<RecentTaskEntry>) {
        for (task in tasks) {
            try {
                val bmp = task.snapshot
                if (bmp != null && !bmp.isRecycled) {
                    bmp.recycle()
                }
            } catch (_: Throwable) {}
        }
    }

    private fun calculateInSampleSize(rawW: Int, rawH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (rawH > reqH || rawW > reqW) {
            val halfH = rawH / 2
            val halfW = rawW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun extractDominantColor(drawable: Drawable?): Int {
        if (drawable == null) return 0xFF1B2432.toInt()
        return try {
            val bmp = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                drawable.bitmap
            } else {
                val b = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
                val c = Canvas(b)
                drawable.setBounds(0, 0, 24, 24)
                drawable.draw(c)
                b
            }
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0
            val w = bmp.width.coerceAtLeast(1)
            val h = bmp.height.coerceAtLeast(1)
            val stepX = (w / 6).coerceAtLeast(1)
            val stepY = (h / 6).coerceAtLeast(1)
            var x = 0
            while (x < w) {
                var y = 0
                while (y < h) {
                    val px = bmp.getPixel(x, y)
                    val a = (px ushr 24) and 0xFF
                    if (a > 128) {
                        rSum += (px ushr 16) and 0xFF
                        gSum += (px ushr 8) and 0xFF
                        bSum += px and 0xFF
                        count++
                    }
                    y += stepY
                }
                x += stepX
            }
            if (drawable !is BitmapDrawable && !bmp.isRecycled) bmp.recycle()
            if (count == 0) 0xFF1B2432.toInt()
            else {
                val r = ((rSum / count) * 0.65f).toInt().coerceIn(18, 180)
                val g = ((gSum / count) * 0.65f).toInt().coerceIn(18, 180)
                val b = ((bSum / count) * 0.65f).toInt().coerceIn(22, 190)
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        } catch (_: Throwable) {
            0xFF1B2432.toInt()
        }
    }

    private fun runSuText(command: String): String? {
        val bytes = runSuBytes(command) ?: return null
        return bytes.toString(Charsets.UTF_8)
    }

    private fun runSuExit(command: String): Boolean {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", command).start()
            val finished = process.waitFor(4, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                false
            } else {
                process.exitValue() == 0
            }
        } catch (_: Throwable) {
            false
        } finally {
            try { process?.destroy() } catch (_: Throwable) {}
        }
    }

    private fun runSuBytes(command: String): ByteArray? {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", command).start()
            val out = ByteArrayOutputStream()
            process.inputStream.use { input ->
                val buf = ByteArray(8192)
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    out.write(buf, 0, read)
                }
            }
            val finished = process.waitFor(5, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return null
            }
            if (process.exitValue() == 0) out.toByteArray() else null
        } catch (_: Throwable) {
            null
        } finally {
            try { process?.destroy() } catch (_: Throwable) {}
        }
    }
}
