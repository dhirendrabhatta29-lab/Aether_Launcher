package com.freelauncher.app.ui.util

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.net.TrafficStats
import android.os.BatteryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

data class SystemTelemetrySnapshot(
    val batteryTempC: Float = 0f,
    val batteryWatts: Float = 0f,
    val batteryCurrentMa: Int = 0,
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 8f,
    val downloadKbps: Float = 0f,
    val uploadKbps: Float = 0f,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 128f,
    val cpuFreqMhz: Int = 0,
    val uptimeFormatted: String = "0h 0m"
)

data class RootQuickCommand(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: List<String>,
    val shellCommand: String? = null,
    val isFlashlightToggle: Boolean = false
)

/**
 * Root & Hardware Telemetry Toolkit for Aether v6.3 (KernelSU / Magisk / APatch).
 * All shell commands execute asynchronously on Dispatchers.IO with safe fallbacks.
 */
object RootPowerToolkit {

    private var flashlightOn = false
    private var lastRxBytes = -1L
    private var lastTxBytes = -1L
    private var lastTrafficTimeMs = 0L

    val QUICK_COMMANDS: List<RootQuickCommand> = listOf(
        RootQuickCommand("wifi_on", "Wi-Fi: Turn On", "Root instant toggle (svc wifi enable)", listOf("wifi", "wi-fi", "internet", "on"), "svc wifi enable"),
        RootQuickCommand("wifi_off", "Wi-Fi: Turn Off", "Root instant toggle (svc wifi disable)", listOf("wifi", "wi-fi", "internet", "off"), "svc wifi disable"),
        RootQuickCommand("bt_on", "Bluetooth: Turn On", "Root instant toggle (svc bluetooth enable)", listOf("bt", "bluetooth", "on"), "svc bluetooth enable"),
        RootQuickCommand("bt_off", "Bluetooth: Turn Off", "Root instant toggle (svc bluetooth disable)", listOf("bt", "bluetooth", "off"), "svc bluetooth disable"),
        RootQuickCommand("dnd_on", "Do Not Disturb: On", "Silence notifications immediately", listOf("dnd", "silent", "mute", "focus"), "cmd notification set_dnd priority"),
        RootQuickCommand("dnd_off", "Do Not Disturb: Off", "Restore notifications", listOf("dnd", "unmute", "normal"), "cmd notification set_dnd off"),
        RootQuickCommand("torch", "Toggle Flashlight", "Instant camera LED torch toggle", listOf("torch", "flashlight", "flash", "light"), isFlashlightToggle = true),
        RootQuickCommand("restart_sysui", "Restart SystemUI", "Reload OneUI SystemUI", listOf("systemui", "restart", "reload"), "killall com.android.systemui"),
        RootQuickCommand("sleep_now", "Lock & Sleep Screen", "Biometric-safe hardware power sleep", listOf("sleep", "lock", "screen off"), "input keyevent 26"),
        RootQuickCommand("reboot", "Reboot Device", "Standard system reboot (root)", listOf("reboot", "restart phone"), "svc power reboot"),
        RootQuickCommand("reboot_rec", "Reboot to Recovery", "Boot into Android Recovery (root)", listOf("recovery", "reboot recovery"), "svc power reboot recovery")
    )

