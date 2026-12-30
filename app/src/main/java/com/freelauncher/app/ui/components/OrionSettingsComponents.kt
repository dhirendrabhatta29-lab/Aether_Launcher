package com.freelauncher.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.ui.util.LauncherHaptics
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalOrionAccent = compositionLocalOf { Color(0xFF6366F1) }

data class OrionCategoryStyle(
    val id: String,
    val icon: ImageVector,
    val color: Color,
    val lobes: Int,
    val tip: String
)

fun orionCategoryStyleFor(categoryId: String): OrionCategoryStyle = when (categoryId) {
    "layout" -> OrionCategoryStyle(
        id = "layout",
        icon = Icons.Outlined.Schedule,
        color = Color(0xFF3B82F6),
        lobes = 9,
        tip = "Drag any element in Free Grid mode to place clocks, dates, and actions anywhere."
    )
    "personalization" -> OrionCategoryStyle(
        id = "personalization",
        icon = Icons.Outlined.Palette,
        color = Color(0xFFA855F7),
        lobes = 8,
        tip = "Your chosen palette and font ripple across the home screen, drawers, and widgets."
    )
    "html_widgets" -> OrionCategoryStyle(
        id = "html_widgets",
        icon = Icons.Outlined.Code,
        color = Color(0xFF06B6D4),
        lobes = 6,
        tip = "Use --sys-* CSS variables and data-widget-value bindings for live theme-aware widgets."
    )
    "widgets" -> OrionCategoryStyle(
        id = "widgets",
        icon = Icons.Outlined.Widgets,
        color = Color(0xFFF97316),
        lobes = 10,
        tip = "Long-press any widget on the Widgets page to resize on the 100×100 grid or stack."
    )
    "app_screen_styles" -> OrionCategoryStyle(
        id = "app_screen_styles",
        icon = Icons.Outlined.ViewModule,
        color = Color(0xFF10B981),
        lobes = 4,
        tip = "Switch between Neo Minimal, iOS Library, and Pixel Grid without losing your layout."
    )
    "apps" -> OrionCategoryStyle(
        id = "apps",
        icon = Icons.Outlined.Apps,
        color = Color(0xFF6366F1),
        lobes = 6,
        tip = "Themed icons and smart categories keep your drawer fast even with hundreds of apps."
    )
    "power_suite" -> OrionCategoryStyle(
        id = "power_suite",
        icon = Icons.Outlined.Bolt,
        color = Color(0xFF0EA5E9),
        lobes = 7,
        tip = "Power Suite tools keep frame pacing smooth and freeze background clutter safely."
    )
    "gestures" -> OrionCategoryStyle(
        id = "gestures",
        icon = Icons.Outlined.TouchApp,
        color = Color(0xFFF59E0B),
        lobes = 8,
        tip = "Scribble anywhere in the lower zone to jump straight to apps, contacts, or actions."
    )
    "focus" -> OrionCategoryStyle(
        id = "focus",
        icon = Icons.Outlined.Lock,
        color = Color(0xFFEC4899),
        lobes = 9,
        tip = "App lock and mindful pauses give you a quiet breath before distracting apps open."
    )
    "feeds" -> OrionCategoryStyle(
        id = "feeds",
        icon = Icons.Outlined.Newspaper,
        color = Color(0xFF14B8A6),
        lobes = 5,
        tip = "Subscribe to your favorite RSS feeds and read articles in a clean distraction-free view."
    )
    "backup" -> OrionCategoryStyle(
        id = "backup",
        icon = Icons.Outlined.Backup,
        color = Color(0xFFD946EF),
        lobes = 6,
        tip = "Export your complete Aether layout and preferences to JSON anytime."
    )
    "developer" -> OrionCategoryStyle(
        id = "developer",
        icon = Icons.Outlined.Code,
        color = Color(0xFFEAB308),
        lobes = 10,
        tip = "Fine-tune spring curves, haptic waveforms, and experimental launcher overrides."
    )
    "animations" -> OrionCategoryStyle(
        id = "animations",
        icon = Icons.Outlined.Animation,
        color = Color(0xFF38BDF8),
        lobes = 7,
        tip = "Tune canvas physics and page transition curves for effortless 120Hz motion."
    )
    "haptics" -> OrionCategoryStyle(
        id = "haptics",
        icon = Icons.Outlined.Vibration,
        color = Color(0xFF22C55E),
        lobes = 6,
        tip = "Shape per-gesture tactile feedback tailored to your device's vibration motor."
    )
    "about" -> OrionCategoryStyle(
        id = "about",
        icon = Icons.Outlined.Info,
        color = Color(0xFF64748B),
        lobes = 8,
        tip = "Aether Launcher is built for speed, calm focus, and deep customization."
    )
    else -> OrionCategoryStyle(
        id = "index",
        icon = Icons.Outlined.Settings,
        color = Color(0xFF6366F1),
        lobes = 8,
        tip = ""
    )
}

