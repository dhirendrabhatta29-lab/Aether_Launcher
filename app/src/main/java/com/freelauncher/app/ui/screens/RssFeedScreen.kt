package com.freelauncher.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.data.db.RssArticleEntity
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.TrackScrollHaptics
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import java.util.concurrent.TimeUnit

@Composable
fun RssFeedScreen(
    state: LauncherUiState,
    onNavigate: (LauncherScreen) -> Unit,
    onOpenArticle: (String) -> Unit,
    onManualRefresh: () -> Unit,
    onOpenAddFeedDialog: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onSwipeDirection: (com.freelauncher.app.ui.viewmodel.SwipeDirection) -> Unit = {},
    disableHorizontalSwipe: Boolean = false,
    modifier: Modifier = Modifier
) {
    // Predictive back to Home is handled by MainActivity's PredictiveBackHandler with live Home preview

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    var totalDragX by remember { mutableFloatStateOf(0f) }
    var totalDragY by remember { mutableFloatStateOf(0f) }
    val lazyListState = rememberLazyListState()
    TrackScrollHaptics(lazyListState)
    var activeReaderArticle by remember { mutableStateOf<RssArticleEntity?>(null) }

    val horizontalSwipeMod = if (!disableHorizontalSwipe) {
        Modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = {
                    totalDragX = 0f
                },
                onDragEnd = {
                    val threshold = 65f
                    if (totalDragX > threshold) {
                        onSwipeDirection(com.freelauncher.app.ui.viewmodel.SwipeDirection.RIGHT)
                    } else if (totalDragX < -threshold) {
                        onSwipeDirection(com.freelauncher.app.ui.viewmodel.SwipeDirection.LEFT)
                    }
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    totalDragX += dragAmount
                }
            )
        }
    } else Modifier

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = if (isLandscape) 8.dp else 20.dp)
            .navigationBarsPadding()
            .then(horizontalSwipeMod)
            .testTag("rss_feed_screen_root")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onNavigate(LauncherScreen.HOME) },
                modifier = Modifier.testTag("rss_back_to_home")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Home",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            val rssScope = rememberCoroutineScope()
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        LauncherHaptics.playTick(context)
                        rssScope.launch { lazyListState.animateScrollToItem(0) }
                    }
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "news",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.5).sp,
                        fontSize = 32.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (state.articles.isNotEmpty()) {
                    Text(
                        text = "${state.articles.size} stories",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        LauncherHaptics.playClick(context)
                        onManualRefresh()
                    },
                    modifier = Modifier.testTag("rss_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh Feed",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = {
                        LauncherHaptics.playClick(context)
                        onOpenAddFeedDialog()
                    },
                    modifier = Modifier.testTag("rss_add_feed_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Manage Feeds",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = {
                        LauncherHaptics.playClick(context)
                        onOpenSettings()
                    },
                    modifier = Modifier.testTag("rss_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Launcher Settings",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Sync Status Message
        if (state.rssSyncMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.rssSyncMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Unique Articles with strict deduplication check
        val uniqueArticles = remember(state.articles) {
            val seen = mutableSetOf<String>()
            val list = mutableListOf<RssArticleEntity>()
            for (article in state.articles) {
                val cleanLink = article.link.trim().lowercase().removeSuffix("/")
                val cleanTitle = article.title.lowercase().replace("[^a-z0-9]".toRegex(), "").take(35)
                val key = if (cleanLink.isNotBlank()) cleanLink else cleanTitle
                if (key.isNotBlank() && !seen.contains(key) && !seen.contains(cleanTitle)) {
                    seen.add(key)
                    seen.add(cleanTitle)
                    list.add(article)
                }
            }
            list
        }

        // Battery-efficient foreground lazy cache for top 4 visible stories
        LaunchedEffect(uniqueArticles) {
            if (uniqueArticles.isNotEmpty()) {
                com.freelauncher.app.data.service.ArticleCacheService.preCacheTopArticles(
                    context = context,
                    articles = uniqueArticles.take(4).map { it.link to it.title }
                )
            }
        }

        // Article List
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 24.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uniqueArticles.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 60.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (state.isSyncingRss) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Fetching latest news...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            } else {
                                Text(
                                    text = "No articles yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(onClick = onManualRefresh) {
                                    Text("Tap to Refresh")
                                }
                            }
                        }
                    }
                }
            } else {
                if (isLandscape) {
                    val articleRows = uniqueArticles.chunked(2)
                    items(
                        items = articleRows,
                        key = { row -> row.first().link.ifBlank { "${row.first().id}#${row.first().title}" } }
                    ) { rowArticles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            rowArticles.forEach { article ->
                                RssArticleItem(
                                    article = article,
                                    compactMode = state.rssCompactMode,
                                    showThumbnails = state.rssShowThumbnails,
                                    fontScale = state.rssFontScale,
                                    onClick = {
                                        if (article.link.isNotBlank()) {
                                            activeReaderArticle = article
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowArticles.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(uniqueArticles, key = { it.link.ifBlank { "${it.id}#${it.title}" } }) { article ->
                        RssArticleItem(
                            article = article,
                            compactMode = state.rssCompactMode,
                            showThumbnails = state.rssShowThumbnails,
                            fontScale = state.rssFontScale,
                            onClick = {
                                if (article.link.isNotBlank()) {
                                    activeReaderArticle = article
                                }
                            }
                        )
                    }
                }

                // Add News Feed Button at bottom of feed
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onOpenAddFeedDialog,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_feed_footer_button"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("+ Add News Feed", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    val readerItem = activeReaderArticle
    if (readerItem != null) {
        com.freelauncher.app.ui.components.NativeArticleReaderDialog(
            url = readerItem.link,
            title = readerItem.title,
            sourceName = readerItem.sourceName,
            snippet = readerItem.description,
            onOpenInBrowser = { link ->
                activeReaderArticle = null
                onOpenArticle(link)
            },
            onDismiss = { activeReaderArticle = null }
        )
    }
}

@Composable
fun RssArticleItem(
    article: RssArticleEntity,
    compactMode: Boolean = false,
    showThumbnails: Boolean = true,
    fontScale: Float = 1.0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val relativeTime = remember(article.pubTimeMillis) {
        formatRelativeTime(article.pubTimeMillis)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = if (compactMode) 5.dp else 8.dp)
            .testTag("article_item_${article.id}")
    ) {
        if (showThumbnails && !compactMode && article.imageUrl.isNotBlank()) {
            coil.compose.AsyncImage(
                model = article.imageUrl,
                contentDescription = article.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Article Title
        Text(
            text = article.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (compactMode) FontWeight.Medium else FontWeight.Normal,
                fontSize = (if (compactMode) 15.sp else 17.sp) * fontScale,
                lineHeight = (if (compactMode) 20.sp else 23.sp) * fontScale
            ),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Source & Time
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = article.sourceName.ifBlank { "News" },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = " • ",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = relativeTime,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        // Optional short clean description
        if (!compactMode && article.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = article.description,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp * fontScale,
                    lineHeight = 18.sp * fontScale
                ),
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        )
    }
}

private fun formatRelativeTime(millis: Long): String {
    val diff = System.currentTimeMillis() - millis
    if (diff < 0) return "Just now"
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)
    val days = TimeUnit.MILLISECONDS.toDays(diff)

    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m"
        hours < 24 -> "${hours}h"
        days < 7 -> "${days}d"
        else -> "${days / 7}w"
    }
}