    fun searchQuickCommands(query: String): List<RootQuickCommand> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        return QUICK_COMMANDS.filter { cmd ->
            cmd.title.lowercase().contains(q) ||
                cmd.keywords.any { it.contains(q) || q.contains(it) }
        }.take(4)
    }

    suspend fun runRootCommand(command: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun sleepScreenBiometricSafe(context: Context? = null): Boolean {
        return runRootCommand("input keyevent 26")
    }

    suspend fun forceStopApp(packageName: String): Boolean =
        runRootCommand("am force-stop $packageName")

    suspend fun freezeApp(packageName: String): Boolean =
        runRootCommand("pm disable-user --user 0 $packageName")

    suspend fun unfreezeApp(packageName: String): Boolean =
        runRootCommand("pm enable --user 0 $packageName")

    suspend fun getDisabledPackages(): Set<String> = withContext(Dispatchers.IO) {
        try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "pm list packages -d --user 0"))
            val out = process.inputStream.bufferedReader().use { it.readText() }
            if (process.waitFor() != 0) return@withContext emptySet()
            out.lineSequence()
                .mapNotNull { line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("package:")) trimmed.removePrefix("package:").trim() else null
                }
                .filter { it.isNotBlank() }
                .toSet()
        } catch (_: Throwable) {
            emptySet()
        }
    }

    suspend fun isAppFrozen(packageName: String): Boolean =
        packageName in getDisabledPackages()

    suspend fun clearAppCache(packageName: String): Boolean =
        runRootCommand("rm -rf /data/data/$packageName/cache/* /data/user/0/$packageName/cache/* /sdcard/Android/data/$packageName/cache/*")

    suspend fun executeQuickCommand(context: Context, cmd: RootQuickCommand): String {
        if (cmd.isFlashlightToggle) {
            return try {
                val cam = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                val id = cam?.cameraIdList?.firstOrNull()
                if (cam != null && id != null) {
                    flashlightOn = !flashlightOn
                    cam.setTorchMode(id, flashlightOn)
                    if (flashlightOn) "Flashlight turned ON" else "Flashlight turned OFF"
                } else {
                    "Flashlight unavailable"
                }
            } catch (_: Throwable) {
                "Could not toggle flashlight"
            }
        }
        val shell = cmd.shellCommand ?: return "No command"
        val ok = runRootCommand(shell)
        return if (ok) "${cmd.title} executed" else "Root permission required"
    }

    fun readTelemetry(context: Context): SystemTelemetrySnapshot {
        // 1. Battery temp, voltage & current (mA -> W)
        val batteryIntent = try {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Throwable) { null }
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3850) ?: 3850
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val rawCurrent = try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        } catch (_: Throwable) { 0 }
        // Samsung S23 reports uA or mA depending on kernel; normalize to mA
        val currentMa = if (abs(rawCurrent) > 15000) rawCurrent / 1000 else rawCurrent
        val watts = (abs(currentMa) * (voltageMv / 1000f)) / 1000f

        // 2. RAM usage
        val memInfo = ActivityManager.MemoryInfo()
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.getMemoryInfo(memInfo)
        } catch (_: Throwable) {}
        val totalGb = (memInfo.totalMem / (1024f * 1024f * 1024f)).coerceAtLeast(1f)
        val usedGb = ((memInfo.totalMem - memInfo.availMem) / (1024f * 1024f * 1024f)).coerceAtLeast(0f)

        // 3. Live Network Speed (KB/s)
        val now = System.currentTimeMillis()
        val rx = try { TrafficStats.getTotalRxBytes().coerceAtLeast(0L) } catch (_: Throwable) { 0L }
        val tx = try { TrafficStats.getTotalTxBytes().coerceAtLeast(0L) } catch (_: Throwable) { 0L }
        var dlKbps = 0f
        var ulKbps = 0f
        if (lastTrafficTimeMs > 0L && now > lastTrafficTimeMs) {
            val dtSec = (now - lastTrafficTimeMs) / 1000f
            if (dtSec > 0.2f) {
                dlKbps = ((rx - lastRxBytes).coerceAtLeast(0L) / 1024f) / dtSec
                ulKbps = ((tx - lastTxBytes).coerceAtLeast(0L) / 1024f) / dtSec
            }
        }
        lastRxBytes = rx
        lastTxBytes = tx
        lastTrafficTimeMs = now

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0

        // 4. Storage (internal /data)
        var storageTotalGb = 128f
        var storageUsedGb = 0f
        try {
            val stat = android.os.StatFs(android.os.Environment.getDataDirectory().path)
            val totalBytes = stat.blockCountLong * stat.blockSizeLong
            val availBytes = stat.availableBlocksLong * stat.blockSizeLong
            storageTotalGb = (totalBytes / (1024f * 1024f * 1024f)).coerceAtLeast(1f)
            storageUsedGb = ((totalBytes - availBytes) / (1024f * 1024f * 1024f)).coerceAtLeast(0f)
        } catch (_: Throwable) {}

        // 5. CPU Frequency (MHz)
        var cpuMhz = 0
        try {
            val freqFile = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")
            if (freqFile.canRead()) {
                val khz = freqFile.readText().trim().toIntOrNull() ?: 0
                cpuMhz = khz / 1000
            }
        } catch (_: Throwable) {}

        // 6. System Uptime
        val uptimeMins = android.os.SystemClock.elapsedRealtime() / 60_000L
        val upH = uptimeMins / 60L
        val upM = uptimeMins % 60L
        val uptimeStr = "${upH}h ${upM}m"

        return SystemTelemetrySnapshot(
            batteryTempC = tempTenths / 10f,
            batteryWatts = watts,
            batteryCurrentMa = abs(currentMa),
            batteryPercent = batteryPct,
            isCharging = isCharging,
            ramUsedGb = usedGb,
            ramTotalGb = totalGb,
            downloadKbps = dlKbps,
            uploadKbps = ulKbps,
            storageUsedGb = storageUsedGb,
            storageTotalGb = storageTotalGb,
            cpuFreqMhz = cpuMhz,
            uptimeFormatted = uptimeStr
        )
    }

    fun sendHomeStatusBarClockVisibility(context: Context, hideOnHome: Boolean) {
        try {
            val intent = Intent("com.aether.launcher.ACTION_HOME_STATUSBAR_CLOCK").apply {
                setPackage("com.android.systemui")
                putExtra("hide_clock", hideOnHome)
            }
            context.sendBroadcast(intent)
        } catch (_: Throwable) {}
    }

    /**
     * Copies the active system Home wallpaper into app-private cache via root (works on Android 13-16
     * and Samsung One UI where WallpaperManager.getDrawable() throws SecurityException) and decodes
     * a downsampled bitmap for smooth GPU RenderEffect blur dissolves.
     */
    suspend fun loadSystemWallpaperViaRoot(context: Context): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        try {
            val cacheFile = File(context.cacheDir, "aether_sys_wallpaper_blur.jpg")
            val dest = cacheFile.absolutePath
            // Pick the MOST RECENTLY MODIFIED active Home wallpaper (never a stale older wallpaper_assets entry!)
            val cmd = "newest=\$(ls -t /data/system/users/0/wallpaper /data/system/users/0/wallpaper_assets/*/thumbnail.jpg 2>/dev/null | head -n 1); if [ -n \"\$newest\" ] && [ -f \"\$newest\" ]; then cp \"\$newest\" '$dest' && chmod 644 '$dest'; fi"
            val ok = runRootCommand(cmd)
            if (!ok || !cacheFile.exists() || cacheFile.length() == 0L) return@withContext null
            val opts = android.graphics.BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            android.graphics.BitmapFactory.decodeFile(dest, opts)
            val sample = maxOf(1, minOf(opts.outWidth / 540, opts.outHeight / 1080))
            val decodeOpts = android.graphics.BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
            }
            android.graphics.BitmapFactory.decodeFile(dest, decodeOpts)
        } catch (_: Throwable) {
            null
        }
    }
}
