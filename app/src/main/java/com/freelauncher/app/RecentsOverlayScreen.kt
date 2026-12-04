package com.freelauncher.app

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.freelauncher.app.data.service.PrivilegedRecentsManager
import com.freelauncher.app.data.service.RecentsLayoutStyle
import com.freelauncher.app.data.service.RecentsScrollSpeed
import com.freelauncher.app.data.service.RecentsSessionCache
import com.freelauncher.app.data.service.RecentTaskEntry
import com.freelauncher.app.service.AetherGestureAccessibilityService
import com.freelauncher.app.data.service.openInCompactPopupView
import com.freelauncher.app.ui.theme.FreeLauncherTheme
import com.freelauncher.app.ui.theme.LauncherFont
import com.freelauncher.app.ui.theme.LauncherThemeMode
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RecentsOverlayScreen(
    overlayContext: Context,
    foregroundPackage: String?,
    layoutStyle: RecentsLayoutStyle,
    scrollSpeed: RecentsScrollSpeed,
    initialLockedPackages: Set<String>,
    onToggleLockPackage: (String) -> Set<String>,
    onUpdateBlurRadius: (Int) -> Unit,
    onRegisterBackHandler: (() -> Boolean) -> Unit,
    dismiss: () -> Unit
) {
    val context = LocalContext.current
    val tasks = remember(foregroundPackage) {
        mutableStateListOf<com.freelauncher.app.data.service.RecentTaskEntry>().apply {
            val cached = RecentsSessionCache.lastTasks
            addAll(if (foregroundPackage == null) cached else cached.sortedBy { if (it.packageName == foregroundPackage) 0 else 1 })
        }
    }
    var lockedPackages by remember(initialLockedPackages) { mutableStateOf(initialLockedPackages) }
    var loading by remember { mutableStateOf(tasks.isEmpty()) }
    var rootAvailable by remember { mutableStateOf(true) }
    var snapshotEpoch by remember { mutableIntStateOf(0) }
    var childBackHandler by remember { mutableStateOf<() -> Boolean>({ false }) }

    SideEffect { onRegisterBackHandler { childBackHandler() } }
    LaunchedEffect(Unit) {
        val fresh = PrivilegedRecentsManager.fetchRecentTasksAndSyncSnapshots(overlayContext)
        if (fresh.isEmpty()) {
            val (hasRoot, _) = PrivilegedRecentsManager.testRootAndSnapshots()
            rootAvailable = hasRoot
        } else {
            rootAvailable = true
            tasks.clear()
            val ordered = if (foregroundPackage == null) fresh else fresh.sortedBy { if (it.packageName == foregroundPackage) 0 else 1 }
            tasks.addAll(ordered)
            RecentsSessionCache.lastTasks = ordered
            snapshotEpoch++
        }
        loading = false
    }

    FreeLauncherTheme(themeMode = LauncherThemeMode.OLED_BLACK, launcherFont = LauncherFont.MINIMAL_SANS) {
        RecentsScreen(
            tasks = tasks,
            lockedPackages = lockedPackages,
            isLoading = loading,
            rootAvailable = rootAvailable,
            layoutStyle = layoutStyle,
            scrollSpeed = scrollSpeed,
            snapshotSyncEpoch = snapshotEpoch,
            focusPrevious = false,
            onUpdateBlurRadius = onUpdateBlurRadius,
            onSaveScreenshot = { entry, bitmap ->
                AetherGestureAccessibilityService.bridge?.onTakeScreenshot(overlayContext, entry, bitmap)
                    ?: saveBitmapToScreenshots(overlayContext, bitmap, entry.appLabel)
            },
            onRegisterBackHandler = { childBackHandler = it },
            onBackgroundTap = dismiss,
            onSelectTask = { task ->
                LauncherHaptics.playClick(context)
                dismiss()
                PrivilegedRecentsManager.switchToTask(overlayContext, task)
            },
            onToggleLockInRecents = { task ->
                LauncherHaptics.playTick(context)
                lockedPackages = onToggleLockPackage(task.packageName)
            },
            onPinToScreen = { task ->
                dismiss()
                PrivilegedRecentsManager.ioScope.launch {
                    val success = PrivilegedRecentsManager.pinAppToScreen(overlayContext, task)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(overlayContext, if (success) "App pinned. Swipe up & hold (or hold Vol+ & Vol-) to unpin." else "Couldn't pin app to screen", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onOpenInSplitScreen = { task ->
                dismiss()
                PrivilegedRecentsManager.ioScope.launch {
                    if (!PrivilegedRecentsManager.openInSplitScreen(overlayContext, task)) withContext(Dispatchers.Main) {
                        Toast.makeText(overlayContext, "Couldn't open in split screen", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onOpenInPopupView = { task ->
                dismiss()
                PrivilegedRecentsManager.ioScope.launch {
                    if (!openInCompactPopupView(overlayContext, task)) withContext(Dispatchers.Main) {
                        Toast.makeText(overlayContext, "App doesn't support pop-up view", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismissTask = { task ->
                tasks.removeAll { it.taskId == task.taskId }
                PrivilegedRecentsManager.ioScope.launch { PrivilegedRecentsManager.dismissTask(task) }
                if (tasks.isEmpty()) dismiss()
            }
        )
    }
}
