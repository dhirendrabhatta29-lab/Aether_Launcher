package com.freelauncher.app.ui.util

import android.annotation.SuppressLint
import android.content.Context

/**
 * Expands Android's Notification Shade or Quick Settings / Control Centre panel
 * via StatusBarManager reflection.
 */
object SystemPanelHelper {

    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandNotificationsPanel(context: Context) {
        try {
            val statusBarService = context.getSystemService("statusbar") ?: return
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expand = statusBarManager.getMethod("expandNotificationsPanel")
            expand.invoke(statusBarService)
        } catch (_: Throwable) {
        }
    }

    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandQuickSettingsPanel(context: Context) {
        try {
            val statusBarService = context.getSystemService("statusbar") ?: return
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expand = statusBarManager.getMethod("expandSettingsPanel")
            expand.invoke(statusBarService)
        } catch (_: Throwable) {
            expandNotificationsPanel(context)
        }
    }
}
