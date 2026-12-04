package com.freelauncher.app.data.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.freelauncher.app.service.AetherGestureAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class ParsedRecentTask(
    val taskId: Int,
    val packageName: String,
    val componentName: String?
)

data class RecentTaskEntry(
    val taskId: Int,
    val packageName: String,
    val realActivity: String?,
    val appLabel: String
)

data class CachedTaskPreview(
    val bitmap: Bitmap,
    val imageBitmap: ImageBitmap
)

/**
 * Keeps Recents opening in ~0ms (no loading spinner) with bounded bitmap memory (~36 MB max),
 * storing pre-converted ImageBitmaps alongside Bitmaps so Compose never converts during scroll.
 */
object RecentsSessionCache {
    @Volatile
    var lastTasks: List<RecentTaskEntry> = emptyList()

    private val taskSnapshotModTimes = ConcurrentHashMap<Int, Long>()

    private val bitmapCache = object : LruCache<String, CachedTaskPreview>(36 * 1024) {
        override fun sizeOf(key: String, value: CachedTaskPreview): Int =
            (value.bitmap.allocationByteCount / 1024).coerceAtLeast(1)
    }

    fun putLiveSnapshot(context: Context, packageName: String, bitmap: Bitmap) {
        EphemeralForegroundPreview.set(packageName, bitmap)
    }

    fun getLiveSnapshot(packageName: String): CachedTaskPreview? =
        EphemeralForegroundPreview.get(packageName)

    fun putTaskSnapshot(taskId: Int, bitmap: Bitmap, fileModifiedMs: Long = 0L) {
        if (!bitmap.isRecycled) {
            bitmapCache.put("task:$taskId", CachedTaskPreview(bitmap, bitmap.asImageBitmap()))
            if (fileModifiedMs > 0L) {
                taskSnapshotModTimes[taskId] = fileModifiedMs
            }
        }
    }

    fun getTaskSnapshot(taskId: Int): CachedTaskPreview? =
        bitmapCache.get("task:$taskId")?.takeIf { !it.bitmap.isRecycled }

    fun getTaskSnapshotModTime(taskId: Int): Long = taskSnapshotModTimes[taskId] ?: 0L

    fun removeTask(taskId: Int, packageName: String) {
        bitmapCache.remove("task:$taskId")
        taskSnapshotModTimes.remove(taskId)
        lastTasks = lastTasks.filterNot { it.taskId == taskId || it.packageName == packageName }
    }
}

/** Foreground app frame lives only in RAM for the active Recents overlay session. */
object EphemeralForegroundPreview {
    @Volatile var packageName: String? = null
        private set
    @Volatile var bitmap: Bitmap? = null
        private set
    @Volatile var imageBitmap: ImageBitmap? = null
        private set

    fun set(pkg: String, frame: Bitmap) {
        if (frame.isRecycled) return
        clear()
        packageName = pkg
        bitmap = frame
        imageBitmap = frame.asImageBitmap()
    }

    fun get(pkg: String): CachedTaskPreview? {
        val bmp = bitmap?.takeIf { !it.isRecycled } ?: return null
        if (packageName != pkg) return null
        val image = imageBitmap ?: return null
        return CachedTaskPreview(bmp, image)
    }

    fun clear() {
        bitmap = null
        imageBitmap = null
        packageName = null
        // Do not recycle: Compose may still be drawing the frame as the overlay is dismissed.
    }
}

/** Keeps a quick-switch gesture sequence anchored to the app that was initially foregrounded. */
object QuickSwitchSession {
    private const val SESSION_TIMEOUT_MS = 5_000L
    private const val SELF_SWITCH_GRACE_MS = 1_200L
    @Volatile private var tasks: List<RecentTaskEntry> = emptyList()
    @Volatile private var index = 0
    @Volatile private var lastSwipeMs = 0L
    @Volatile private var expectedPackage: String? = null
    @Volatile private var expectedUntilMs = 0L

