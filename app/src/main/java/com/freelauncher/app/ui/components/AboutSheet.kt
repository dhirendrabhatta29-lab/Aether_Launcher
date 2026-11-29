package com.freelauncher.app.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.BuildConfig
import com.freelauncher.app.R
import com.freelauncher.app.ui.util.LauncherHaptics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val updateScope = rememberCoroutineScope()
    var updateStatus by remember { mutableStateOf("Check GitHub for the latest release") }
    var updateApk by remember { mutableStateOf<File?>(null) }
    var updateBusy by remember { mutableStateOf(false) }

    fun installDownloadedUpdate(file: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
            })
            updateStatus = "Allow installs, then tap Install update"
            return
        }
        val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(40.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            )
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header with Back / Close Button
            item(key = "about_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "ABOUT",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_about_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close About",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // App Title, Version & Pitch
            item(key = "about_app_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            android.widget.ImageView(ctx).apply {
                                setImageDrawable(ctx.packageManager.getApplicationIcon(ctx.packageName))
                            }
                        },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    Text(
                        text = "Aether Launcher • v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "A calm, glassmorphic Android launcher with spatial pages, Scribble Search, Nepali news feeds, and usage-aware Quick Access.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 22.sp,
                            letterSpacing = 0.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }

            item(key = "about_app_update") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("App updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                                                val connection = URL("https://api.github.com/repos/dhirendrabhatta29-lab/noma-Launcher-private/releases/latest").openConnection()
                                                connection.setRequestProperty("Accept", "application/vnd.github+json")
                                                connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                                                connection.connectTimeout = 15000
                                                connection.readTimeout = 20000
                                                val release = JSONObject(connection.getInputStream().bufferedReader().use { it.readText() })
                                                val asset = release.getJSONArray("assets").let { assets ->
                                                    (0 until assets.length()).map { assets.getJSONObject(it) }
                                                        .firstOrNull { it.optString("name") == "app-release.apk" }
                                                } ?: error("No app-release.apk asset in the latest release")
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

            // Group 1: Support & Donations
            item(key = "about_group_support") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = androidx.compose.foundation.BorderStroke(
                        0.75.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        AboutActionItem(
                            icon = Icons.Outlined.Code,
                            title = "Source & Releases",
                            subtitle = "github.com/dhirendrabhatta29-lab/noma-Launcher-private/releases",
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onOpenUrl("https://github.com/dhirendrabhatta29-lab/noma-Launcher-private/releases")
                            }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                        AboutActionItem(
                            icon = Icons.Outlined.Groups,
                            title = "Upstream NOMA Launcher",
                            subtitle = "github.com/amalsnair535/noma-Launcher",
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onOpenUrl("https://github.com/amalsnair535/noma-Launcher")
                            }
                        )
                    }
                }
            }

            // Group 2: Legal & Open Source
            item(key = "about_group_legal") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = androidx.compose.foundation.BorderStroke(
                        0.75.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        AboutActionItem(
                            icon = Icons.AutoMirrored.Outlined.Article,
                            title = "Privacy Policy",
                            subtitle = "Our commitment to your data",
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onOpenUrl("https://raw.githubusercontent.com/amalsnair535/free-launcher/main/privacy_policy.md")
                            }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                        AboutActionItem(
                            icon = Icons.Outlined.Code,
                            title = "Open Source Libraries",
                            subtitle = "Check out software licenses",
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onOpenUrl("https://github.com/amalsnair535/free-launcher")
                            }
                        )
                    }
                }
            }

            // Group 3: Bug Reports & Feedback
            item(key = "about_group_feedback") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = androidx.compose.foundation.BorderStroke(
                        0.75.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        AboutActionItem(
                            icon = Icons.Outlined.BugReport,
                            title = "Report a Bug",
                            subtitle = "Tell us what's broken",
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onOpenUrl("mailto:amalsnair535@gmail.com?subject=.noma%20Bug%20Report")
                            }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                        AboutActionItem(
                            icon = Icons.Outlined.Lightbulb,
                            title = "Suggest a Feature",
                            subtitle = "What should we build next?",
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onOpenUrl("mailto:amalsnair535@gmail.com?subject=.noma%20Feature%20Suggestion")
                            }
                        )
                    }
                }
            }

            // Footer
            item(key = "about_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Built with ❤️ in India",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        ),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutActionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
            contentDescription = "Open Link",
            tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp)
        )
    }
}
