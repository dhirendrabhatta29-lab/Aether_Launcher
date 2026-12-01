package com.freelauncher.app.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.freelauncher.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URL

@Composable
fun AppUpdateCard() {
    val context = LocalContext.current
    val updateScope = rememberCoroutineScope()
    var updateStatus by remember { mutableStateOf("Check GitHub for the latest release") }
    var updateApk by remember { mutableStateOf<File?>(null) }
    var updateBusy by remember { mutableStateOf(false) }

    fun installDownloadedUpdate(file: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                updateStatus = "Allow installs, then tap Install update"
                return
            }
            val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (error: Exception) {
            updateStatus = "Could not open installer: ${error.localizedMessage ?: "unknown error"}"
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("App updates", style = MaterialTheme.typography.titleMedium)
            Text(updateStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                enabled = !updateBusy,
                onClick = {
                    val downloaded = updateApk?.takeIf { it.exists() }
                    if (downloaded != null) {
                        installDownloadedUpdate(downloaded)
                    } else {
                        updateBusy = true
                        updateStatus = "Checking latest release…"
                        updateScope.launch {
                            try {
                                val (assetUrl, releaseVersion) = withContext(Dispatchers.IO) {
                                    val connection = URL("https://api.github.com/repos/dhirendrabhatta29-lab/Aether_Launcher/releases/latest").openConnection()
                                    connection.setRequestProperty("Accept", "application/vnd.github+json")
                                    connection.setRequestProperty("User-Agent", "Aether-Launcher")
                                    connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                                    connection.connectTimeout = 15000
                                    connection.readTimeout = 20000
                                    val release = JSONObject(connection.getInputStream().bufferedReader().use { it.readText() })
                                    val asset = release.getJSONArray("assets").let { assets ->
                                        val assetObjects = (0 until assets.length()).map { assets.getJSONObject(it) }
                                        val selectedName = pickReleaseApkAssetName(assetObjects.map { it.optString("name") })
                                        assetObjects.firstOrNull { it.optString("name") == selectedName }
                                    } ?: error("No release APK asset found in the latest release")
                                    asset.getString("browser_download_url") to release.optString("tag_name").removePrefix("v")
                                }
                                val current = BuildConfig.VERSION_NAME.split('.').mapNotNull { it.toIntOrNull() }
                                val latest = releaseVersion.split('.').mapNotNull { it.toIntOrNull() }
                                val newer = latest.zip(current).firstOrNull { (a, b) -> a != b }?.let { it.first > it.second }
                                    ?: (latest.size > current.size)
                                if (!newer) {
                                    updateStatus = "You’re up to date (v${BuildConfig.VERSION_NAME})"
                                } else {
                                    updateStatus = "Downloading v$releaseVersion…"
                                    val file = withContext(Dispatchers.IO) {
                                        val output = File(context.cacheDir, "aether-update.apk")
                                        URL(assetUrl).openStream().use { input -> output.outputStream().use(input::copyTo) }
                                        output
                                    }
                                    updateApk = file
                                    updateStatus = "v$releaseVersion downloaded. Ready to install."
                                }
                            } catch (error: Exception) {
                                updateStatus = "Update check failed: ${error.localizedMessage ?: "network error"}"
                            } finally {
                                updateBusy = false
                            }
                        }
                    }
                }
            ) {
                Text(if (updateApk?.exists() == true) "Install update" else "Check for updates")
            }
        }
    }
}

internal fun pickReleaseApkAssetName(assetNames: List<String>): String? {
    val apks = assetNames.filter { it.endsWith(".apk", ignoreCase = true) }
    if (apks.isEmpty()) return null
    return apks.firstOrNull { it.equals("app-release.apk", ignoreCase = true) }
        ?: apks.firstOrNull { it.contains("release", ignoreCase = true) }
        ?: apks.firstOrNull { !it.contains("debug", ignoreCase = true) }
        ?: apks.firstOrNull()
}
