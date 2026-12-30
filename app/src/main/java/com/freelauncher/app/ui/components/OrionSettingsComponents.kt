package com.freelauncher.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    val bg by animateColorAsState(
        targetValue = if (checked) cs.primary else cs.surfaceContainerHigh.copy(alpha = 0.78f),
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
            .padding(horizontal = 15.dp),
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
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stateLabel ?: if (checked) "On" else "Off",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = fg.copy(alpha = 0.76f),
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
    val containerColor = remember(cs.surfaceContainerHigh, accentColor, isDark) {
        lerp(cs.surfaceContainerHigh, accentColor, if (isDark) 0.20f else 0.17f).copy(alpha = 0.90f)
    }
    val contentColor = remember(cs.onSurface, accentColor, isDark) {
        if (isDark) lerp(cs.onSurface, accentColor, 0.28f) else lerp(Color(0xFF101418), accentColor, 0.45f)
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
            // Decorative scalloped corner watermark
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 28.dp, y = 28.dp)
                    .size(if (compact) 98.dp else 132.dp)
                    .background(watermarkColor, OrionScallopShape(lobes = lobes))
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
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
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = badgeBg
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp
                                ),
                                color = contentColor,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (compact) 16.5.sp else 19.sp,
                            letterSpacing = (-0.2).sp
                        ),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!compact && !description.isNullOrBlank()) {
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = contentColor.copy(alpha = 0.78f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (footerContent != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        CompositionLocalProvider(LocalContentColor provides contentColor) {
                            footerContent()
                        }
                    }
                }
            }
        }
    }
}
