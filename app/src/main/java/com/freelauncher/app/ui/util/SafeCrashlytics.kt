package com.freelauncher.app.ui.util

import android.content.Context
import android.util.Log

object SafeCrashlytics {
    private const val TAG = "SafeCrashlytics"

    fun logException(context: Context?, throwable: Throwable) {
        Log.e(TAG, "Logged exception: ${throwable.message}", throwable)
    }

    fun logException(throwable: Throwable) {
        Log.e(TAG, "Logged exception: ${throwable.message}", throwable)
    }
}
