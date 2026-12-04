package com.freelauncher.app.service

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import com.freelauncher.app.saveBitmapToScreenshots
import com.freelauncher.app.data.service.GestureBarConfig
import com.freelauncher.app.data.service.GestureBarConfigPrefs
import com.freelauncher.app.data.service.PrivilegedRecentsManager
import com.freelauncher.app.data.service.RecentsLayoutStyle
import com.freelauncher.app.data.service.RecentsScrollSpeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AetherRecentsBridgeImpl : AetherGestureAccessibilityService.Bridge {
    private const val SETTINGS = "aether_boot_snapshot"

    override fun loadGestureConfig(context: Context): GestureBarConfig = GestureBarConfigPrefs.load(context)

    override fun loadLayoutStyle(context: Context): RecentsLayoutStyle =
        RecentsLayoutStyle.fromId(context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE)
            .getString("recents_layout_style", RecentsLayoutStyle.IOS_STACK.id))

    override fun loadScrollSpeed(context: Context): RecentsScrollSpeed =
        RecentsScrollSpeed.fromId(context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE)
            .getString("recents_scroll_speed", RecentsScrollSpeed.NORMAL.id))

    override fun loadLockedPackages(context: Context): Set<String> =
        PrivilegedRecentsManager.getLockedPackages(context)

    override fun toggleLockedPackage(context: Context, packageName: String): Set<String> =
        PrivilegedRecentsManager.setPackageLocked(
            context,
            packageName,
            packageName !in PrivilegedRecentsManager.getLockedPackages(context)
        )

    override suspend fun onTakeScreenshot(
        context: Context,
        entry: com.freelauncher.app.data.service.RecentTaskEntry,
        bitmap: Bitmap
    ): android.net.Uri? {
        val uri = saveBitmapToScreenshots(context, bitmap, entry.appLabel)
        withContext(Dispatchers.Main) {
            Toast.makeText(context, if (uri != null) "Screenshot saved" else "Failed to save screenshot", Toast.LENGTH_SHORT).show()
        }
        return uri
    }
}
