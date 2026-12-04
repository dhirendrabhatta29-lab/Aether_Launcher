package com.freelauncher.app.data.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import com.freelauncher.app.service.AetherGestureAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
 * Root-powered (su -mm -c) Recents task, snapshot, pinning, and windowing manager.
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
        targetWidthPx: Int = 720,
        @Suppress("UNUSED_PARAMETER") targetHeightPx: Int = 1280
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
            val snapshot = loadTaskSnapshot(item.taskId, item.packageName, targetWidthPx)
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
        val currentBlock = StringBuilder()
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
                if (line.startsWith("ACTIVITY MANAGER") || line.startsWith("Visible recent tasks")) {
                    flushBlock()
                    inRecentBlock = false
                    continue
                }
                currentBlock.append(line).append('\n')
            }
        }
        flushBlock()
        return results
    }

    /**
     * Loads a crisp snapshot bitmap for [taskId].
     * Priority:
     * 1) Fresh in-memory capture if this is the active foreground task
     * 2) Full-res /data/system_ce/0/snapshots/<taskId>.jpg (best for OCR & Select)
     * 3) Reduced /data/system_ce/0/snapshots/<taskId>_reduced.jpg
     */
    suspend fun loadTaskSnapshot(
        taskId: Int,
        packageName: String,
        targetWidthPx: Int = 720
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cached = LiveSnapshotCache.lastForegroundBitmap
        if (packageName == LiveSnapshotCache.lastForegroundPackage && cached != null && !cached.isRecycled) {
            return@withContext try {
                cached.copy(cached.config ?: Bitmap.Config.ARGB_8888, false)
            } catch (_: Throwable) {
                null
            }
        }

        val paths = listOf(
            "/data/system_ce/0/snapshots/${taskId}.jpg",
            "/data/system_ce/0/snapshots/${taskId}_reduced.jpg"
        )

        for (path in paths) {
            val bytes = runSuBytes("cat '$path' 2>/dev/null") ?: continue
            if (bytes.isEmpty()) continue
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0) continue

                val sample = calculateInSampleSize(bounds.outWidth, targetWidthPx)
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                if (bmp != null) return@withContext bmp
            } catch (_: Throwable) {}
        }
        null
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
        val cmp = resolveComponent(context, entry.packageName, entry.componentName)
        if (!cmp.isNullOrBlank()) {
            val safeComp = cmp.replace("'", "")
            val out = runSuOutput("am start --activity-reorder-to-front -n '$safeComp'")
            if (!out.contains("Error", ignoreCase = true)) return@withContext true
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

    private fun resolveComponent(context: Context, packageName: String, realActivity: String?): String? {
        if (!realActivity.isNullOrBlank() && realActivity.contains("/")) {
            return realActivity
        }
        val launchComponent = context.packageManager
            .getLaunchIntentForPackage(packageName)
            ?.component
        return launchComponent?.flattenToShortString()
    }

    /**
     * Launches the app in Samsung One UI native Pop-up View (WINDOWING_MODE_FREEFORM = 5).
     */
    suspend fun openInPopupView(
        context: Context,
        packageName: String,
        realActivity: String?
    ): Boolean = withContext(Dispatchers.IO) {
        val component = resolveComponent(context, packageName, realActivity) ?: return@withContext false
        val safeComp = component.replace("'", "")
        val result = runSuOutput("am start --windowingMode 5 --activity-reorder-to-front -n '$safeComp'")
        !result.contains("Error", ignoreCase = true)
    }

    /**
     * Brings the app to foreground and docks it into Split Screen.
     * Primary: AccessibilityService GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN.
     * Fallback: WMShell splitscreen moveToSideStage via root.
     */
    suspend fun openInSplitScreen(
        context: Context,
        taskId: Int,
        packageName: String,
        realActivity: String?
    ): Boolean = withContext(Dispatchers.IO) {
        val component = resolveComponent(context, packageName, realActivity)
        if (component != null) {
            val safeComp = component.replace("'", "")
            runSuOutput("am start --activity-reorder-to-front -n '$safeComp'")
        } else {
            val safePkg = packageName.replace("'", "")
            runSuOutput("monkey -p '$safePkg' -c android.intent.category.LAUNCHER 1")
        }

        delay(300L)

        val toggled = withContext(Dispatchers.Main) {
            AetherGestureAccessibilityService.triggerSplitScreen()
        }
        if (toggled) return@withContext true

        val shellResult = runSuOutput(
            "dumpsys activity service SystemUIService WMShell splitscreen moveToSideStage $taskId 0"
        )
        !shellResult.contains("Error", ignoreCase = true) &&
            !shellResult.contains("Unknown", ignoreCase = true)
    }

    /** Brings the task forward and starts Android Screen Pinning (Lock Task Mode). */
    suspend fun pinAppToScreen(
        context: Context,
        taskId: Int,
        packageName: String,
        realActivity: String?
    ): Boolean = withContext(Dispatchers.IO) {
        runSuOutput("settings put system lock_to_app_enabled 1")
        val comp = resolveComponent(context, packageName, realActivity)
        if (!comp.isNullOrBlank()) {
            val safeComp = comp.replace("'", "")
            runSuOutput("am start --activity-reorder-to-front -n '$safeComp'")
        } else {
            val safePkg = packageName.replace("'", "")
            runSuOutput("monkey -p '$safePkg' -c android.intent.category.LAUNCHER 1")
        }
        delay(250L)
        val result = runSuOutput("am task lock $taskId")
        !result.contains("Error", ignoreCase = true)
    }

    fun stopScreenPinningAsync(onComplete: (() -> Unit)? = null) {
        CoroutineScope(Dispatchers.IO).launch {
            runSuOutput("am task lock stop")
            onComplete?.invoke()
        }
    }

    /** Opens Android App Info page when tapping an app icon/header or App info menu item. */
    fun openAppInfo(context: Context, packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {}
    }

    fun quickSwitchAsync(context: Context, direction: Int, currentPkg: String?) {
        CoroutineScope(Dispatchers.IO).launch {
            val raw = runSuText("dumpsys activity recents") ?: return@launch
            val parsed = parseDumpsysRecents(raw)
            if (parsed.isEmpty()) return@launch
            val currentIdx = parsed.indexOfFirst { it.packageName == currentPkg }
            val targetIdx = if (currentIdx >= 0) {
                (currentIdx + direction).coerceIn(0, parsed.lastIndex)
            } else {
                0
            }
            val target = parsed[targetIdx]
            val dummyEntry = RecentTaskEntry(
                taskId = target.taskId,
                packageName = target.packageName,
                componentName = target.componentName,
                label = target.packageName,
                snapshot = null,
                dominantColor = 0,
                isLocked = false
            )
            switchToTask(context, dummyEntry)
        }
    }

    suspend fun dismissTask(taskId: Int, packageName: String): Boolean = withContext(Dispatchers.IO) {
        val safePkg = packageName.replace("'", "")
        runSuExit("cmd activity remove-task $taskId 2>/dev/null || am stack remove $taskId 2>/dev/null || am force-stop '$safePkg'")
    }

    fun releaseBitmaps(tasks: List<RecentTaskEntry>) {
        val cachedBmp = LiveSnapshotCache.lastForegroundBitmap
        for (task in tasks) {
            try {
                val bmp = task.snapshot
                if (bmp != null && bmp !== cachedBmp && !bmp.isRecycled) {
                    bmp.recycle()
                }
            } catch (_: Throwable) {}
        }
    }

    private fun calculateInSampleSize(rawWidth: Int, reqWidth: Int): Int {
        var inSampleSize = 1
        while (rawWidth / (inSampleSize * 2) >= reqWidth) {
            inSampleSize *= 2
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

    private fun runSuOutput(command: String): String {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-mm", "-c", command)
                .redirectErrorStream(true)
                .start()
            val out = process.inputStream.bufferedReader().use { it.readText() }
            val finished = process.waitFor(2500L, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                "Error: timeout"
            } else {
                out
            }
        } catch (t: Throwable) {
            "Error: ${t.message}"
        } finally {
            try { process?.errorStream?.close() } catch (_: Throwable) {}
            try { process?.destroy() } catch (_: Throwable) {}
        }
    }

    private fun runSuExit(command: String): Boolean {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-mm", "-c", command).start()
            process.inputStream.use { it.readBytes() }
            process.errorStream.use { it.readBytes() }
            val finished = process.waitFor(2500L, TimeUnit.MILLISECONDS)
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
            process = ProcessBuilder("su", "-mm", "-c", command).start()
            val out = ByteArrayOutputStream()
            process.inputStream.use { input ->
                val buf = ByteArray(8192)
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    out.write(buf, 0, read)
                }
            }
            process.errorStream.use { it.readBytes() }
            val finished = process.waitFor(2500L, TimeUnit.MILLISECONDS)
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
