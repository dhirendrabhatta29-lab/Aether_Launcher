package com.freelauncher.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.data.models.HomeElementsConfig
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.util.BikramSambatCalendar
import com.freelauncher.app.ui.util.DateTimeUtils
import com.freelauncher.app.ui.util.LauncherHaptics
import java.util.Date
import java.util.Locale

/**
 * Interactive tabbed customizer allowing Clock, Date, Weather/Battery, Quick Actions (with Spacing),
 * and Greeting/Gemini Greeting to be tuned independently.
 */
@Composable
fun HomeElementsIndependentCustomizer(
    config: HomeElementsConfig,
    onConfigChanged: (HomeElementsConfig) -> Unit,
    showWeatherBatteryGlance: Boolean,
    onWeatherBatteryGlanceToggled: (Boolean) -> Unit,
    temperatureUnit: String,
    onTemperatureUnitChanged: (String) -> Unit,
    homeQuickIconsStyle: String,
    onHomeQuickIconsStyleChanged: (String) -> Unit,
    homeQuickIconsSizeDp: Int,
    onHomeQuickIconsSizeDpChanged: (Int) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf("clock") }

    MaterialYouCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Home Elements Studio", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text("Layout presets, BS date, spacing & independent grid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
                Surface(
                    onClick = {
                        LauncherHaptics.playClick(context)
                        onConfigChanged(HomeElementsConfig())
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Text(
                        "Reset",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Detached Free-Placement 6x12 Home Grid Toggle + One-Tap Layout Presets
            Surface(
                onClick = {
                    LauncherHaptics.playClick(context)
                    onConfigChanged(config.copy(freeGridEnabled = !config.freeGridEnabled))
                },
                shape = RoundedCornerShape(16.dp),
                color = if (config.freeGridEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Detached Free-Grid Placement", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                        Text("Drag Clock, Date, Weather, Actions & Greeting anywhere", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Switch(
                        checked = config.freeGridEnabled,
                        onCheckedChange = { onConfigChanged(config.copy(freeGridEnabled = it)) }
                    )
                }
            }

            if (config.freeGridEnabled) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Top Clock" to {
                            config.copy(clockPosX = 0.50f, clockPosY = 0.18f, datePosX = 0.50f, datePosY = 0.28f, weatherPosX = 0.50f, weatherPosY = 0.34f, quickActionsPosX = 0.50f, quickActionsPosY = 0.72f, greetingPosX = 0.50f, greetingPosY = 0.80f)
                        },
                        "Centered" to {
                            config.copy(clockPosX = 0.50f, clockPosY = 0.28f, datePosX = 0.50f, datePosY = 0.42f, weatherPosX = 0.50f, weatherPosY = 0.48f, quickActionsPosX = 0.50f, quickActionsPosY = 0.56f, greetingPosX = 0.50f, greetingPosY = 0.65f)
                        },
                        "Editorial Left" to {
                            config.copy(clockPosX = 0.30f, clockPosY = 0.20f, datePosX = 0.30f, datePosY = 0.30f, weatherPosX = 0.72f, weatherPosY = 0.22f, quickActionsPosX = 0.50f, quickActionsPosY = 0.74f, greetingPosX = 0.50f, greetingPosY = 0.82f)
                        },
                        "Minimal Bottom" to {
                            config.copy(clockPosX = 0.50f, clockPosY = 0.60f, datePosX = 0.50f, datePosY = 0.70f, weatherPosX = 0.50f, weatherPosY = 0.75f, quickActionsPosX = 0.50f, quickActionsPosY = 0.82f, greetingPosX = 0.50f, greetingPosY = 0.50f)
                        }
                    ).forEach { (presetName, applyFn) ->
                        AssistChip(
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onConfigChanged(applyFn())
                            },
                            label = { Text(presetName, fontSize = 11.sp) }
                        )
                    }
                }
            }

            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "clock" to "Clock",
                    "date" to "Date",
                    "weather" to "Weather & Batt",
                    "quick" to "Quick Actions",
                    "greeting" to "Greeting"
                ).forEach { (tabId, tabLabel) ->
                    FilterChip(
                        selected = activeTab == tabId,
                        onClick = {
                            LauncherHaptics.playTick(context)
                            activeTab = tabId
                        },
                        label = { Text(tabLabel, fontSize = 12.sp) },
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

            when (activeTab) {
                "clock" -> {
                    var showClockFineTune by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            LauncherHaptics.playClick(context)
                            onConfigChanged(config.copy(showClock = !config.showClock))
                        },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show Home Clock", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                            Text("Toggle the main clock visibility on Home", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Switch(checked = config.showClock, onCheckedChange = { onConfigChanged(config.copy(showClock = it)) })
                    }
                    TextButton(
                        onClick = {
                            LauncherHaptics.playTick(context)
                            showClockFineTune = !showClockFineTune
                        },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(if (showClockFineTune) "Hide Fine-Tune" else "Fine-Tune Size & Position", fontSize = 12.sp)
                    }
                    if (showClockFineTune) {
                        LabeledFloatSlider("Clock Scale", "${(config.clockScale * 100).toInt()}%", config.clockScale, 0.65f..1.45f) {
                            onConfigChanged(config.copy(clockScale = it))
                        }
                        LabeledFloatSlider("Clock Vertical Offset", "${config.clockOffsetYDp}dp", config.clockOffsetYDp.toFloat(), -36f..36f) {
                            onConfigChanged(config.copy(clockOffsetYDp = it.toInt()))
                        }
                        LabeledFloatSlider("Clock Opacity", "${(config.clockOpacity * 100).toInt()}%", config.clockOpacity, 0.25f..1.0f) {
                            onConfigChanged(config.copy(clockOpacity = it))
                        }
                        if (config.freeGridEnabled) {
                            LabeledFloatSlider("Horizontal Position (X)", "${(config.clockPosX * 100).toInt()}%", config.clockPosX, 0.10f..0.90f) {
                                onConfigChanged(config.copy(clockPosX = it))
                            }
                            LabeledFloatSlider("Vertical Position (Y)", "${(config.clockPosY * 100).toInt()}%", config.clockPosY, 0.12f..0.88f) {
                                onConfigChanged(config.copy(clockPosY = it))
                            }
                        }
                    }
                }

                "date" -> {
                    val todayBsPreview = remember { BikramSambatCalendar.todayBs() }
                    val dowPreview = remember { DateTimeUtils.format(Date(), "EEE") }
                    var showFineTune by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            LauncherHaptics.playClick(context)
                            onConfigChanged(config.copy(useBikramSambatDate = !config.useBikramSambatDate))
                        },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bikram Sambat (BS) Home Date", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                            Text("Preview: $dowPreview, ${todayBsPreview.day} ${todayBsPreview.monthName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Switch(
                            checked = config.useBikramSambatDate,
                            onCheckedChange = { onConfigChanged(config.copy(useBikramSambatDate = it)) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            LauncherHaptics.playClick(context)
                            onConfigChanged(config.copy(showDate = !config.showDate))
                        },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show Date Line", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                            Text("Display tappable calendar date beneath clock", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Switch(checked = config.showDate, onCheckedChange = { onConfigChanged(config.copy(showDate = it)) })
                    }
                    TextButton(
                        onClick = {
                            LauncherHaptics.playTick(context)
                            showFineTune = !showFineTune
                        },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(if (showFineTune) "Hide Size & Position" else "Adjust Size & Position", fontSize = 12.sp)
                    }
                    if (showFineTune) {
                        LabeledFloatSlider("Date Scale", "${(config.dateScale * 100).toInt()}%", config.dateScale, 0.7f..1.45f) {
                            onConfigChanged(config.copy(dateScale = it))
                        }
                        LabeledFloatSlider("Top Gap Above Date", "${config.dateTopGapDp}dp", config.dateTopGapDp.toFloat(), 0f..28f) {
                            onConfigChanged(config.copy(dateTopGapDp = it.toInt()))
                        }
                        if (config.freeGridEnabled) {
                            LabeledFloatSlider("Horizontal Position (X)", "${(config.datePosX * 100).toInt()}%", config.datePosX, 0.10f..0.90f) {
                                onConfigChanged(config.copy(datePosX = it))
                            }
                            LabeledFloatSlider("Vertical Position (Y)", "${(config.datePosY * 100).toInt()}%", config.datePosY, 0.12f..0.88f) {
                                onConfigChanged(config.copy(datePosY = it))
                            }
                        }
                    }
                }

                "weather" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            LauncherHaptics.playClick(context)
                            onWeatherBatteryGlanceToggled(!showWeatherBatteryGlance)
                        },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show Weather & Battery", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                            Text("Ambient weather & battery percentage glance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Switch(checked = showWeatherBatteryGlance, onCheckedChange = onWeatherBatteryGlanceToggled)
                    }
                    if (showWeatherBatteryGlance) {
                        var showWeatherFineTune by remember { mutableStateOf(false) }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = config.showWeatherPart,
                                onClick = { onConfigChanged(config.copy(showWeatherPart = !config.showWeatherPart)) },
                                label = { Text("Weather") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = config.showBatteryPart,
                                onClick = { onConfigChanged(config.copy(showBatteryPart = !config.showBatteryPart)) },
                                label = { Text("Battery %") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = temperatureUnit == "C",
                                onClick = { onTemperatureUnitChanged(if (temperatureUnit == "C") "F" else "C") },
                                label = { Text("°$temperatureUnit") }
                            )
                        }
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("plain" to "Minimal Text", "pill" to "Tonal Pill", "frosted" to "Frosted").forEach { (sKey, sLbl) ->
                                FilterChip(
                                    selected = config.weatherBatteryStyle == sKey,
                                    onClick = { onConfigChanged(config.copy(weatherBatteryStyle = sKey)) },
                                    label = { Text(sLbl) }
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                LauncherHaptics.playTick(context)
                                showWeatherFineTune = !showWeatherFineTune
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(if (showWeatherFineTune) "Hide Fine-Tune" else "Fine-Tune Size & Position", fontSize = 12.sp)
                        }
                        if (showWeatherFineTune) {
                            LabeledFloatSlider("Scale", "${(config.weatherBatteryScale * 100).toInt()}%", config.weatherBatteryScale, 0.7f..1.45f) {
                                onConfigChanged(config.copy(weatherBatteryScale = it))
                            }
                            LabeledFloatSlider("Top Gap", "${config.weatherBatteryTopGapDp}dp", config.weatherBatteryTopGapDp.toFloat(), 0f..24f) {
                                onConfigChanged(config.copy(weatherBatteryTopGapDp = it.toInt()))
                            }
                            if (config.freeGridEnabled) {
                                LabeledFloatSlider("Horizontal Position (X)", "${(config.weatherPosX * 100).toInt()}%", config.weatherPosX, 0.10f..0.90f) {
                                    onConfigChanged(config.copy(weatherPosX = it))
                                }
                                LabeledFloatSlider("Vertical Position (Y)", "${(config.weatherPosY * 100).toInt()}%", config.weatherPosY, 0.12f..0.88f) {
                                    onConfigChanged(config.copy(weatherPosY = it))
                                }
                            }
                        }
                    }
                }

                "quick" -> {
                    var showQuickFineTune by remember { mutableStateOf(false) }
                    Text("Quick Actions Surface", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("none" to "None", "solid" to "Solid", "material3" to "M3", "blur" to "Blur", "frosted" to "Frosted", "liquid" to "Liquid").forEach { (key, lbl) ->
                            FilterChip(
                                selected = homeQuickIconsStyle == key,
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    onHomeQuickIconsStyleChanged(key)
                                },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            LauncherHaptics.playTick(context)
                            showQuickFineTune = !showQuickFineTune
                        },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(if (showQuickFineTune) "Hide Fine-Tune" else "Fine-Tune Size & Position", fontSize = 12.sp)
                    }
                    if (showQuickFineTune) {
                        Text(
                            text = "Arrangement Style",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "grid" to "Grid",
                                "circular" to "Circular",
                                "butterfly" to "Butterfly",
                                "arc" to "Arc",
                                "diamond" to "Diamond"
                            ).forEach { (styleId, styleLabel) ->
                                val selected = config.quickActionsLayoutStyle == styleId
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        LauncherHaptics.playClick(context)
                                        onConfigChanged(config.copy(quickActionsLayoutStyle = styleId))
                                    },
                                    label = { Text(styleLabel, fontSize = 11.sp) }
                                )
                            }
                        }
                        LabeledFloatSlider("Spacing Between Icons", "${config.quickActionsSpacingDp}dp", config.quickActionsSpacingDp.toFloat(), 2f..32f) {
                            onConfigChanged(config.copy(quickActionsSpacingDp = it.toInt()))
                        }
                        LabeledFloatSlider("Gap Between Rows", "${config.quickActionsRowGapDp}dp", config.quickActionsRowGapDp.toFloat(), 2f..32f) {
                            onConfigChanged(config.copy(quickActionsRowGapDp = it.toInt()))
                        }
                        LabeledFloatSlider("Icon Circle Size", "${homeQuickIconsSizeDp}dp", homeQuickIconsSizeDp.toFloat(), 28f..56f) {
                            onHomeQuickIconsSizeDpChanged(it.toInt())
                        }
                        LabeledFloatSlider("Top Gap Above Quick Actions", "${config.quickActionsTopGapDp}dp", config.quickActionsTopGapDp.toFloat(), 0f..28f) {
                            onConfigChanged(config.copy(quickActionsTopGapDp = it.toInt()))
                        }
                        LabeledFloatSlider("Quick Actions Opacity", "${(config.quickActionsOpacity * 100).toInt()}%", config.quickActionsOpacity, 0.3f..1.0f) {
                            onConfigChanged(config.copy(quickActionsOpacity = it))
                        }
                        if (config.freeGridEnabled) {
                            LabeledFloatSlider("Horizontal Position (X)", "${(config.quickActionsPosX * 100).toInt()}%", config.quickActionsPosX, 0.10f..0.90f) {
                                onConfigChanged(config.copy(quickActionsPosX = it))
                            }
                            LabeledFloatSlider("Vertical Position (Y)", "${(config.quickActionsPosY * 100).toInt()}%", config.quickActionsPosY, 0.12f..0.88f) {
                                onConfigChanged(config.copy(quickActionsPosY = it))
                            }
                        }
                    }
                }

                "greeting" -> {
                    var showGreetingFineTune by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            LauncherHaptics.playClick(context)
                            onConfigChanged(config.copy(showGreeting = !config.showGreeting))
                        },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show Contextual / Gemini Greeting", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                            Text("Display dynamic, literary, or Gemini quote below actions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Switch(checked = config.showGreeting, onCheckedChange = { onConfigChanged(config.copy(showGreeting = it)) })
                    }
                    if (config.showGreeting) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("plain" to "Minimal", "italic" to "Italic Serif", "pill" to "Soft Pill", "frosted" to "Frosted").forEach { (sKey, sLbl) ->
                                FilterChip(
                                    selected = config.greetingStyle == sKey,
                                    onClick = { onConfigChanged(config.copy(greetingStyle = sKey)) },
                                    label = { Text(sLbl) }
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                LauncherHaptics.playTick(context)
                                showGreetingFineTune = !showGreetingFineTune
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(if (showGreetingFineTune) "Hide Fine-Tune" else "Fine-Tune Size & Position", fontSize = 12.sp)
                        }
                        if (showGreetingFineTune) {
                            if (config.freeGridEnabled) {
                                LabeledFloatSlider("Horizontal Position (X)", "${(config.greetingPosX * 100).toInt()}%", config.greetingPosX, 0.10f..0.90f) {
                                    onConfigChanged(config.copy(greetingPosX = it))
                                }
                                LabeledFloatSlider("Vertical Position (Y)", "${(config.greetingPosY * 100).toInt()}%", config.greetingPosY, 0.12f..0.88f) {
                                    onConfigChanged(config.copy(greetingPosY = it))
                                }
                            }
                            LabeledFloatSlider("Greeting Scale", "${(config.greetingScale * 100).toInt()}%", config.greetingScale, 0.7f..1.45f) {
                                onConfigChanged(config.copy(greetingScale = it))
                            }
                            LabeledFloatSlider("Top Gap Above Greeting", "${config.greetingTopGapDp}dp", config.greetingTopGapDp.toFloat(), 0f..28f) {
                                onConfigChanged(config.copy(greetingTopGapDp = it.toInt()))
                            }
                            LabeledFloatSlider("Greeting Opacity", "${(config.greetingOpacity * 100).toInt()}%", config.greetingOpacity, 0.25f..1.0f) {
                                onConfigChanged(config.copy(greetingOpacity = it))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledFloatSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Text(valueText, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValueChange, valueRange = range)
    }
}

/**
 * Dedicated Settings sub-page for Widgets, Liquid Glass, Telemetry, Sticky Note & Gemini AI.
 */
@Composable
fun SettingsWidgetsSubPage(
    forceLiquidGlassWidgets: Boolean,
    onForceLiquidGlassWidgetsToggled: (Boolean) -> Unit,
    liquidGlassPreset: LiquidGlassPreset,
    onLiquidGlassPresetChanged: (LiquidGlassPreset) -> Unit,
    frostedSectionBackgrounds: Boolean,
    onFrostedSectionBackgroundsToggled: (Boolean) -> Unit,
    frostIntensity: Float,
    onFrostIntensityChanged: (Float) -> Unit,
    onAddHomeWidget: () -> Unit,
    onOpenAiWidgetCreator: () -> Unit,
    onOpenWidgetsSection: () -> Unit,
    showTelemetryHomeWidget: Boolean,
    onShowTelemetryHomeWidgetToggled: (Boolean) -> Unit,
    selectedTelemetryMetrics: List<String>,
    onToggleTelemetryMetric: (String) -> Unit,
    showHomeStickyNote: Boolean,
    onShowHomeStickyNoteToggled: (Boolean) -> Unit,
    homeElementsConfig: com.freelauncher.app.data.models.HomeElementsConfig = com.freelauncher.app.data.models.HomeElementsConfig(),
    onHomeElementsConfigChanged: (com.freelauncher.app.data.models.HomeElementsConfig) -> Unit = {},
    stickyNoteStyle: String,
    onStickyNoteStyleChanged: (String) -> Unit,
    stickyNoteFontPath: String,
    onPickStickyNoteFont: () -> Unit,
    onResetStickyNoteFont: () -> Unit,
    geminiApiKey: String,
    geminiKeyStatus: String,
    onGeminiApiKeyChanged: (String) -> Unit,
    onVerifyGeminiKey: () -> Unit,
    isAiCategorizingApps: Boolean,
    aiCategorizationStatus: String?,
    onRunGeminiSmartCategorization: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Liquid Glass Widgets & Deck Actions
        Text(
            text = "LIQUID GLASS & WIDGET DECK",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp, fontSize = 11.sp),
            color = MaterialTheme.colorScheme.primary
        )
        MaterialYouCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        LauncherHaptics.playClick(context)
                        onDismiss()
                        onOpenWidgetsSection()
                    },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Open Widgets Deck (6×12 Grid)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text("Arrange BS Calendar, Dual World Clock, Countdown & app widgets", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Icon(Icons.Outlined.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        LauncherHaptics.playClick(context)
                        onDismiss()
                        onAddHomeWidget()
                    },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pin Android Widget on Home", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                        Text("Browse system widgets with visual previews and pin to Home", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Icon(Icons.Outlined.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        LauncherHaptics.playClick(context)
                        onDismiss()
                        onOpenAiWidgetCreator()
                    },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gemini AI Widget Creator", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                        Text("Describe any telemetry/note card and generate with Gemini", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        LauncherHaptics.playClick(context)
                        onForceLiquidGlassWidgetsToggled(!forceLiquidGlassWidgets)
                    },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Force Glass on All Widgets", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                        Text("Wrap installed Android widgets in Liquid Glass frames", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Switch(checked = forceLiquidGlassWidgets, onCheckedChange = onForceLiquidGlassWidgetsToggled)
                }

                Text("Widget Glass Preset", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = liquidGlassPreset == preset,
                            onClick = { onLiquidGlassPresetChanged(preset) },
                            label = { Text(preset.displayName) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        LauncherHaptics.playClick(context)
                        onFrostedSectionBackgroundsToggled(!frostedSectionBackgrounds)
                    },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Frosted Section Backgrounds", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                        Text("Backdrop blur & frost over News Feed, Widgets & App Drawer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Switch(checked = frostedSectionBackgrounds, onCheckedChange = onFrostedSectionBackgroundsToggled)
                }

                if (frostedSectionBackgrounds) {
                    LabeledFloatSlider("Live Blur & Glass Strength", "${(frostIntensity * 100).toInt()}%", frostIntensity, 0f..1f, onFrostIntensityChanged)
                }
            }
        }

        // Home Micro-Widgets: Telemetry & Sticky Note
        Text(
            text = "HOME MICRO-WIDGETS",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp, fontSize = 11.sp),
            color = MaterialTheme.colorScheme.primary
        )
        MaterialYouCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        LauncherHaptics.playClick(context)
                        onShowTelemetryHomeWidgetToggled(!showTelemetryHomeWidget)
                    },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Live Telemetry (Top-Left Stack)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                        Text("Power, Temp, Battery, RAM, Net, Storage, CPU & Uptime", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Switch(checked = showTelemetryHomeWidget, onCheckedChange = onShowTelemetryHomeWidgetToggled)
                }

                if (showTelemetryHomeWidget) {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("power" to "Power (W)", "temp" to "Temp (°C)", "battery" to "Battery %", "ram" to "RAM", "net" to "Net Speed", "storage" to "Storage", "cpu" to "CPU MHz", "uptime" to "Uptime").forEach { (mKey, mLabel) ->
                            FilterChip(
                                selected = mKey in selectedTelemetryMetrics,
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    onToggleTelemetryMetric(mKey)
                                },
                                label = { Text(mLabel) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        LauncherHaptics.playClick(context)
                        onShowHomeStickyNoteToggled(!showHomeStickyNote)
                    },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sticky Note", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                        Text("Pin a tappable note on Home, Widgets page, or both", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Switch(checked = showHomeStickyNote, onCheckedChange = onShowHomeStickyNoteToggled)
                }

                if (showHomeStickyNote) {
                    Text(
                        text = "LOCATION",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp, fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("home" to "Home", "widgets" to "Widgets", "both" to "Both").forEach { (locKey, locLabel) ->
                            FilterChip(
                                selected = homeElementsConfig.stickyNoteLocation == locKey,
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    onHomeElementsConfigChanged(homeElementsConfig.copy(stickyNoteLocation = locKey))
                                },
                                label = { Text(locLabel) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("liquid" to "Liquid", "frosted" to "Frosted", "blur" to "Blur", "material3" to "M3", "solid" to "Solid", "classy" to "Classy Yellow").forEach { (sKey, sLabel) ->
                            FilterChip(
                                selected = stickyNoteStyle == sKey,
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    onStickyNoteStyleChanged(sKey)
                                },
                                label = { Text(sLabel) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = onPickStickyNoteFont, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                            Text(if (stickyNoteFontPath.isNotBlank()) "Custom Font Active (.ttf)" else "Choose Custom Font (.ttf)", fontSize = 12.sp)
                        }
                        if (stickyNoteFontPath.isNotBlank()) {
                            TextButton(onClick = onResetStickyNoteFont) { Text("Reset", fontSize = 12.sp) }
                        }
                    }
                }
            }
        }

        // Gemini AI Key Management
        Text(
            text = "GEMINI AI ENGINE",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp, fontSize = 11.sp),
            color = MaterialTheme.colorScheme.primary
        )
        MaterialYouCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                var apiKeyDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
                LaunchedEffect(geminiApiKey) {
                    if (geminiApiKey.isNotBlank() && geminiKeyStatus == "idle") onVerifyGeminiKey()
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Gemini API Key", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    when (geminiKeyStatus) {
                        "valid" -> Surface(shape = CircleShape, color = Color(0xFF16A34A).copy(alpha = 0.22f)) {
                            Text("Working", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4ADE80), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                        "invalid" -> Surface(shape = CircleShape, color = Color(0xFFDC2626).copy(alpha = 0.22f)) {
                            Text("Not Working", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF87171), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                        "checking" -> Text("Testing...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        placeholder = { Text("Paste Gemini API key...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Ascii,
                            imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                            autoCorrectEnabled = false
                        )
                    )
                    FilledTonalButton(onClick = { onGeminiApiKeyChanged(apiKeyDraft) }, shape = RoundedCornerShape(12.dp)) { Text("Verify") }
                }
                FilledTonalButton(
                    onClick = { onRunGeminiSmartCategorization(false) },
                    enabled = !isAiCategorizingApps && geminiApiKey.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isAiCategorizingApps) "Organizing apps..." else "Smart Categorize Apps with Gemini")
                }
                if (!aiCategorizationStatus.isNullOrBlank()) {
                    Text(aiCategorizationStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/**
 * Live tactile pulse visualizer rendered at the top of Haptics settings; pulses visually whenever
 * any style chip, slider, switch, or Test button triggers feedback.
 */
@Composable
fun HapticsLiveWaveformCard(
    pulseKey: Int,
    activeActionLabel: String,
    activeStyle: String,
    masterEnabled: Boolean,
    intensity: Float,
    modifier: Modifier = Modifier
) {
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(pulseKey) {
        if (pulseKey > 0) {
            pulse.snapTo(1f)
            pulse.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
    }

    val p = pulse.value
    val primary = MaterialTheme.colorScheme.primary
    val styleLabel = activeStyle.replace("_", " ").replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
    val barWeights = listOf(0.45f, 0.78f, 1.0f, 0.78f, 0.45f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = androidx.compose.foundation.BorderStroke(1.dp, primary.copy(alpha = 0.25f + 0.35f * p)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(primary.copy(alpha = 0.14f + 0.28f * p))
                        .border((1f + 1.5f * p).dp, primary.copy(alpha = 0.4f + 0.5f * p), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Vibration, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text(
                        text = if (masterEnabled) "LIVE TACTILE • $activeActionLabel" else "HAPTICS MUTED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                        color = primary
                    )
                    Text(
                        text = if (masterEnabled) "$styleLabel • ${(intensity * 100).toInt()}% strength" else "Enable Rich Tactile Feedback below",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.height(32.dp)) {
                barWeights.forEach { w ->
                    val hDp = (8f + (22f * w * intensity * (0.25f + 0.75f * p))).dp
                    Box(
                        modifier = Modifier
                            .width(5.dp)
                            .height(hDp)
                            .clip(CircleShape)
                            .background(primary.copy(alpha = if (masterEnabled) (0.45f + 0.55f * p) else 0.2f))
                    )
                }
            }
        }
    }
}