    fun onForegroundAppChanged(packageName: String) {
        if (packageName == expectedPackage && SystemClock.elapsedRealtime() <= expectedUntilMs) return
        invalidate()
    }

    fun invalidate() {
        tasks = emptyList()
        index = 0
        lastSwipeMs = 0L
        expectedPackage = null
        expectedUntilMs = 0L
    }

    suspend fun handleSwipe(context: Context, swipeLeft: Boolean, foregroundPackage: String?): Boolean =
        withContext(Dispatchers.IO) {
            val now = SystemClock.elapsedRealtime()
            if (tasks.isEmpty() || now - lastSwipeMs > SESSION_TIMEOUT_MS) {
                val fetched = PrivilegedRecentsManager.fetchRecentTasksAndSyncSnapshots(context)
                tasks = if (foregroundPackage == null) fetched else fetched.sortedBy { if (it.packageName == foregroundPackage) 0 else 1 }
                index = 0
            }
            val targetIndex = if (swipeLeft) index + 1 else index - 1
            if (targetIndex !in tasks.indices) return@withContext false
            val target = tasks[targetIndex]
            index = targetIndex
            lastSwipeMs = now
            expectedPackage = target.packageName
            expectedUntilMs = now + SELF_SWITCH_GRACE_MS
            withContext(Dispatchers.Main) { PrivilegedRecentsManager.switchToTask(context, target) }
            true
        }
}

/**
 * Single long-lived root shell so commands execute in ~15ms instead of ~200ms per su fork.
 */
object PersistentRootShell {
    private val executor = Executors.newSingleThreadExecutor()
    private var process: Process? = null
    private var writer: OutputStreamWriter? = null
    private var reader: BufferedReader? = null

    private fun isProcessAlive(p: Process?): Boolean {
        if (p == null) return false
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            p.isAlive
        } else {
            try {
                p.exitValue()
                false
            } catch (_: IllegalThreadStateException) {
                true
            }
        }
    }

    private fun ensureOpen(): Boolean {
        if (isProcessAlive(process) && writer != null && reader != null) return true
        closeInternal()
        // Try global mount namespace first (KernelSU/Magisk), fall back to plain su
        val attempts = listOf(listOf("su", "-mm"), listOf("su", "-M"), listOf("su"))
        for (cmd in attempts) {
            val started = runCatching {
                val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
                val w = OutputStreamWriter(p.outputStream)
                val r = BufferedReader(InputStreamReader(p.inputStream))
                val probe = "__PROBE_${UUID.randomUUID()}__"
                w.write("echo $probe\n")
                w.flush()
                val line = r.readLine()
                if (line != null && line.contains(probe)) {
                    process = p
                    writer = w
                    reader = r
                    true
                } else {
                    p.destroyForcibly()
                    false
                }
            }.getOrDefault(false)
            if (started) return true
        }
        return false
    }

    private fun closeInternal() {
        runCatching { writer?.close() }
        runCatching { reader?.close() }
        runCatching { process?.destroyForcibly() }
        writer = null
        reader = null
        process = null
    }

    fun exec(command: String, timeoutMs: Long = 2000L): String {
        val future = executor.submit<String> {
            if (!ensureOpen()) return@submit ""
            val eof = "__EOF_${UUID.randomUUID()}__"
            val w = writer ?: return@submit ""
            val r = reader ?: return@submit ""
            val sb = StringBuilder(4096)
            w.write("$command\necho $eof\n")
            w.flush()
            while (true) {
                val line = r.readLine() ?: break
                if (line == eof) break
                sb.append(line).append('\n')
            }
            sb.toString()
        }
        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            future.cancel(true)
            closeInternal()
            ""
        }
    }
}

object PrivilegedRecentsManager {
    val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private const val PREFS_NAME = "aether_recents_prefs"
    private const val KEY_LOCKED_PACKAGES = "locked_packages"

