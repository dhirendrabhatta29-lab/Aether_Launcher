package com.freelauncher.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.service.HtmlWidgetItem
import com.freelauncher.app.data.service.HtmlWidgetStore
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.viewmodel.LauncherUiState

@Composable
fun HtmlWidgetsSettingsContent(
    installedApps: List<AppItem>
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        HtmlWidgetStore.ensureLoaded(context)
    }
    val htmlWidgets by HtmlWidgetStore.widgets.collectAsState()

    var editingItem by remember { mutableStateOf<HtmlWidgetItem?>(null) }
    var appPickerTargetId by remember { mutableStateOf<String?>(null) }

    val importHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    val fileName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Imported HTML"
                    editingItem = HtmlWidgetItem(
                        id = "",
                        name = fileName,
                        htmlCode = text,
                        showInSelector = true
                    )
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Could not read HTML file", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val previewState = remember { LauncherUiState() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        MaterialYouCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, OrionScallopShape(6)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Code,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ginko HTML Widgets",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Write or import HTML/CSS/JS widgets with --sys-* tokens & assign tap-to-open apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            editingItem = HtmlWidgetItem(
                                id = "",
                                name = "Custom HTML Widget",
                                htmlCode = """
                                    <div style="height:100%;width:100%;padding:16px;border-radius:var(--sys-widget-radius);background:var(--sys-surface-container-high);color:var(--sys-on-surface);display:flex;flex-direction:column;justify-content:center;border:1px solid var(--sys-outline-variant);">
                                      <div style="font-size:18px;font-weight:700;">Hello Aether</div>
                                      <div data-widget-value="time" style="font-size:13px;color:var(--sys-primary);margin-top:4px;">--:--</div>
                                    </div>
                                """.trimIndent(),
                                showInSelector = true
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Widget")
                    }

                    OutlinedButton(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            importHtmlLauncher.launch(arrayOf("text/html", "text/plain", "*/*"))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import .html")
                    }
                }
            }
        }

        if (htmlWidgets.isEmpty()) {
            MaterialYouCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No HTML widgets yet. Tap \"New Widget\" or \"Import .html\" above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        } else {
            htmlWidgets.forEach { item ->
                val appName = remember(item.launchAppPackage, installedApps) {
                    if (item.launchAppPackage.isBlank()) "None (Interactive HTML)"
                    else installedApps.firstOrNull { it.packageName == item.launchAppPackage }?.label ?: item.launchAppPackage
                }

                MaterialYouCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (item.showInSelector) "Visible in Widget Selector" else "Hidden from Widget Selector",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.showInSelector) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                )
                            }
                            Switch(
                                checked = item.showInSelector,
                                onCheckedChange = { checked ->
                                    LauncherHaptics.playClick(context)
                                    HtmlWidgetStore.setShowInSelector(context, item.id, checked)
                                }
                            )
                        }

                        // Live miniature preview
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
                        ) {
                            HtmlWidgetCard(
                                item = item,
                                state = previewState,
                                heightDp = 112,
                                isPreview = true
                            )
                        }

                        // Tap-to-open App selector row
                        Surface(
                            onClick = {
                                LauncherHaptics.playClick(context)
                                appPickerTargetId = item.id
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.OpenInNew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "App Opened on Tap",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(
                                            text = appName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = "Choose",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    editingItem = item
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit HTML")
                            }
                            OutlinedButton(
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    HtmlWidgetStore.delete(context, item.id)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // HTML Editor Dialog
    editingItem?.let { target ->
        HtmlWidgetEditorDialog(
            initial = target,
            previewState = previewState,
            onDismiss = { editingItem = null },
            onSave = { saved ->
                HtmlWidgetStore.upsert(context, saved)
                editingItem = null
            }
        )
    }

    // App Picker Dialog
    appPickerTargetId?.let { targetId ->
        val currentPkg = htmlWidgets.firstOrNull { it.id == targetId }?.launchAppPackage.orEmpty()
        HtmlWidgetAppPickerDialog(
            installedApps = installedApps,
            selectedPackage = currentPkg,
            onSelect = { pkg ->
                HtmlWidgetStore.setLaunchApp(context, targetId, pkg)
                appPickerTargetId = null
            },
            onDismiss = { appPickerTargetId = null }
        )
    }
}

@Composable
private fun HtmlWidgetEditorDialog(
    initial: HtmlWidgetItem,
    previewState: LauncherUiState,
    onDismiss: () -> Unit,
    onSave: (HtmlWidgetItem) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial.name) }
    var htmlCode by remember(initial) { mutableStateOf(initial.htmlCode) }
    var showLivePreview by remember { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initial.id.isBlank()) "Create HTML Widget" else "Edit HTML Widget",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Widget Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = showLivePreview,
                        onClick = { showLivePreview = !showLivePreview },
                        label = { Text(if (showLivePreview) "Preview On" else "Preview Off", fontSize = 11.5.sp) }
                    )
                    listOf(
                        "--sys-primary" to "var(--sys-primary)",
                        "Time" to "<span data-widget-value=\"time\"></span>",
                        "Battery" to "<span data-widget-value=\"battery\"></span>",
                        "BS Date" to "<span data-widget-value=\"bsDate\"></span>"
                    ).forEach { (chipLabel, snippet) ->
                        AssistChip(
                            onClick = { htmlCode = "$htmlCode\n$snippet" },
                            label = { Text("+ $chipLabel", fontSize = 11.sp) }
                        )
                    }
                }

                if (showLivePreview) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(22.dp))
                    ) {
                        HtmlWidgetCard(
                            item = initial.copy(name = name, htmlCode = htmlCode),
                            state = previewState,
                            heightDp = 116,
                            isPreview = true
                        )
                    }
                }

                OutlinedTextField(
                    value = htmlCode,
                    onValueChange = { htmlCode = it },
                    label = { Text("HTML / CSS / JS") },
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            onSave(initial.copy(name = name, htmlCode = htmlCode))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Widget")
                    }
                }
            }
        }
    }
}

@Composable
private fun HtmlWidgetAppPickerDialog(
    installedApps: List<AppItem>,
    selectedPackage: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(installedApps, query) {
        val q = query.trim()
        val sorted = installedApps.sortedBy { it.label.lowercase() }
        if (q.isBlank()) sorted
        else sorted.filter { it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.76f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Tap Action App",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search installed apps...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item(key = "none_option") {
                        Surface(
                            onClick = { onSelect("") },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selectedPackage.isBlank()) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("None (Interactive HTML)", fontWeight = FontWeight.Medium)
                                if (selectedPackage.isBlank()) {
                                    Text("Active", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    items(filtered, key = { it.packageName }) { app ->
                        val isSelected = app.packageName == selectedPackage
                        Surface(
                            onClick = { onSelect(app.packageName) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Text("Selected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
