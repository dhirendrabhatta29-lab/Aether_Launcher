package com.freelauncher.app

import android.app.Application
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.freelauncher.app.data.service.RenderedIconCache

class LauncherApplication : Application() {

    companion object {
        private const val TAG = "LauncherApplication"
        private const val CRASH_PREFS = "aether_crash_diag"
        private const val KEY_LAST_CRASH = "last_crash_trace"
        private const val KEY_STARTUP_CRASH_TS_1 = "startup_crash_ts_1"
        private const val KEY_STARTUP_CRASH_TS_2 = "startup_crash_ts_2"
        private const val KEY_SAFE_MODE = "safe_mode_active"
        private const val STARTUP_WINDOW_MS = 15_000L
        private const val CONSECUTIVE_WINDOW_MS = 30_000L

        @Volatile
        var processStartElapsedMs: Long = 0L

        fun getLastCrashTrace(context: Context): String? {
            return context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LAST_CRASH, null)
        }

        fun clearLastCrashTrace(context: Context) {
            context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_CRASH)
                .apply()
        }

        fun isSafeModeActive(context: Context): Boolean {
            return context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_SAFE_MODE, false)
        }

        fun exitSafeMode(context: Context) {
            context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SAFE_MODE, false)
                .remove(KEY_STARTUP_CRASH_TS_1)
                .remove(KEY_STARTUP_CRASH_TS_2)
                .apply()
        }
    }

    override fun onCreate() {
        super.onCreate()
        processStartElapsedMs = SystemClock.elapsedRealtime()
        RenderedIconCache.configureForDevice(this, autoOptimize = true)
        setupGlobalExceptionHandler()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        RenderedIconCache.onTrimMemory(level)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        RenderedIconCache.clear()
    }

    private fun isDeadSystemThrowable(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 12) {
            val name = current.javaClass.name
            if (name == "android.os.DeadSystemException" || name == "android.os.DeadSystemRuntimeException") {
                return true
            }
            current = current.cause
            depth++
        }
        return false
    }

    private fun setupGlobalExceptionHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (thread.name != "main" && isDeadSystemThrowable(throwable)) {
                Log.w(TAG, "Ignoring transient DeadSystemException on background thread ${thread.name}", throwable)
                return@setDefaultUncaughtExceptionHandler
            }
            Log.e(TAG, "Uncaught exception on thread ${thread.name}", throwable)
            try {
                val trace = Log.getStackTraceString(throwable)
                val prefs = getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                val nowWall = System.currentTimeMillis()
                val elapsedSinceStart = SystemClock.elapsedRealtime() - processStartElapsedMs
                val ed = prefs.edit().putString(KEY_LAST_CRASH, "Thread: ${thread.name}\n$trace")
                if (elapsedSinceStart in 0..STARTUP_WINDOW_MS) {
                    val prevTs = prefs.getLong(KEY_STARTUP_CRASH_TS_2, 0L)
                    ed.putLong(KEY_STARTUP_CRASH_TS_1, prevTs)
                    ed.putLong(KEY_STARTUP_CRASH_TS_2, nowWall)
                    if (prevTs > 0L && (nowWall - prevTs) <= CONSECUTIVE_WINDOW_MS) {
                        ed.putBoolean(KEY_SAFE_MODE, true)
                    }
                }
                ed.commit()
            } catch (_: Exception) {}
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }
}
