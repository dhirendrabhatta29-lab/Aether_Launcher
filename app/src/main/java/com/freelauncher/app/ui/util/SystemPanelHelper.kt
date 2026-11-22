package com.freelauncher.app.ui.util

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.view.MotionEvent
import androidx.core.content.ContextCompat

/**
 * Expands Android's Notification Shade or Quick Settings / Control Centre panel.
 * - When the embedded Vector/LSPosed SystemUI hook (AetherShadeHook) is enabled for
 *   com.android.systemui, streams live 1:1 MotionEvents directly into OneUI's
 *   NotificationShadeWindowView for authentic finger-tracked shade pull-down.
 * - Otherwise gracefully falls back to StatusBarManager reflection.
 */
object SystemPanelHelper {

    const val ACTION_SHADE_TOUCH = "com.aether.launcher.ACTION_SHADE_TOUCH"
    const val ACTION_SHADE_PING = "com.aether.launcher.ACTION_SHADE_PING"
    const val ACTION_SHADE_PONG = "com.aether.launcher.ACTION_SHADE_PONG"

    @Volatile
    var isLsposedBridgeActive: Boolean = false
        private set

    fun registerPongListener(context: Context): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == ACTION_SHADE_PONG) {
                    isLsposedBridgeActive = true
                }
            }
        }
        try {
            val filter = IntentFilter(ACTION_SHADE_PONG)
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        } catch (_: Throwable) {}
        pingLsposedBridge(context)
        return receiver
    }

    fun pingLsposedBridge(context: Context) {
        try {
            val intent = Intent(ACTION_SHADE_PING).apply {
                setPackage("com.android.systemui")
            }
            context.sendBroadcast(intent)
        } catch (_: Throwable) {}
    }

    fun sendShadeTouch(context: Context, action: Int, x: Float, y: Float) {
        try {
            val intent = Intent(ACTION_SHADE_TOUCH).apply {
                setPackage("com.android.systemui")
                putExtra("ev_action", action)
                putExtra("ev_x", x)
                putExtra("ev_y", y)
            }
            context.sendBroadcast(intent)
        } catch (_: Throwable) {}
    }

    fun sendShadeCancel(context: Context, x: Float, y: Float) {
        sendShadeTouch(context, MotionEvent.ACTION_CANCEL, x, y)
    }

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