    private val excludedPackages = setOf(
        "com.aether.launcher",
        "com.freelauncher.app",
        "com.android.systemui",
        "com.android.shell",
        "com.sec.android.app.launcher",
        "android",
        "com.google.android.permissioncontroller",
        "com.samsung.android.permissioncontroller"
    )

    // Exact Android 11–16 / One UI patterns (NEVER matches "Recent #0")
    private val taskIdBraceRegex = Regex("""Task\{[^\s}]+\s+#(\d+)\b""")
    private val taskIdExplicitRegex = Regex("""\b(?:taskId|id)=(\d+)\b""")
    private val affinityPkgRegex = Regex("""\bA=\d+:([a-zA-Z0-9._]+)""")
    private val activityCompRegex = Regex("""(?:realActivity|origActivity|mActivityComponent)=([a-zA-Z0-9._]+)/([^\s}]+)""")

    fun sanitizeToken(raw: String): String =
        raw.replace(Regex("""[^a-zA-Z0-9._/$:-]"""), "")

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

    suspend fun testRootAndSnapshots(): Pair<Boolean, Int> = withContext(Dispatchers.IO) {
        val uid = PersistentRootShell.exec("id -u", 1500L).trim()
        if (uid != "0") return@withContext false to 0
        val countStr = PersistentRootShell.exec(
            "ls -1 /data/system_ce/0/snapshots/*.jpg 2>/dev/null | wc -l",
            1500L
        ).trim()
        true to (countStr.toIntOrNull() ?: 0)
    }

    internal fun parseDumpsysRecents(dump: String): List<ParsedRecentTask> {
        val parsed = ArrayList<ParsedRecentTask>(16)
        val seenPackages = HashSet<String>()
        val seenTaskIds = HashSet<Int>()

        val lines = dump.lineSequence().iterator()
        var inRecentBlock = false
        var currentTaskId = -1
        var currentPkg: String? = null
        var currentComp: String? = null

        fun flushCurrent() {
            val pkg = currentPkg ?: return
            if (currentTaskId <= 0) return
            if (pkg in excludedPackages) return
            if (!seenTaskIds.add(currentTaskId)) return
            if (!seenPackages.add(pkg)) return
            parsed.add(ParsedRecentTask(currentTaskId, pkg, currentComp))
        }

        while (lines.hasNext()) {
            val line = lines.next()
            if (line.contains("Recent #")) {
                flushCurrent()
                inRecentBlock = true
                currentTaskId = taskIdBraceRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
                    ?: taskIdExplicitRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
                    ?: -1
                currentPkg = affinityPkgRegex.find(line)?.groupValues?.get(1)
                currentComp = null
                activityCompRegex.find(line)?.let { m ->
                    val p = m.groupValues[1]
                    val cls = m.groupValues[2]
                    currentPkg = p
                    currentComp = "$p/$cls"
                }
            } else if (inRecentBlock) {
                if (currentTaskId <= 0) {
                    currentTaskId = taskIdExplicitRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
                        ?: taskIdBraceRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
                        ?: -1
                }
                if (currentComp == null) {
                    activityCompRegex.find(line)?.let { m ->
                        val p = m.groupValues[1]
                        val cls = m.groupValues[2]
                        if (currentPkg == null) currentPkg = p
                        currentComp = "$p/$cls"
                    }
                }
                if (line.startsWith("  Persisted") || line.startsWith("ACTIVITY MANAGER")) {
                    flushCurrent()
                    inRecentBlock = false
                }
            }
        }
        flushCurrent()
        return parsed
    }