fun orionTonalPair(accent: Color, cs: ColorScheme, isDark: Boolean): Pair<Color, Color> {
    val bg = if (isDark) {
        lerp(Color(0xFF0B0D12), accent, 0.34f)
    } else {
        lerp(cs.surfaceContainerHigh, accent, 0.18f)
    }
    val fg = if (isDark) {
        lerp(Color.White, accent, 0.32f)
    } else {
        lerp(Color(0xFF101418), accent, 0.55f)
    }
    return bg to fg
}

private val ORION_ACRONYMS = setOf(
    "BS", "AI", "RSS", "PIN", "JSON", "HTML", "CSS", "JS", "OLED", "UI", "UX",
    "IOS", "GPS", "ART", "API", "URL", "XOS", "KWGT", "TTS", "GINKO", "ADB", "RAM"
)

fun formatOrionSectionTitle(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return trimmed.split(Regex("\\s+")).joinToString(" ") { word ->
        val clean = word.uppercase(Locale.ROOT)
        when {
            clean == "IOS" -> "iOS"
            clean in ORION_ACRONYMS -> clean
            word.any { it.isDigit() } && word.contains("×") -> word
            else -> word.lowercase(Locale.ROOT).replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
            }
        }
    }
}

/**
 * Smooth parametric scalloped / cookie shape inspired by Orion-Store's Material 3 Expressive badges.
 */
class OrionScallopShape(private val lobes: Int = 8, private val depth: Float = 0.085f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseR = minOf(cx, cy)
        val steps = (lobes * 16).coerceAtLeast(64)
        val path = Path()
        for (i in 0..steps) {
            val theta = (2.0 * PI * i) / steps
            val r = baseR * (1f - depth + depth * cos(lobes * theta).toFloat())
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

@Composable
fun OrionSpinner(
    lobes: Int,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    periodMs: Int = 28_000
) {
    val turn by rememberInfiniteTransition(label = "orion_spin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing)),
        label = "orion_spin_angle"
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = turn }
            .background(color, OrionScallopShape(lobes = lobes))
    )
}

@Composable
fun OrionPageHero(
    style: OrionCategoryStyle,
    title: String,
    subtitle: String,
    parentBreadcrumb: String? = null,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val (tonalBg, tonalFg) = remember(style.color, cs, isDark) {
        orionTonalPair(style.color, cs, isDark)
    }
    val fadeBottom = if (isDark) Color(0xFF050608) else cs.surface

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .background(
                Brush.verticalGradient(
                    listOf(tonalBg, fadeBottom)
                )
            )
    ) {
        OrionSpinner(
            lobes = style.lobes,
            color = tonalFg.copy(alpha = 0.09f),
            size = 240.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 64.dp, y = (-20).dp),
            periodMs = 38_000
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = {
                            LauncherHaptics.playTick(context)
                            onBack()
                        },
                        shape = CircleShape,
                        color = tonalFg.copy(alpha = 0.14f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = tonalFg,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (!parentBreadcrumb.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = tonalFg.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = parentBreadcrumb,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = tonalFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        LauncherHaptics.playTick(context)
                        onClose()
                    },
                    shape = CircleShape,
                    color = tonalFg.copy(alpha = 0.14f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Settings",
                            tint = tonalFg,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(66.dp),
                contentAlignment = Alignment.Center
            ) {
                OrionSpinner(
                    lobes = style.lobes,
                    color = tonalFg.copy(alpha = 0.18f),
                    size = 66.dp,
                    periodMs = 20_000
                )
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = tonalFg,
                    modifier = Modifier.size(30.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        letterSpacing = (-0.5).sp,
                        lineHeight = 34.sp
                    ),
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun OrionPageFooter(
    style: OrionCategoryStyle,
    modifier: Modifier = Modifier
) {
    if (style.tip.isBlank()) return
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val (_, tonalFg) = remember(style.color, cs, isDark) {
        orionTonalPair(style.color, cs, isDark)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(88.dp),
            contentAlignment = Alignment.Center
        ) {
            OrionSpinner(
                lobes = style.lobes,
                color = tonalFg.copy(alpha = 0.12f),
                size = 88.dp,
                periodMs = 30_000
            )
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = tonalFg.copy(alpha = 0.72f),
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            text = style.tip,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun OrionInfoCard(
    text: String,
    title: String? = null,
    icon: ImageVector = Icons.Outlined.Info,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (bg, fg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = fg)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!title.isNullOrBlank()) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = fg)
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.86f))
        }
    }
}

