package com.freelauncher.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.BuildConfig
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlinx.coroutines.launch

private data class OrionGuideFeature(
    val icon: ImageVector,
    val title: String,
    val subtitle: String
)

private data class OrionGuidePage(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val lobes: Int,
    val sectionTitle: String,
    val features: List<OrionGuideFeature>,
    val showDefaultLauncherButton: Boolean = false
)

@Composable
fun OnboardingSheet(
    onSetDefaultLauncher: () -> Unit,
    onCompleteOnboarding: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f

    val pages = remember {
        listOf(
            OrionGuidePage(
                title = "Welcome to Aether",
                subtitle = "Spatial, calm, and deeply customizable · v${BuildConfig.VERSION_NAME}",
                icon = Icons.Outlined.AutoAwesome,
                accent = Color(0xFF3B82F6),
                lobes = 9,
                sectionTitle = "Spatial Canvas",
                showDefaultLauncherButton = true,
                features = listOf(
                    OrionGuideFeature(Icons.Outlined.SwipeLeft, "Swipe Left → Widgets", "100×100 snap grid with stacked & Ginko HTML widgets"),
                    OrionGuideFeature(Icons.Outlined.SwipeRight, "Swipe Right → News", "Distraction-free RSS reader & Time Away wellbeing"),
                    OrionGuideFeature(Icons.Outlined.SwipeUp, "Swipe Up → App Drawer", "Switch between Neo Minimal, iOS Library, or Pixel Grid"),
                    OrionGuideFeature(Icons.Outlined.SwipeDown, "Swipe Down → Notifications", "Split notification & quick control shade")
                )
            ),
            OrionGuidePage(
                title = "Home & Scribble",
                subtitle = "Instant ink search and free-grid placement",
                icon = Icons.Outlined.Draw,
                accent = Color(0xFFF59E0B),
                lobes = 8,
                sectionTitle = "Home Gestures",
                features = listOf(
                    OrionGuideFeature(Icons.Outlined.Gesture, "Scribble to Search", "Draw letters anywhere in the lower zone to jump to apps"),
                    OrionGuideFeature(Icons.Outlined.GridView, "Detached Free Grid", "Long-press Home to drag clocks, dates, and actions freely"),
                    OrionGuideFeature(Icons.Outlined.Bedtime, "Double-Tap to Sleep", "Double-tap empty space on Home to lock the screen instantly"),
                    OrionGuideFeature(Icons.Outlined.Search, "Universal Finder", "Tap the Finder pill for apps, contacts, math & unit conversion")
                )
            ),
            OrionGuidePage(
                title = "Widgets & Ginko HTML",
                subtitle = "Precision stacking and live HTML/CSS/JS cards",
                icon = Icons.Outlined.Widgets,
                accent = Color(0xFF06B6D4),
                lobes = 6,
                sectionTitle = "Widget Deck",
                features = listOf(
                    OrionGuideFeature(Icons.Outlined.Code, "Ginko HTML Widgets", "Create or import HTML widgets with --sys-* theme tokens"),
                    OrionGuideFeature(Icons.Outlined.Layers, "Widget Stacking", "Unlock layout and stack multiple widgets into one swipeable slot"),
                    OrionGuideFeature(Icons.Outlined.CalendarMonth, "Bikram Sambat Calendar", "Native Nepali BS calendar with Devanagari numerals & events"),
                    OrionGuideFeature(Icons.Outlined.StickyNote2, "Sticky Notes", "Tap to jot quick notes or sync with a local text file")
                )
            ),
            OrionGuidePage(
                title = "Drawers & Power",
                subtitle = "Three app drawer engines and smart tools",
                icon = Icons.Outlined.Bolt,
                accent = Color(0xFF10B981),
                lobes = 7,
                sectionTitle = "App Experience",
                features = listOf(
                    OrionGuideFeature(Icons.Outlined.ViewModule, "Three Drawer Styles", "Choose Neo Minimal A–Z wave, iOS folders, or 3–7 col Pixel Grid"),
                    OrionGuideFeature(Icons.Outlined.Palette, "Themed & Icon Packs", "Apply third-party icon packs or adaptive Material You outlines"),
                    OrionGuideFeature(Icons.Outlined.AcUnit, "Smart Freeze Queue", "Freeze background clutter and add the Freeze Now Quick Tile"),
                    OrionGuideFeature(Icons.Outlined.Link, "Clean-URL Link Router", "Strip utm_*, fbclid & tracking parameters automatically")
                )
            ),
            OrionGuidePage(
                title = "Focus & Security",
                subtitle = "Built to keep you intentional and in control",
                icon = Icons.Outlined.Lock,
                accent = Color(0xFFEC4899),
                lobes = 9,
                sectionTitle = "Wellbeing & Privacy",
                features = listOf(
                    OrionGuideFeature(Icons.Outlined.HourglassBottom, "Time Away Dashboard", "Track pickups, screen budget, and hourly usage patterns"),
                    OrionGuideFeature(Icons.Outlined.Fingerprint, "Per-App Lock", "Protect sensitive apps with biometrics or a custom 4-digit PIN"),
                    OrionGuideFeature(Icons.Outlined.Spa, "Mindful Breathing Pause", "Optional calm pause before opening distracting apps"),
                    OrionGuideFeature(Icons.Outlined.Backup, "Local JSON Backup", "Export and restore your entire Aether setup anytime")
                )
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val currentPage = pages[pagerState.currentPage]
    val targetAccent by animateColorAsState(
        targetValue = currentPage.accent,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "orion_guide_accent"
    )
    val (tonalBg, tonalFg) = remember(targetAccent, cs, isDark) {
        orionTonalPair(targetAccent, cs, isDark)
    }
    val surfaceBg = if (isDark) Color(0xF7050608) else cs.surface.copy(alpha = 0.98f)

    androidx.activity.compose.BackHandler(enabled = true) {
        onDismiss()
    }

    CompositionLocalProvider(LocalOrionAccent provides targetAccent) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("onboarding_sheet"),
            color = surfaceBg,
            contentColor = cs.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                // Full-bleed Orion Page Hero
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .background(Brush.verticalGradient(listOf(tonalBg, surfaceBg)))
                ) {
                    OrionSpinner(
                        lobes = currentPage.lobes,
                        color = tonalFg.copy(alpha = 0.09f),
                        size = 240.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 64.dp, y = (-20).dp),
                        periodMs = 36_000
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
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = tonalFg.copy(alpha = 0.14f)
                            ) {
                                AnimatedContent(
                                    targetState = pagerState.currentPage + 1,
                                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                    label = "tour_step"
                                ) { step ->
                                    Text(
                                        text = "Aether Guide · $step / ${pages.size}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = tonalFg,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    LauncherHaptics.playTick(context)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(50),
                                color = tonalFg.copy(alpha = 0.14f),
                                modifier = Modifier.testTag("close_onboarding_button")
                            ) {
                                Text(
                                    text = "Skip",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = tonalFg,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier.size(64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OrionSpinner(
                                lobes = currentPage.lobes,
                                color = tonalFg.copy(alpha = 0.18f),
                                size = 64.dp,
                                periodMs = 20_000
                            )
                            Icon(
                                imageVector = currentPage.icon,
                                contentDescription = null,
                                tint = tonalFg,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = currentPage.title,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 28.sp,
                                    letterSpacing = (-0.5).sp
                                ),
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentPage.subtitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Page Body
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { pageIdx ->
                    val page = pages[pageIdx]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OrionSection(title = page.sectionTitle) {
                            page.features.forEach { feat ->
                                OrionRowSurface {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        OrionTonalIcon(icon = feat.icon, tint = page.accent)
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = feat.title,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 15.sp
                                                ),
                                                color = cs.onSurface
                                            )
                                            Text(
                                                text = feat.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (page.showDefaultLauncherButton) {
                            OrionSection(title = "Quick Setup") {
                                OrionActionRow(
                                    icon = Icons.Outlined.Home,
                                    title = "Set Aether as Default Home",
                                    subtitle = "Enable seamless home gestures & lock integration",
                                    tint = page.accent,
                                    onClick = onSetDefaultLauncher
                                )
                            }
                        }
                    }
                }

                // Orion Bottom Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(pages.size) { idx ->
                            val isActive = pagerState.currentPage == idx
                            val widthDp by animateDpAsState(
                                targetValue = if (isActive) 26.dp else 8.dp,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                                label = "guide_dot_w"
                            )
                            val dotColor by animateColorAsState(
                                targetValue = if (isActive) tonalFg else cs.onSurfaceVariant.copy(alpha = 0.30f),
                                label = "guide_dot_c"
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
                            OrionTonalButton(
                                onClick = {
                                    LauncherHaptics.playTick(context)
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                }
                            ) {
                                Text("Back")
                            }
                        }

                        if (pagerState.currentPage < pages.lastIndex) {
                            OrionButton(
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                }
                            ) {
                                Text("Next")
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            OrionButton(
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    onCompleteOnboarding()
                                },
                                modifier = Modifier.testTag("get_started_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Get Started")
                            }
                        }
                    }
                }
            }
        }
    }
}