    /**
     * Fetches recent tasks + mirrors all matching system snapshots to cacheDir/sys_snaps
     * in ONE fast persistent root call (~30-70ms total).
     */
    suspend fun fetchRecentTasksAndSyncSnapshots(context: Context): List<RecentTaskEntry> =
        withContext(Dispatchers.IO) {
            runCatching { File(context.cacheDir, "live_snaps").deleteRecursively() }
            val dump = PersistentRootShell.exec("dumpsys activity recents", 2200L)
            if (dump.isBlank()) return@withContext RecentsSessionCache.lastTasks

            val pm = context.packageManager
            val rawTasks = parseDumpsysRecents(dump)
            val parsed = ArrayList<RecentTaskEntry>(rawTasks.size)

            for (item in rawTasks) {
                // Skip non-launchable background system stubs
                if (pm.getLaunchIntentForPackage(item.packageName) == null) continue
                val label = runCatching {
                    val info = pm.getApplicationInfo(item.packageName, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(item.packageName.substringAfterLast('.'))

                parsed.add(
                    RecentTaskEntry(
                        taskId = item.taskId,
                        packageName = item.packageName,
                        realActivity = item.componentName,
                        appLabel = label
                    )
                )
            }

            // Batch-sync system snapshots for all parsed taskIds in ONE root shell command
            if (parsed.isNotEmpty()) {
                val mirrorDir = File(context.cacheDir, "sys_snaps").apply { mkdirs() }
                val mirrorPath = sanitizeToken(mirrorDir.absolutePath)
                val idsArg = parsed.joinToString(" ") { it.taskId.toString() }
                val syncScript = """
                    mkdir -p '$mirrorPath'
                    for id in $idsArg; do
                      for src in "/data/system_ce/0/snapshots/${'$'}{id}.jpg" "/data/system_ce/0/snapshots/${'$'}{id}_reduced.jpg" "/data/system_ce/0/recent_images/${'$'}{id}_task_thumbnail.png"; do
                        if [ -f "${'$'}src" ]; then
                          dst="$mirrorPath/${'$'}{id}.img"
                          if [ ! -f "${'$'}dst" ] || [ "${'$'}src" -nt "${'$'}dst" ]; then
                            cp -f "${'$'}src" "${'$'}dst"
                            chmod 644 "${'$'}dst"
                          fi
                          break
                        fi
                      done
                    done
                """.trimIndent()
                PersistentRootShell.exec(syncScript, 2000L)
            }

            RecentsSessionCache.lastTasks = parsed
            parsed
        }

    /**
     * Loads a crisp downsampled preview for [entry] from fast local cache/mirror (no root per card!).
     * Index 0 (the foreground app just swiped from) prefers the cropped live capture;
     * all background tasks prefer mirrored `/data/system_ce/0/snapshots/<taskId>.jpg`.
     */
    suspend fun loadCardPreview(
        context: Context,
        entry: RecentTaskEntry,
        isForegroundIndexZero: Boolean = false,
        targetWidthPx: Int = 720
    ): CachedTaskPreview? = withContext(Dispatchers.IO) {
        // 1. Only use LiveSnapshot for index 0 (the foreground app just swiped from)
        if (isForegroundIndexZero) {
            EphemeralForegroundPreview.get(entry.packageName)?.let { return@withContext it }
        }

        // 2. Prefer /data/system_ce/0/snapshots/<taskId>.jpg mirrored via PersistentRootShell
        val sysFile = File(File(context.cacheDir, "sys_snaps"), "${entry.taskId}.img")
        if (sysFile.exists() && sysFile.length() > 1024L) {
            val cached = RecentsSessionCache.getTaskSnapshot(entry.taskId)
            val diskMod = sysFile.lastModified()
            if (cached != null && diskMod <= RecentsSessionCache.getTaskSnapshotModTime(entry.taskId)) {
                return@withContext cached
            }
            decodeSampledFile(sysFile, targetWidthPx)?.let { bmp ->
                RecentsSessionCache.putTaskSnapshot(entry.taskId, bmp, diskMod)
                RecentsSessionCache.getTaskSnapshot(entry.taskId)?.let { return@withContext it }
            }
        }

        // 3. Cached task snapshot
        RecentsSessionCache.getTaskSnapshot(entry.taskId)?.let { return@withContext it }

        null
    }

    private fun decodeSampledFile(file: File, reqWidth: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= reqWidth) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    }.getOrNull()

    fun switchToTask(context: Context, entry: RecentTaskEntry) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(entry.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            runCatching { context.startActivity(launchIntent) }
        } else {
            val safeComp = entry.realActivity?.let(::sanitizeToken) ?: return
            ioScope.launch {
                PersistentRootShell.exec("am start --activity-reorder-to-front -n '$safeComp'", 1500L)
            }
        }
    }