@Composable
fun OrionSectionLabel(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            letterSpacing = 0.1.sp
        ),
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp)
    )
}

/**
 * Orion-Store style Quick Toggle tile: rounded rectangle when off, morphs into a filled pill when on.
 */
@Composable
fun OrionQuickTile(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    stateLabel: String? = null,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val cornerRadius by animateDpAsState(
        targetValue = if (checked) 36.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "orion_tile_radius"
    )
    val isDark = cs.background.luminance() < 0.5f
    val bg by animateColorAsState(
        targetValue = if (checked) cs.primary else if (isDark) Color(0xFF1A1C22) else cs.surfaceContainerHigh,
        animationSpec = tween(220),
        label = "orion_tile_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (checked) cs.onPrimary else cs.onSurface,
        animationSpec = tween(220),
        label = "orion_tile_fg"
    )
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        bounce.snapTo(0.74f)
        bounce.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 480f))
    }

    Row(
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bg)
            .clickable {
                LauncherHaptics.playClick(context)
                onClick()
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = bounce.value
                    scaleY = bounce.value
                }
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    lineHeight = 16.sp
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stateLabel ?: if (checked) "On" else "Off",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp
                ),
                color = fg.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Orion-Store style Bento Category Card with scalloped icon badge and corner watermark.
 */
@Composable
fun OrionBentoCard(
    title: String,
    description: String?,
    icon: ImageVector,
    accentColor: Color,
    lobes: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    badge: String? = null,
    footerContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val (containerColor, contentColor) = remember(cs.surfaceContainerHigh, cs.onSurface, accentColor, isDark) {
        orionTonalPair(accentColor, cs, isDark)
    }
    val badgeBg = remember(accentColor, isDark) {
        accentColor.copy(alpha = if (isDark) 0.26f else 0.22f)
    }
    val watermarkColor = remember(accentColor, isDark) {
        accentColor.copy(alpha = if (isDark) 0.15f else 0.18f)
    }

    Surface(
        onClick = {
            LauncherHaptics.playClick(context)
            onClick()
        },
        shape = RoundedCornerShape(28.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(28.dp))
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 28.dp, y = 28.dp)
                    .size(if (compact) 96.dp else 132.dp)
                    .background(watermarkColor, OrionScallopShape(lobes = lobes))
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(badgeBg, OrionScallopShape(lobes = lobes)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (!badge.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = badgeBg,
                            modifier = Modifier.widthIn(max = 92.dp)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp
                                ),
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (compact) 16.sp else 19.sp,
                            lineHeight = if (compact) 19.sp else 22.sp,
                            letterSpacing = (-0.2).sp
                        ),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!compact && !description.isNullOrBlank()) {
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            ),
                            color = contentColor.copy(alpha = 0.78f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (footerContent != null) {
                        Spacer(modifier = Modifier.height(3.dp))
                        CompositionLocalProvider(LocalContentColor provides contentColor) {
                            footerContent()
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// ORION-STORE SUBPAGE COMPONENT KIT
// =========================================================================

@Composable
fun OrionSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (_, tonalFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = formatOrionSectionTitle(title),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    letterSpacing = 0.1.sp
                ),
                color = tonalFg,
                modifier = Modifier.padding(start = 10.dp, top = 4.dp, bottom = 8.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp)),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content
        )
    }
}

