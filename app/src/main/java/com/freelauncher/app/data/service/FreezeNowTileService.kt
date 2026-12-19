package com.freelauncher.app.data.service

import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.freelauncher.app.ui.util.RootPowerToolkit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Quick Settings Tile for Smart Freeze (#16).
 * Counts thawed candidate packages stored in `aether_freeze_prefs` and batch-freezes them
 * via root (`pm disable-user --user 0`), skipping the launcher itself.
 */
class FreezeNowTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        const val PREFS_NAME = "aether_freeze_prefs"
        const val KEY_CANDIDATES = "smart_freeze_candidates"

        fun getCandidates(context: Context): Set<String> =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getStringSet(KEY_CANDIDATES, emptySet())
                ?.toSet()
                ?: emptySet()

        fun toggleCandidate(context: Context, packageName: String): Boolean {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val next = getCandidates(context).toMutableSet()
            val added = if (packageName in next) {
                next.remove(packageName)
                false
            } else {
                next.add(packageName)
                true
            }
            prefs.edit().putStringSet(KEY_CANDIDATES, next).apply()
            return added
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val candidates = getCandidates(this)
        scope.launch {
            val disabled = RootPowerToolkit.getDisabledPackages()
            val thawedCount = candidates.count { it !in disabled }
            withContext(Dispatchers.Main) {
                tile.label = if (candidates.isEmpty()) "Freeze Now" else "Freeze ($thawedCount)"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = if (thawedCount > 0) "$thawedCount active" else "All frozen"
                }
                tile.state = if (thawedCount > 0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                tile.updateTile()
            }
        }
    }

    override fun onClick() {
        super.onClick()
        val candidates = getCandidates(this).filter { it != packageName }
        if (candidates.isEmpty()) {
            Toast.makeText(this, "No Smart Freeze apps selected in Aether Settings", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            var count = 0
            for (pkg in candidates) {
                if (RootPowerToolkit.freezeApp(pkg)) count++
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    this@FreezeNowTileService,
                    if (count > 0) "Froze $count app(s)" else "Root permission required to freeze apps",
                    Toast.LENGTH_SHORT
                ).show()
            }
            refreshTile()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
