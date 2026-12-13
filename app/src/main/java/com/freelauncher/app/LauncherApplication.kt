package com.freelauncher.app

import android.app.Application
import android.content.Context
import android.util.Log

class LauncherApplication : Application() {

    companion object {
        private const val TAG = "LauncherApplication"
        private const val CRASH_PREFS = "aether_crash_diag"
        private const val KEY_LAST_CRASH = "last_crash_trace"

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
    }

    override fun onCreate() {
        super.onCreate()
        setupGlobalExceptionHandler()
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
                getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAST_CRASH, "Thread: ${thread.name}\n$trace")
                    .commit()
            } catch (_: Exception) {}
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }
}