@Composable
fun OrionRowSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val rowBg = if (isDark) Color(0xFF12141A) else cs.surfaceContainerHigh
    val baseMod = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(4.dp))
    Surface(
        modifier = if (onClick != null) baseMod.clickable(onClick = onClick) else baseMod,
        shape = RoundedCornerShape(4.dp),
        color = rowBg,
        contentColor = cs.onSurface
    ) {
        content()
    }
}

@Composable
fun OrionTonalIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = LocalOrionAccent.current,
    @Suppress("UNUSED_PARAMETER") lobes: Int = 6,
    size: Dp = 40.dp
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val bg = remember(tint, isDark) { tint.copy(alpha = if (isDark) 0.22f else 0.16f) }
    val fg = remember(tint, cs, isDark) {
        if (isDark) lerp(Color.White, tint, 0.35f) else lerp(Color(0xFF101418), tint, 0.55f)
    }
    Box(
        modifier = modifier
            .size(size)
            .background(bg, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

@Composable
fun OrionSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (tonalBg, tonalFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    val trackChecked = if (isDark) tonalFg else accent
    val thumbChecked = if (isDark) Color(0xFF0E1116) else Color.White

    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Default.Check else Icons.Default.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize)
            )
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = thumbChecked,
            checkedTrackColor = trackChecked,
            checkedIconColor = trackChecked,
            uncheckedThumbColor = cs.onSurfaceVariant,
            uncheckedTrackColor = tonalBg.copy(alpha = 0.55f),
            uncheckedBorderColor = cs.outline.copy(alpha = 0.35f),
            uncheckedIconColor = cs.surfaceContainerHigh
        )
    )
}

@Composable
fun OrionToggleRow(
    icon: ImageVector?,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    OrionRowSurface(
        onClick = if (enabled) {
            {
                LauncherHaptics.playClick(context)
                onCheckedChange(!checked)
            }
        } else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (icon != null) {
                OrionTonalIcon(icon = icon)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp
                    ),
                    color = cs.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
            OrionSwitch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = { next ->
                    LauncherHaptics.playClick(context)
                    onCheckedChange(next)
                }
            )
        }
    }
}

