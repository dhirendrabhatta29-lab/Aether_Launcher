package com.freelauncher.app.ui.screens

import android.app.SearchManager
import android.content.Intent
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.freelauncher.app.ui.util.TrackScrollHaptics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.freelauncher.app.data.models.AllAppsAlignment
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.models.IconDisplayMode
import com.freelauncher.app.data.service.IconPackManager
import com.freelauncher.app.data.service.InstalledAppMatcher
import com.freelauncher.app.data.service.UniversalSearchManager
import com.freelauncher.app.ui.components.AppIcon
import com.freelauncher.app.ui.components.LiquidGlassCard
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.RootPowerToolkit
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

/**
 * Dedicated universal Finder screen launched from the Home Screen Search button or Scribble.
 * Completely isolated from the All Apps drawer (`searchQuery` / `LauncherScreen.ALL_APPS`).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FinderScreen(
    state: LauncherUiState,
    onLaunchApp: (AppItem) -> Unit,
    onLongPressApp: (AppItem) -> Unit,
    onNavigate: (LauncherScreen) -> Unit,
    onFinderQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    iconPackManager: IconPackManager? = null,
    onRequestFinderPermissions: () -> Unit = {},
    onRequestRootAccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val focusRequester = remember { FocusRequester() }
    val effectiveIconPackManager = remember(context, iconPackManager) {
        iconPackManager ?: IconPackManager(context)
    }

    var isInputFocused by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            keyboardController?.hide()
        }
    }

    // Automatically open keyboard cleanly when Finder opens (unless Scribble started the search)
    LaunchedEffect(state.currentScreen, state.isScribbleSearchMode) {
        if (state.currentScreen == LauncherScreen.FINDER && !state.isScribbleSearchMode) {
            isInputFocused = true
            focusRequester.requestFocus()
            delay(120.milliseconds)
            if (state.currentScreen == LauncherScreen.FINDER && !state.isScribbleSearchMode) {
                keyboardController?.show()
            }
        } else {
            isInputFocused = false
            keyboardController?.hide()
        }
    }

    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val isImeVisible = imeBottomPx > 0
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }

    // Auto-close Finder whenever the user launches into an external app/result (#7)
    val finderLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(finderLifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                onFinderQueryChange("")
                onNavigate(LauncherScreen.HOME)
            }
        }
        finderLifecycle.lifecycle.addObserver(observer)
        onDispose { finderLifecycle.lifecycle.removeObserver(observer) }
    }

    BackHandler {
        when {
            isImeVisible -> {
                keyboardController?.hide()
                focusManager.clearFocus()
                isInputFocused = false
            }
            state.finderQuery.isNotBlank() -> {
                onFinderQueryChange("")
            }
            else -> {
                onNavigate(LauncherScreen.HOME)
            }
        }
    }

    val learnedBoosts = remember(state.finderQuery) {
        if (state.finderQuery.isNotBlank()) {
            com.freelauncher.app.data.service.SearchLearningStore.getBoostsForQuery(context, state.finderQuery)
        } else emptyMap()
    }

    val matchingApps = remember(state.installedApps, state.finderQuery, learnedBoosts) {
        if (state.finderQuery.isNotBlank()) {
            InstalledAppMatcher.matchApps(
                installedApps = state.installedApps,
                query = state.finderQuery,
                limit = 100,
                isScribbleSearch = false,
                learnedBoosts = learnedBoosts
            )
        } else {
            emptyList()
        }
    }

    val matchingSettings = remember(state.finderQuery) {
        if (state.finderQuery.isNotBlank()) {
            UniversalSearchManager.searchSettings(state.finderQuery, context = context)
        } else {
            emptyList()
        }
    }

    val matchingRootCommands = remember(state.finderQuery) {
        RootPowerToolkit.searchQuickCommands(state.finderQuery)
    }
    val rootCmdScope = rememberCoroutineScope()
    val finderListState = rememberLazyListState()
    TrackScrollHaptics(finderListState)
    LaunchedEffect(finderListState.isScrollInProgress) {
        if (finderListState.isScrollInProgress) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }
    }

    // Auto-open queries ending with '?' directly in Chrome
    var lastAutoChromeQuery by remember { mutableStateOf("") }
    LaunchedEffect(state.finderQuery) {
        val trimmed = state.finderQuery.trim()
        if (trimmed.length >= 2 && trimmed.endsWith("?") && trimmed != lastAutoChromeQuery) {
            delay(360.milliseconds)
            val latest = state.finderQuery.trim()
            if (latest == trimmed && latest.endsWith("?")) {
                lastAutoChromeQuery = latest
                val searchQuery = latest.dropLast(1).trim().ifBlank { latest }
                LauncherHaptics.playClick(context)
                keyboardController?.hide()
                UniversalSearchManager.openGoogleSearchInChrome(context, searchQuery)
            }
        } else if (!trimmed.endsWith("?")) {
            lastAutoChromeQuery = ""
        }
    }

    val finderImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Box(
        modifier = modifier
            .fillMaxSize()
            .appDrawerTopSwipeToClose(
                isImeVisible = finderImeVisible,
                guardRightRailBelowHeader = false,
                onHideIme = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                },
                onCloseDrawer = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    onFinderQueryChange("")
                    onNavigate(LauncherScreen.HOME)
                }
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .navigationBarsPadding()
            .testTag("finder_screen_root")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Finder Header with Back button directly to Home Screen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 24.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        LauncherHaptics.playClick(context)
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        onFinderQueryChange("")
                        onNavigate(LauncherScreen.HOME)
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Column(
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val headerText = when {
                        state.isScribbleSearchMode && state.finderQuery.isNotBlank() ->
                            state.finderQuery.uppercase(Locale.ROOT)
                        state.finderQuery.isBlank() -> "finder"
                        else -> state.finderQuery.lowercase(Locale.ROOT)
                    }

                    Text(
                        text = headerText,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-0.5).sp,
                            fontSize = 30.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val unitAnswer = evaluateQuickUnitConversion(state.finderQuery)
                    val totalMatches = matchingApps.size +
                        matchingSettings.size +
                        matchingRootCommands.size +
                        state.finderSearchBundle.contacts.size +
                        state.finderSearchBundle.files.size +
                        state.finderSearchBundle.shortcuts.size +
                        state.finderSearchBundle.calendarEvents.size +
                        state.finderSearchBundle.rootResults.size +
                        (if (state.finderSearchBundle.calculatorAnswer != null || unitAnswer != null) 1 else 0)

                    Text(
                        text = if (state.finderQuery.isBlank()) "universal search" else "$totalMatches local results",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                    )
                }
            }

            LazyColumn(
                state = finderListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.finderQuery.isBlank()) {
                    val suggestions = state.mostUsedApps
                        .ifEmpty { state.installedApps.take(8) }
                        .take(8)
                    val suggestionIconMode = if (state.iconDisplayMode == IconDisplayMode.TEXT_ONLY) {
                        IconDisplayMode.ORIGINAL
                    } else {
                        state.iconDisplayMode
                    }
                    if (suggestions.isNotEmpty()) {
                        item(key = "finder_app_suggestions") {
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 22.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "APP SUGGESTIONS",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.1.sp
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    suggestions.chunked(4).forEach { rowApps ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            rowApps.forEach { suggestedApp ->
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .combinedClickable(
                                                            onClick = {
                                                                LauncherHaptics.playClick(context)
                                                                keyboardController?.hide()
                                                                onLaunchApp(suggestedApp)
                                                            },
                                                            onLongClick = {
                                                                LauncherHaptics.playLongPress(context)
                                                                onLongPressApp(suggestedApp)
                                                            }
                                                        )
                                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    AppIcon(
                                                        app = suggestedApp,
                                                        mode = suggestionIconMode,
                                                        iconPackPackage = state.selectedIconPackPackage,
                                                        iconPackManager = effectiveIconPackManager,
                                                        minimalConfig = state.minimalIconPackConfig,
                                                        size = 42.dp
                                                    )
                                                    Text(
                                                        text = suggestedApp.label,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.Medium,
                                                            fontSize = 11.sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            repeat((4 - rowApps.size).coerceAtLeast(0)) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Optional Finder permissions & root prompt banner if missing
                    val perms = state.finderPermissions
                    if (!perms.hasContacts || !perms.hasCalendar || !perms.hasAllFilesAccess) {
                        item(key = "finder_permissions_hint") {
                            LiquidGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        LauncherHaptics.playClick(context)
                                        onRequestFinderPermissions()
                                    },
                                cornerRadius = 18.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Unlock Full Finder Index",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Grant Contacts, Calendar & Files access to search everything",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text(
                                        text = "GRANT",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    if (!state.isRootSearchEnabled) {
                        item(key = "finder_root_hint") {
                            Surface(
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    onRequestRootAccess()
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Enable Root (su) system package search",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = "ROOT",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    item(key = "finder_blank_hint") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Type to search apps, contacts, files, settings, math, web...",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val hasAnyLocalMatch = matchingApps.isNotEmpty() ||
                        matchingSettings.isNotEmpty() ||
                        matchingRootCommands.isNotEmpty() ||
                        state.finderSearchBundle.contacts.isNotEmpty() ||
                        state.finderSearchBundle.files.isNotEmpty() ||
                        state.finderSearchBundle.shortcuts.isNotEmpty() ||
                        state.finderSearchBundle.calendarEvents.isNotEmpty() ||
                        state.finderSearchBundle.rootResults.isNotEmpty() ||
                        state.finderSearchBundle.calculatorAnswer != null

                    if (!hasAnyLocalMatch) {
                        item(key = "finder_empty_state") {
                            Text(
                                text = "No local matches found — try Google or YouTube below",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(top = 28.dp)
                            )
                        }
                    } else {
                        val quickMinusExpense = com.freelauncher.app.data.service.MinusBudgetBridge.parseQuickExpense(state.finderQuery)
                        if (quickMinusExpense != null) {
                            item(key = "finder_minus_quick_expense") {
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            LauncherHaptics.playClick(context)
                                            com.freelauncher.app.data.service.MinusBudgetBridge.openMinusApp(
                                                context = context,
                                                prefillAmount = quickMinusExpense.amount,
                                                prefillNote = quickMinusExpense.label
                                            )
                                            onFinderQueryChange("")
                                        },
                                    cornerRadius = 18.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Log Expense in Minus: -${quickMinusExpense.amount}",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = quickMinusExpense.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Text(
                                            text = "MINUS",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        // One-Tap Root Quick Toggles & System Commands
                        if (matchingRootCommands.isNotEmpty()) {
                            items(matchingRootCommands, key = { "root_cmd_${it.id}" }) { cmd ->
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            LauncherHaptics.playClick(context)
                                            onFinderQueryChange("")
                                            onNavigate(LauncherScreen.HOME)
                                            rootCmdScope.launch {
                                                kotlinx.coroutines.delay(140L)
                                                val msg = RootPowerToolkit.executeQuickCommand(context, cmd)
                                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    cornerRadius = 18.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cmd.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = cmd.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Text(
                                            text = "RUN",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        // Instant Calculator or Unit Conversion Result
                        val calcAnswer = state.finderSearchBundle.calculatorAnswer
                            ?: evaluateQuickUnitConversion(state.finderQuery)
                        if (calcAnswer != null) {
                            item(key = "finder_calculator_card") {
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            LauncherHaptics.playClick(context)
                                            val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                            cb?.setPrimaryClip(android.content.ClipData.newPlainText("Finder Result", calcAnswer))
                                            android.widget.Toast.makeText(context, "Copied $calcAnswer", android.widget.Toast.LENGTH_SHORT).show()
                                        },
                                    cornerRadius = 18.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${state.finderQuery} =",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = calcAnswer,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        FilledTonalButton(
                                            onClick = {
                                                LauncherHaptics.playClick(context)
                                                val plainNumber = calcAnswer.substringBefore(" ")
                                                val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                                cb?.setPrimaryClip(android.content.ClipData.newPlainText("Finder Result", plainNumber))
                                                android.widget.Toast.makeText(context, "Copied $plainNumber", android.widget.Toast.LENGTH_SHORT).show()
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            Text("Copy", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // Ask AI Agent chip row (#3): zero API key handoff to Gemini / ChatGPT / Claude / Copilot
                        val trimmedFinderQ = state.finderQuery.trim()
                        if (trimmedFinderQ.length >= 2) {
                            item(key = "finder_ask_agent_row") {
                                val encQ = android.net.Uri.encode(trimmedFinderQ)
                                val agents = listOf(
                                    Triple("Gemini", "com.google.android.apps.bard", "https://gemini.google.com/app?q=$encQ"),
                                    Triple("ChatGPT", "com.openai.chatgpt", "https://chatgpt.com/?q=$encQ"),
                                    Triple("Claude", "com.anthropic.claude", "https://claude.ai/new?q=$encQ"),
                                    Triple("Copilot", "com.microsoft.copilot", "https://copilot.microsoft.com/?q=$encQ")
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    agents.forEach { (agentName, agentPkg, webUrl) ->
                                        AssistChip(
                                            onClick = {
                                                LauncherHaptics.playClick(context)
                                                val pm = context.packageManager
                                                val appIntent = try {
                                                    val send = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, trimmedFinderQ)
                                                        setPackage(agentPkg)
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    if (send.resolveActivity(pm) != null) send
                                                    else pm.getLaunchIntentForPackage(agentPkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                } catch (_: Throwable) { null }
                                                val target = appIntent ?: Intent(Intent.ACTION_VIEW, android.net.Uri.parse(webUrl)).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                try {
                                                    onFinderQueryChange("")
                                                    onNavigate(LauncherScreen.HOME)
                                                    context.startActivity(target)
                                                } catch (_: Throwable) {
                                                    android.widget.Toast.makeText(context, "Could not open $agentName", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            label = { Text("Ask $agentName", fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }

                        // Matching Apps in a neat, minimal LiquidGlass card
                        if (matchingApps.isNotEmpty()) {
                            item(key = "finder_apps_header") {
                                Text(
                                    text = "APPS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                                )
                            }
                            item(key = "finder_apps_card") {
                                val resultIconMode = if (state.iconDisplayMode == IconDisplayMode.TEXT_ONLY) {
                                    IconDisplayMode.ORIGINAL
                                } else {
                                    state.iconDisplayMode
                                }
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(),
                                    cornerRadius = 20.dp
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        matchingApps.forEachIndexed { idx, app ->
                                            if (idx > 0) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(horizontal = 14.dp),
                                                    thickness = 0.5.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .combinedClickable(
                                                        onClick = {
                                                            LauncherHaptics.playClick(context)
                                                            if (state.finderQuery.isNotBlank()) {
                                                                com.freelauncher.app.data.service.SearchLearningStore.recordSelection(
                                                                    context,
                                                                    state.finderQuery,
                                                                    app.packageName
                                                                )
                                                            }
                                                            keyboardController?.hide()
                                                            onLaunchApp(app)
                                                        },
                                                        onLongClick = {
                                                            LauncherHaptics.playLongPress(context)
                                                            onLongPressApp(app)
                                                        }
                                                    )
                                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                AppIcon(
                                                    app = app,
                                                    mode = resultIconMode,
                                                    iconPackPackage = state.selectedIconPackPackage,
                                                    iconPackManager = effectiveIconPackManager,
                                                    minimalConfig = state.minimalIconPackConfig,
                                                    size = 32.dp
                                                )
                                                Text(
                                                    text = app.label,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Medium
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Matching Contacts
                        if (state.finderSearchBundle.contacts.isNotEmpty()) {
                            item(key = "finder_contacts_header") {
                                Text(
                                    text = "CONTACTS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            items(
                                items = state.finderSearchBundle.contacts,
                                key = { "contact_${it.id}_${it.phoneNumber}" }
                            ) { contact ->
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                val dialIntent = Intent(Intent.ACTION_DIAL, "tel:${contact.phoneNumber}".toUri()).apply {
                                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                }
                                                context.startActivity(dialIntent)
                                            } catch (_: Exception) {}
                                        },
                                    cornerRadius = 16.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = contact.name,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = contact.phoneNumber,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Text(
                                            text = "CALL",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        // Matching App Deep Shortcuts
                        if (state.finderSearchBundle.shortcuts.isNotEmpty()) {
                            item(key = "finder_shortcuts_header") {
                                Text(
                                    text = "APP ACTIONS & SHORTCUTS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            items(
                                items = state.finderSearchBundle.shortcuts,
                                key = { "shortcut_${it.packageName}_${it.id}" }
                            ) { sc ->
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                val launchIntent = context.packageManager.getLaunchIntentForPackage(sc.packageName)
                                                if (launchIntent != null) {
                                                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    context.startActivity(launchIntent)
                                                }
                                            } catch (_: Exception) {}
                                        },
                                    cornerRadius = 16.dp
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = sc.shortLabel,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${sc.appLabel} • ${sc.longLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }

                        // Matching Files & Documents
                        if (state.finderSearchBundle.files.isNotEmpty()) {
                            item(key = "finder_files_header") {
                                Text(
                                    text = "DEVICE FILES & MEDIA",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            val visualMedia = state.finderSearchBundle.files.filter { it.isVisualMedia }
                            if (visualMedia.size >= 2) {
                                item(key = "finder_media_strip") {
                                    androidx.compose.foundation.lazy.LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(visualMedia, key = { "strip_${it.contentUri}_${it.path}" }) { media ->
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 92.dp, height = 116.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable {
                                                        LauncherHaptics.playClick(context)
                                                        keyboardController?.hide()
                                                        if (!UniversalSearchManager.openDeviceFile(context, media)) {
                                                            android.widget.Toast.makeText(context, "No app can open this file", android.widget.Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                            ) {
                                                FinderMediaThumbnail(
                                                    file = media,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                if (media.isVideo) {
                                                    Text(
                                                        text = "▶",
                                                        color = Color.White,
                                                        fontSize = 18.sp,
                                                        modifier = Modifier
                                                            .align(Alignment.Center)
                                                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            items(
                                items = state.finderSearchBundle.files,
                                key = { "file_${it.path}_${it.name}_${it.contentUri}" }
                            ) { fileRes ->
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            LauncherHaptics.playClick(context)
                                            keyboardController?.hide()
                                            if (!UniversalSearchManager.openDeviceFile(context, fileRes)) {
                                                android.widget.Toast.makeText(context, "No app can open this file", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    cornerRadius = 16.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (fileRes.isVisualMedia) {
                                                FinderMediaThumbnail(file = fileRes, modifier = Modifier.fillMaxSize())
                                            } else {
                                                Text(
                                                    text = finderFileBadge(fileRes),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = fileRes.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    if (!fileRes.isDirectory && fileRes.sizeBytes > 0) {
                                                        append(android.text.format.Formatter.formatShortFileSize(context, fileRes.sizeBytes))
                                                        append(" • ")
                                                    }
                                                    append(fileRes.path.substringBeforeLast('/').substringAfterLast('/').ifBlank { fileRes.path })
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = if (fileRes.isDirectory) "BROWSE" else "OPEN",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        // Matching Calendar Events
                        if (state.finderSearchBundle.calendarEvents.isNotEmpty()) {
                            item(key = "finder_calendar_header") {
                                Text(
                                    text = "CALENDAR EVENTS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            items(
                                items = state.finderSearchBundle.calendarEvents,
                                key = { "cal_${it.id}" }
                            ) { cal ->
                                LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 16.dp
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = cal.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (cal.location.isNotBlank()) {
                                            Text(
                                                text = cal.location,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Root System Packages
                        if (state.finderSearchBundle.rootResults.isNotEmpty()) {
                            item(key = "finder_root_header") {
                                Text(
                                    text = "ROOT SYSTEM PACKAGES (SU)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            items(
                                items = state.finderSearchBundle.rootResults,
                                key = { "root_${it.commandOrPath}" }
                            ) { rootRes ->
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            UniversalSearchManager.launchRootPackageMain(context, rootRes.commandOrPath)
                                        },
                                    cornerRadius = 16.dp
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = rootRes.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = rootRes.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }

                        // Matching Device Settings
                        if (matchingSettings.isNotEmpty()) {
                            item(key = "finder_settings_header") {
                                Text(
                                    text = "DEVICE SETTINGS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            items(
                                items = matchingSettings,
                                key = { "setting_${it.title}_${it.packageName}_${it.activityClass}_${it.intentAction}" }
                            ) { setting ->
                                LiquidGlassCard(
                                    cornerRadius = 16.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            LauncherHaptics.playClick(context)
                                            keyboardController?.hide()
                                            UniversalSearchManager.launchSetting(context, setting)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = setting.title,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = setting.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Text(
                                            text = setting.category.uppercase(Locale.ROOT),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Web & YouTube search actions
                    item(key = "finder_web_search") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    LauncherHaptics.playClick(context)
                                    keyboardController?.hide()
                                    UniversalSearchManager.openGoogleSearchInChrome(context, state.finderQuery)
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Search Google for \"${state.finderQuery}\"",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 16.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Open directly in Chrome",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }

                    item(key = "finder_youtube_search") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    try {
                                        context.startActivity(UniversalSearchManager.getYouTubeSearchIntent(state.finderQuery))
                                    } catch (_: Exception) {
                                        try {
                                            context.startActivity(UniversalSearchManager.getYouTubeWebSearchIntent(state.finderQuery))
                                        } catch (_: Exception) {}
                                    }
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFFF0000).copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = null,
                                    tint = Color(0xFFFF0000),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Search YouTube for \"${state.finderQuery}\"",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 16.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Open YouTube app or web",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Dedicated Bottom Floating Live-Blur Finder Dock
        val searchBarConfig by com.freelauncher.app.ui.util.SearchBarBlurStore.observe(context).collectAsState()
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val pillBorder = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .border(0.9.dp, pillBorder, RoundedCornerShape(28.dp))
                    .clickable {
                        isInputFocused = true
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    }
            ) {
                com.freelauncher.app.ui.util.SearchBarGlassBackdrop(
                    config = searchBarConfig,
                    cornerRadius = 28.dp,
                    modifier = Modifier.matchParentSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 10.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Finder",
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        if (state.finderQuery.isEmpty() && !isInputFocused) {
                            Text(
                                text = "Finder: apps, contacts, files, web...",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.2.sp
                                ),
                                color = Color.White.copy(alpha = 0.58f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        BasicTextField(
                            value = state.finderQuery,
                            onValueChange = {
                                onFinderQueryChange(it)
                                isInputFocused = true
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = Color.White.copy(alpha = 0.95f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    val trimmed = state.finderQuery.trim()
                                    if (trimmed.isNotBlank()) {
                                        val clean = if (trimmed.endsWith("?")) trimmed.dropLast(1).trim().ifBlank { trimmed } else trimmed
                                        if (trimmed.endsWith("?") || matchingApps.isEmpty()) {
                                            LauncherHaptics.playClick(context)
                                            keyboardController?.hide()
                                            UniversalSearchManager.openGoogleSearchInChrome(context, clean)
                                        } else {
                                            val topApp = matchingApps.first()
                                            com.freelauncher.app.data.service.SearchLearningStore.recordSelection(
                                                context,
                                                trimmed,
                                                topApp.packageName
                                            )
                                            LauncherHaptics.playClick(context)
                                            keyboardController?.hide()
                                            onLaunchApp(topApp)
                                        }
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }

                    Surface(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            if (state.finderQuery.isNotBlank()) {
                                onFinderQueryChange("")
                            } else {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                onNavigate(LauncherScreen.HOME)
                            }
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (state.finderQuery.isNotBlank()) "Clear query" else "Close Finder",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun evaluateQuickUnitConversion(raw: String): String? {
    val trimmed = raw.trim().lowercase(Locale.ROOT)
    if (trimmed.isBlank()) return null

    // Quick percentage helpers: "20% of 450", "15% off 2000"
    Regex("""^(-?\d+(?:\.\d+)?)\s*%\s*(of|off)\s+(-?\d+(?:\.\d+)?)$""").matchEntire(trimmed)?.let { pm ->
        val pct = pm.groupValues[1].toDoubleOrNull() ?: return null
        val op = pm.groupValues[2]
        val base = pm.groupValues[3].toDoubleOrNull() ?: return null
        val out = if (op == "off") base * (1.0 - pct / 100.0) else base * (pct / 100.0)
        return formatCleanNumber(out)
    }

    fun normalizeUnit(u: String): String = when (u.trim().removePrefix("°")) {
        "km", "kilometer", "kilometers", "kilometre", "kilometres" -> "km"
        "mi", "mile", "miles" -> "mi"
        "kg", "kilo", "kilos", "kilogram", "kilograms" -> "kg"
        "lb", "lbs", "pound", "pounds" -> "lb"
        "c", "celsius", "centigrade" -> "c"
        "f", "fahrenheit" -> "f"
        "cm", "centimeter", "centimeters", "centimetre", "centimetres" -> "cm"
        "in", "inch", "inches" -> "in"
        "m", "meter", "meters", "metre", "metres" -> "m"
        "ft", "foot", "feet" -> "ft"
        "gb", "gigabyte", "gigabytes" -> "gb"
        "mb", "megabyte", "megabytes" -> "mb"
        "tb", "terabyte", "terabytes" -> "tb"
        "l", "liter", "liters", "litre", "litres" -> "l"
        "gal", "gallon", "gallons" -> "gal"
        "hr", "hrs", "h", "hour", "hours" -> "hr"
        "min", "mins", "minute", "minutes" -> "min"
        "sec", "secs", "s", "second", "seconds" -> "sec"
        else -> u.trim()
    }

    val explicitMatch = Regex("""^(-?\d+(?:\.\d+)?)\s*°?([a-z]+)\s*(?:to|in|=|->|\s)\s*°?([a-z]+)$""").matchEntire(trimmed)
    val singleMatch = if (explicitMatch == null) {
        Regex("""^(-?\d+(?:\.\d+)?)\s*°?([a-z]+)$""").matchEntire(trimmed)
    } else null

    val value: Double
    val from: String
    val to: String
    if (explicitMatch != null) {
        value = explicitMatch.groupValues[1].toDoubleOrNull() ?: return null
        from = normalizeUnit(explicitMatch.groupValues[2])
        to = normalizeUnit(explicitMatch.groupValues[3])
    } else if (singleMatch != null) {
        value = singleMatch.groupValues[1].toDoubleOrNull() ?: return null
        from = normalizeUnit(singleMatch.groupValues[2])
        to = when (from) {
            "km" -> "mi"
            "mi" -> "km"
            "kg" -> "lb"
            "lb" -> "kg"
            "c" -> "f"
            "f" -> "c"
            "cm" -> "in"
            "in" -> "cm"
            "m" -> "ft"
            "ft" -> "m"
            "gb" -> "mb"
            "mb" -> "gb"
            "tb" -> "gb"
            "l" -> "gal"
            "gal" -> "l"
            "hr" -> "min"
            "min" -> "hr"
            else -> return null
        }
    } else {
        return null
    }

    val converted: Pair<Double, String>? = when (from to to) {
        "km" to "mi" -> (value * 0.621371) to "mi"
        "mi" to "km" -> (value / 0.621371) to "km"
        "kg" to "lb" -> (value * 2.20462) to "lb"
        "lb" to "kg" -> (value / 2.20462) to "kg"
        "c" to "f" -> (value * 9.0 / 5.0 + 32.0) to "°F"
        "f" to "c" -> ((value - 32.0) * 5.0 / 9.0) to "°C"
        "cm" to "in" -> (value / 2.54) to "in"
        "in" to "cm" -> (value * 2.54) to "cm"
        "m" to "ft" -> (value * 3.28084) to "ft"
        "ft" to "m" -> (value / 3.28084) to "m"
        "gb" to "mb" -> (value * 1024.0) to "MB"
        "mb" to "gb" -> (value / 1024.0) to "GB"
        "tb" to "gb" -> (value * 1024.0) to "GB"
        "gb" to "tb" -> (value / 1024.0) to "TB"
        "l" to "gal" -> (value * 0.264172) to "gal"
        "gal" to "l" -> (value / 0.264172) to "L"
        "hr" to "min" -> (value * 60.0) to "min"
        "min" to "hr" -> (value / 60.0) to "hr"
        "min" to "sec" -> (value * 60.0) to "s"
        "sec" to "min" -> (value / 60.0) to "min"
        else -> null
    }
    val (res, unitLabel) = converted ?: return null
    return "${formatCleanNumber(res)} $unitLabel"
}

private fun formatCleanNumber(res: Double): String {
    return if (kotlin.math.abs(res - res.toLong()) < 1e-4) {
        res.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", res).trimEnd('0').trimEnd('.')
    }
}

@Composable
private fun FinderMediaThumbnail(
    file: com.freelauncher.app.data.service.DeviceFileSearchResult,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedUri = remember(file.contentUri, file.path) {
        UniversalSearchManager.resolveFileUri(context, file)
    }

    if (file.isVideo) {
        val videoThumb by produceState<android.graphics.Bitmap?>(
            initialValue = null,
            key1 = file.contentUri,
            key2 = file.path
        ) {
            value = withContext(Dispatchers.IO) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && resolvedUri != null) {
                        context.contentResolver.loadThumbnail(resolvedUri, Size(256, 256), null)
                    } else if (file.path.isNotBlank()) {
                        @Suppress("DEPRECATION")
                        ThumbnailUtils.createVideoThumbnail(
                            file.path,
                            android.provider.MediaStore.Video.Thumbnails.MINI_KIND
                        )
                    } else null
                } catch (_: Throwable) {
                    null
                }
            }
        }

        if (videoThumb != null) {
            Image(
                bitmap = videoThumb!!.asImageBitmap(),
                contentDescription = file.name,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        } else {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Text(
                    text = "VID",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    } else {
        val modelData: Any? = resolvedUri ?: file.path.takeIf { it.isNotBlank() }?.let { File(it) }
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(modelData)
                .size(256)
                .crossfade(true)
                .build(),
            contentDescription = file.name,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

private fun finderFileBadge(file: com.freelauncher.app.data.service.DeviceFileSearchResult): String = when {
    file.isDirectory -> "DIR"
    file.isAudio -> "AUD"
    file.mimeType.equals("application/pdf", ignoreCase = true) ||
        file.name.endsWith(".pdf", ignoreCase = true) -> "PDF"
    else -> {
        val ext = file.name.substringAfterLast('.', "")
            .ifBlank { file.mimeType.substringAfterLast('/', "") }
            .uppercase(Locale.ROOT)
            .take(4)
        ext.ifBlank { "FILE" }
    }
}