    suspend fun dismissTask(entry: RecentTaskEntry) = withContext(Dispatchers.IO) {
        RecentsSessionCache.removeTask(entry.taskId, entry.packageName)
        if (EphemeralForegroundPreview.packageName == entry.packageName) EphemeralForegroundPreview.clear()
        val safePkg = sanitizeToken(entry.packageName)
        PersistentRootShell.exec(
            "am stack remove ${entry.taskId} 2>/dev/null; am force-stop '$safePkg'",
            1500L
        )
    }

    suspend fun openInPopupView(context: Context, entry: RecentTaskEntry): Boolean =
        withContext(Dispatchers.IO) {
            val comp = resolveComponent(context, entry) ?: return@withContext false
            val res = PersistentRootShell.exec(
                "am start --windowingMode 5 --activity-reorder-to-front -n '${sanitizeToken(comp)}'",
                1800L
            )
            !res.contains("Error", ignoreCase = true)
        }

    suspend fun openInSplitScreen(context: Context, entry: RecentTaskEntry): Boolean =
        withContext(Dispatchers.IO) {
            val comp = resolveComponent(context, entry)
            if (comp != null) {
                PersistentRootShell.exec(
                    "am start --activity-reorder-to-front -n '${sanitizeToken(comp)}'",
                    1500L
                )
            } else {
                withContext(Dispatchers.Main) { switchToTask(context, entry) }
            }
            delay(280L)
            val toggled = withContext(Dispatchers.Main) {
                AetherGestureAccessibilityService.triggerSplitScreen()
            }
            if (toggled) return@withContext true
            val res = PersistentRootShell.exec(
                "dumpsys activity service SystemUIService WMShell splitscreen moveToSideStage ${entry.taskId} 0",
                1800L
            )
            !res.contains("Error", ignoreCase = true) && !res.contains("Unknown", ignoreCase = true)
        }

    suspend fun pinAppToScreen(context: Context, entry: RecentTaskEntry): Boolean =
        withContext(Dispatchers.IO) {
            val comp = resolveComponent(context, entry)
            PersistentRootShell.exec("settings put system lock_to_app_enabled 1", 1200L)
            if (comp != null) {
                PersistentRootShell.exec(
                    "am start --activity-reorder-to-front -n '${sanitizeToken(comp)}'",
                    1500L
                )
            }
            delay(250L)
            val res = PersistentRootShell.exec("am task lock ${entry.taskId}", 1500L)
            !res.contains("Error", ignoreCase = true)
        }

    fun stopScreenPinningAsync(onComplete: (() -> Unit)? = null) {
        ioScope.launch {
            PersistentRootShell.exec("am task lock stop", 1500L)
            onComplete?.invoke()
        }
    }

    fun quickSwitchAsync(context: Context, direction: Int, currentPkg: String?) {
        ioScope.launch {
            QuickSwitchSession.handleSwipe(context, swipeLeft = direction > 0, foregroundPackage = currentPkg)
        }
    }

    fun openAppInfo(context: Context, packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun resolveComponent(context: Context, entry: RecentTaskEntry): String? {
        if (!entry.realActivity.isNullOrBlank() && entry.realActivity.contains("/")) {
            return entry.realActivity
        }
        return context.packageManager
            .getLaunchIntentForPackage(entry.packageName)
            ?.component
            ?.flattenToShortString()
    }
}
