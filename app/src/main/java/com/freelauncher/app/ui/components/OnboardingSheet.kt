package com.freelauncher.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.freelauncher.app.BuildConfig
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun OnboardingSheet(
    onSetDefaultLauncher: () -> Unit,
    onCompleteOnboarding: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val totalPages = 5
    val pagerState = rememberPagerState(pageCount = { totalPages })

    val accentColors = listOf(
        MaterialTheme.colorScheme.primary,
        Color(0xFF38BDF8),
        Color(0xFFA78BFA),
        Color(0xFF2DD4BF),
        Color(0xFFFBBF24)
    )
    val targetAccent by animateColorAsState(
        targetValue = accentColors[pagerState.currentPage.coerceIn(0, accentColors.lastIndex)],
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "onboarding_accent"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "onboarding_ambient")
    val orbitPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_phase"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("onboarding_sheet")
        ) {
            // Animated ambient aurora backdrop
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx1 = size.width * (0.28f + 0.14f * cos(orbitPhase))
                val cy1 = size.height * (0.18f + 0.08f * sin(orbitPhase))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(targetAccent.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(cx1, cy1),
                        radius = size.minDimension * 0.85f
                    ),
                    center = Offset(cx1, cy1),
                    radius = size.minDimension * 0.85f
                )

                val cx2 = size.width * (0.76f - 0.12f * sin(orbitPhase * 0.8f))
                val cy2 = size.height * (0.78f + 0.07f * cos(orbitPhase * 0.8f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(targetAccent.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(cx2, cy2),
                        radius = size.minDimension * 0.72f
                    ),
                    center = Offset(cx2, cy2),
                    radius = size.minDimension * 0.72f
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = targetAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, targetAccent.copy(alpha = 0.35f))
                    ) {
                        AnimatedContent(
                            targetState = pagerState.currentPage + 1,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                            label = "step_counter"
                        ) { stepNum ->
                            Text(
                                text = "TOUR  $stepNum / $totalPages",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp
                                ),
                                color = targetAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            LauncherHaptics.playTick(context)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("close_onboarding_button")
                    ) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                // Parallax Pager
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 8.dp)
                ) { page ->
                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
                    val absOffset = abs(pageOffset)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val scale = 1f - (absOffset * 0.06f)
                                scaleX = scale
                                scaleY = scale
                                alpha = (1f - absOffset * 0.45f).coerceIn(0.4f, 1f)
                                translationX = pageOffset * -28f
                            }
                    ) {
                        when (page) {
                            0 -> OnboardingWelcomeSlide(
                                accent = targetAccent,
                                pulseScale = pulseScale,
                                onSetDefaultLauncher = onSetDefaultLauncher
                            )
                            1 -> OnboardingGesturesSlide(
                                accent = targetAccent,
                                orbitPhase = orbitPhase
                            )
                            2 -> OnboardingScribbleAndFinderSlide(
                                accent = targetAccent,
                                progress = pulseScale
                            )
                            3 -> OnboardingThemingAndGridSlide(
                                accent = targetAccent,
                                shimmerProgress = pulseScale
                            )
                            else -> OnboardingFocusAndAiSlide(
                                accent = targetAccent,
                                pulsePhase = pulseScale
                            )
                        }
                    }
                }

                // Bottom Navigation Controls with morphing pill indicators
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(totalPages) { idx ->
                            val isActive = pagerState.currentPage == idx
                            val widthDp by animateDpAsState(
                                targetValue = if (isActive) 28.dp else 8.dp,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                                label = "dot_width"
                            )
                            val dotColor by animateColorAsState(
                                targetValue = if (isActive) targetAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                label = "dot_color"
                            )
                            Box(
                                modifier = Modifier
                                    .height(8.dp)
                                    .width(widthDp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .clickable {
                                        LauncherHaptics.playTick(context)
                                        scope.launch { pagerState.animateScrollToPage(idx) }
                                    }
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pagerState.currentPage > 0) {
                            OutlinedButton(
                                onClick = {
                                    LauncherHaptics.playTick(context)
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            ) {
                                Text("Back")
                            }
                        }

                        if (pagerState.currentPage < totalPages - 1) {
                            Button(
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = targetAccent)
                            ) {
                                Text("Next", fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            Button(
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    onCompleteOnboarding()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = targetAccent),
                                modifier = Modifier.testTag("get_started_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Get Started", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingWelcomeSlide(
    accent: Color,
    pulseScale: Float,
    onSetDefaultLauncher: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
    ) {
        // Animated pulsing rings around launcher icon
        Box(
            modifier = Modifier.size(152.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r1 = size.minDimension * (0.30f + 0.18f * pulseScale)
                drawCircle(
                    color = accent.copy(alpha = (1f - pulseScale) * 0.42f),
                    radius = r1,
                    style = Stroke(width = 3.dp.toPx())
                )
                val secondPhase = (pulseScale + 0.5f) % 1f
                val r2 = size.minDimension * (0.30f + 0.18f * secondPhase)
                drawCircle(
                    color = accent.copy(alpha = (1f - secondPhase) * 0.28f),
                    radius = r2,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
                shadowElevation = 10.dp,
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AndroidView(
                        factory = { ctx ->
                            android.widget.ImageView(ctx).apply {
                                setImageDrawable(ctx.packageManager.getApplicationIcon(ctx.packageName))
                            }
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Aether Launcher",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = accent.copy(alpha = 0.15f)
            ) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME} · Fast, Tactile & Intelligent",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accent,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }

        Text(
            text = "A calm Android Home engineered with Liquid Glass surfaces, FreeGrid layout freedom, Scribble-to-Search, Bikram Sambat Calendar, and Gemini AI.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Home, contentDescription = null, tint = accent)
                    Column {
                        Text(
                            text = "Make Aether Your Default Home",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Pressing your system Home gesture will return straight to Aether.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Button(
                    onClick = onSetDefaultLauncher,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("set_default_launcher_button")
                ) {
                    Icon(Icons.Outlined.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Set Aether as Default", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun OnboardingGesturesSlide(
    accent: Color,
    orbitPhase: Float
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Spatial 2D Navigation",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = "Every edge of your Home screen flows smoothly with 1:1 Samsung-style physics.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Live animated directional compass canvas
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = center
                    val wave = 0.5f + 0.5f * sin(orbitPhase * 2f)
                    drawCircle(
                        color = accent.copy(alpha = 0.22f + 0.16f * wave),
                        radius = 22.dp.toPx(),
                        center = c,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = accent.copy(alpha = 0.85f),
                        radius = 6.dp.toPx(),
                        center = c
                    )
                    // Crosshair motion ticks
                    val dist = (34 + wave * 12).dp.toPx()
                    listOf(
                        Offset(c.x, c.y - dist),
                        Offset(c.x, c.y + dist),
                        Offset(c.x - dist * 1.4f, c.y),
                        Offset(c.x + dist * 1.4f, c.y)
                    ).forEach { pt ->
                        drawLine(
                            color = accent.copy(alpha = 0.5f),
                            start = c,
                            end = pt,
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(color = accent, radius = 4.dp.toPx(), center = pt)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("← Quick Access", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accent)
                    Text("News & Widgets →", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accent)
                }
                Column(
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("↓ Notifications / Controls", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Text("↑ All Apps & Finder", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OnboardingInfoCard(
                icon = Icons.Outlined.Apps,
                title = "All Apps Drawer",
                subtitle = "Minimal list, iOS App Library folders & rearrangeable apps.",
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            OnboardingInfoCard(
                icon = Icons.Outlined.Notifications,
                title = "Split Shade Swipe",
                subtitle = "Swipe top-left for notifications or top-right for Quick Controls.",
                accent = accent,
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OnboardingInfoCard(
                icon = Icons.Outlined.Widgets,
                title = "6×12 Snap Widgets",
                subtitle = "Bikram Sambat calendar, World Clock, Countdown & system widgets.",
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            OnboardingInfoCard(
                icon = Icons.Outlined.SwapHoriz,
                title = "2D Page Manager",
                subtitle = "Assign any screen to Top, Left, Right or Bottom swipe slots.",
                accent = accent,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun OnboardingScribbleAndFinderSlide(
    accent: Color,
    progress: Float
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Scribble & Adaptive Finder",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = "Draw letters directly on Home to launch apps without opening a keyboard — or search everything globally.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Animated glowing handwriting stroke preview
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pts = listOf(
                        Offset(size.width * 0.16f, size.height * 0.72f),
                        Offset(size.width * 0.25f, size.height * 0.24f),
                        Offset(size.width * 0.34f, size.height * 0.72f),
                        Offset(size.width * 0.20f, size.height * 0.50f),
                        Offset(size.width * 0.31f, size.height * 0.50f)
                    )
                    val animatedCount = ((pts.size - 1) * (0.25f + 0.75f * progress)).coerceIn(0f, (pts.size - 1).toFloat())
                    val fullSegments = animatedCount.toInt()
                    for (i in 0 until fullSegments) {
                        if (i == 2) continue // lift pen for crossbar
                        drawLine(
                            color = accent,
                            start = pts[i],
                            end = pts[i + 1],
                            strokeWidth = 5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    if (fullSegments < pts.size - 1 && fullSegments != 2) {
                        val frac = animatedCount - fullSegments
                        val p0 = pts[fullSegments]
                        val p1 = pts[fullSegments + 1]
                        val tip = Offset(p0.x + (p1.x - p0.x) * frac, p0.y + (p1.y - p0.y) * frac)
                        drawLine(color = accent, start = p0, end = tip, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(color = Color.White, radius = 4.dp.toPx(), center = tip)
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.CenterEnd).width(170.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.18f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Google Photos", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            Text("Preferred", style = MaterialTheme.typography.labelSmall, color = accent)
                        }
                    }
                    Text(
                        text = "Finder learns which app you prefer for queries like \"gallery\"",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        OnboardingFeatureRow(
            icon = Icons.Outlined.Draw,
            title = "Instant Handwriting Filter",
            subtitle = "Fuzzy matching launches top matches effortlessly on stroke completion.",
            accent = accent
        )
        OnboardingFeatureRow(
            icon = Icons.Outlined.Search,
            title = "Universal OneUI Finder",
            subtitle = "Search apps, media thumbnails, contacts, settings, calculator & Chrome web ('?').",
            accent = accent
        )
        OnboardingFeatureRow(
            icon = Icons.Outlined.Tune,
            title = "Movable Finder Dock",
            subtitle = "Position the Home Finder pill left, center, or right and adjust height in Settings.",
            accent = accent
        )
    }
}

@Composable
private fun OnboardingThemingAndGridSlide(
    accent: Color,
    shimmerProgress: Float
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Themes Studio, Liquid Glass & FreeGrid",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = "Dial in every color, surface refraction, and Home element coordinate independently.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Animated Liquid Glass specular sheen preview
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
        ) {
            Box {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val x = size.width * (-0.3f + 1.6f * shimmerProgress)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, accent.copy(alpha = 0.16f), Color.White.copy(alpha = 0.14f), Color.Transparent),
                            start = Offset(x - 140f, 0f),
                            end = Offset(x + 140f, size.height)
                        )
                    )
                    // Mini FreeGrid dots
                    for (gx in 1..5) {
                        for (gy in 1..3) {
                            drawCircle(
                                color = accent.copy(alpha = 0.25f),
                                radius = 2.dp.toPx(),
                                center = Offset(size.width * gx / 6f, size.height * gy / 4f)
                            )
                        }
                    }
                    drawRoundRect(
                        color = accent.copy(alpha = 0.35f),
                        topLeft = Offset(size.width * 0.14f, size.height * 0.22f),
                        size = Size(size.width * 0.30f, size.height * 0.28f),
                        cornerRadius = CornerRadius(12f, 12f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = accent.copy(alpha = 0.35f),
                        topLeft = Offset(size.width * 0.56f, size.height * 0.52f),
                        size = Size(size.width * 0.30f, size.height * 0.28f),
                        cornerRadius = CornerRadius(12f, 12f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "DETACHED FREEGRID · LIQUID GLASS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = accent
                    )
                    Text(
                        text = "20 Palettes × 9 Accent Hues × 4 Contrast Modes × AGSL Water-Wave Unlock",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        OnboardingFeatureRow(
            icon = Icons.Outlined.Palette,
            title = "Aether Theme Engine",
            subtitle = "Choose from Liquid, Frosted, Crystal Glass, Obsidian Smoke, or AMOLED Contrast.",
            accent = accent
        )
        OnboardingFeatureRow(
            icon = Icons.Outlined.OpenWith,
            title = "Detached Home FreeGrid",
            subtitle = "Long-press Home to drag Clock, Date, Weather, Quick Icons & Greeting freely.",
            accent = accent
        )
        OnboardingFeatureRow(
            icon = Icons.Outlined.Fingerprint,
            title = "AGSL Water-Wave Unlock",
            subtitle = "Calibrate the fingerprint origin ripple right to your phone's sensor position.",
            accent = accent
        )
    }
}

@Composable
private fun OnboardingFocusAndAiSlide(
    accent: Color,
    pulsePhase: Float
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Gemini AI, Time Away & Backups",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = "Thoughtful AI automation and wellbeing tools designed to keep you intentional.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.32f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = accent.copy(alpha = 0.2f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = accent,
                            startAngle = -90f,
                            sweepAngle = 220f + 75f * sin(pulsePhase * 2f * PI).toFloat(),
                            useCenter = false,
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = accent)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Gemini AI Suite", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = "Auto-style unthemed app icons, generate custom interactive widgets & smart-sort folders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        OnboardingFeatureRow(
            icon = Icons.Outlined.Spa,
            title = "Time Away & Mindful Pause",
            subtitle = "Track idle streaks, category budgets, wind-down rhythm & lock distracting apps.",
            accent = accent
        )
        OnboardingFeatureRow(
            icon = Icons.Outlined.AutoAwesome,
            title = "Gemini Icon Pack Assistant",
            subtitle = "Analyzes any icon pack and styles your unthemed icons to match automatically.",
            accent = accent
        )
        OnboardingFeatureRow(
            icon = Icons.Outlined.Backup,
            title = "Full Settings Backup & Updates",
            subtitle = "Export/restore every theme, FreeGrid layout, RSS feed & update directly from Settings.",
            accent = accent
        )
    }
}

@Composable
private fun OnboardingInfoCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
