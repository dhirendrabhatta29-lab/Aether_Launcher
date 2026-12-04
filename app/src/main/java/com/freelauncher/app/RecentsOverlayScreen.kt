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
    onUpdateBlurRadius: (Int) -> Unit,
    onRegisterBackHandler: (() -> Boolean) -> Unit,
    dismiss: () -> Unit
) {
    val context = LocalContext.current
    val tasks = remember { mutableStateListOf<com.freelauncher.app.data.service.RecentTaskEntry>().apply { addAll(RecentsSessionCache.lastTasks) } }
    var lockedPackages by remember { mutableStateOf(PrivilegedRecentsManager.getLockedPackages(overlayContext)) }
    var loading by remember { mutableStateOf(tasks.isEmpty()) }
    var rootAvailable by remember { mutableStateOf(true) }
    var snapshotEpoch by remember { mutableIntStateOf(0) }
    var childBackHandler by remember { mutableStateOf<() -> Boolean>({ false }) }
    val prefs = remember { overlayContext.getSharedPreferences("aether_boot_snapshot", Context.MODE_PRIVATE) }
    val layoutStyle = remember { RecentsLayoutStyle.fromId(prefs.getString("recents_layout_style", RecentsLayoutStyle.IOS_STACK.id)) }
    val scrollSpeed = remember { RecentsScrollSpeed.fromId(prefs.getString("recents_scroll_speed", RecentsScrollSpeed.NORMAL.id)) }

    SideEffect { onRegisterBackHandler { childBackHandler() } }
    LaunchedEffect(Unit) {
        val fresh = PrivilegedRecentsManager.fetchRecentTasksAndSyncSnapshots(overlayContext)
        if (fresh.isEmpty()) {
            val (hasRoot, _) = PrivilegedRecentsManager.testRootAndSnapshots()
            rootAvailable = hasRoot
        } else {
            rootAvailable = true
            tasks.clear()
            tasks.addAll(fresh)
            RecentsSessionCache.lastTasks = fresh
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
            onRegisterBackHandler = { childBackHandler = it },
            onBackgroundTap = dismiss,
            onSelectTask = { task ->
                LauncherHaptics.playClick(context)
                dismiss()
                PrivilegedRecentsManager.switchToTask(overlayContext, task)
            },
            onToggleLockInRecents = { task ->
                LauncherHaptics.playTick(context)
                lockedPackages = PrivilegedRecentsManager.setPackageLocked(overlayContext, task.packageName, task.packageName !in lockedPackages)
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