@Composable
fun OrionActionRow(
    icon: ImageVector?,
    title: String,
    subtitle: String? = null,
    meta: String? = null,
    tint: Color = LocalOrionAccent.current,
    trailingIcon: ImageVector = Icons.Outlined.ChevronRight,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val (_, tonalFg) = remember(tint, cs, isDark) { orionTonalPair(tint, cs, isDark) }
    OrionRowSurface(
        onClick = {
            LauncherHaptics.playClick(context)
            onClick()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (icon != null) {
                OrionTonalIcon(icon = icon, tint = tint)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.5.sp
                    ),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!meta.isNullOrBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = tonalFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = cs.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun OrionChoicePill(
    selected: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (tonalBg, tonalFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    val radius by animateDpAsState(
        targetValue = if (selected) 20.dp else 12.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "orion_choice_r"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) tonalBg else cs.surfaceContainer.copy(alpha = 0.78f),
        animationSpec = tween(180),
        label = "orion_choice_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) tonalFg else cs.onSurfaceVariant,
        animationSpec = tween(180),
        label = "orion_choice_fg"
    )

    Surface(
        onClick = {
            LauncherHaptics.playClick(context)
            onClick()
        },
        shape = RoundedCornerShape(radius),
        color = bg,
        contentColor = fg,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 12.5.sp
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OrionChoiceSlot(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") shape: Shape = RoundedCornerShape(16.dp),
    leadingIcon: (@Composable () -> Unit)? = null,
    label: @Composable () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (tonalBg, tonalFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    val radius by animateDpAsState(
        targetValue = if (selected) 20.dp else 12.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "orion_slot_r"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) tonalBg else cs.surfaceContainer.copy(alpha = 0.78f),
        animationSpec = tween(180),
        label = "orion_slot_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) tonalFg else cs.onSurfaceVariant,
        animationSpec = tween(180),
        label = "orion_slot_fg"
    )

    Surface(
        onClick = {
            LauncherHaptics.playClick(context)
            onClick()
        },
        shape = RoundedCornerShape(radius),
        color = bg,
        contentColor = fg,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                CompositionLocalProvider(LocalContentColor provides fg) {
                    leadingIcon()
                }
            } else if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
            }
            CompositionLocalProvider(LocalContentColor provides fg) {
                label()
            }
        }
    }
}

@Composable
fun orionSliderColors(): SliderColors {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (tonalBg, tonalFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    val active = if (isDark) tonalFg else accent
    return SliderDefaults.colors(
        thumbColor = active,
        activeTrackColor = active,
        inactiveTrackColor = tonalBg.copy(alpha = 0.65f),
        activeTickColor = cs.surface,
        inactiveTickColor = active.copy(alpha = 0.45f)
    )
}

@Composable
fun OrionSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    subtitle: String? = null,
    onValueChange: (Float) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (tonalBg, tonalFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    OrionRowSurface {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = cs.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = tonalBg
                ) {
                    Text(
                        text = valueLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = tonalFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                colors = orionSliderColors()
            )
        }
    }
}

@Composable
fun OrionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (_, tonalFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    val container = if (isDark) tonalFg else accent
    val contentCol = if (isDark) Color(0xFF0E1116) else Color.White
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = contentCol
        ),
        modifier = modifier.heightIn(min = 46.dp),
        content = content
    )
}

@Composable
fun OrionTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (tonalBg, tonalFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = tonalBg,
            contentColor = tonalFg
        ),
        modifier = modifier.heightIn(min = 46.dp),
        content = content
    )
}

@Composable
fun OrionDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.25f))
    )
}

@Composable
fun OrionThemeMockupCard(
    label: String,
    bgColor: Color,
    cardColor: Color,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(78.dp)
            .clickable {
                LauncherHaptics.playClick(context)
                onClick()
            }
    ) {
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(114.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(bgColor)
                .then(
                    if (selected) {
                        Modifier.background(Color.Transparent)
                    } else Modifier
                )
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = bgColor,
                border = androidx.compose.foundation.BorderStroke(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) cs.onSurface else cs.outline.copy(alpha = 0.24f)
                ),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(accentColor.copy(alpha = 0.85f))
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(cardColor)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(cardColor)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.5f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(cardColor.copy(alpha = 0.7f))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(cs.onSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = cs.surface,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp
            ),
            color = if (selected) cs.onSurface else cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OrionPaletteWheel(
    label: String,
    topColor: Color,
    bottomLeftColor: Color,
    bottomRightColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(66.dp)
            .clickable {
                LauncherHaptics.playClick(context)
                onClick()
            }
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(if (selected) cs.onSurface else Color.Transparent)
                .padding(if (selected) 3.dp else 0.dp)
                .clip(CircleShape)
        ) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = topColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true
                )
                drawArc(
                    color = bottomLeftColor,
                    startAngle = 90f,
                    sweepAngle = 90f,
                    useCenter = true
                )
                drawArc(
                    color = bottomRightColor,
                    startAngle = 0f,
                    sweepAngle = 90f,
                    useCenter = true
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp
            ),
            color = if (selected) cs.onSurface else cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
