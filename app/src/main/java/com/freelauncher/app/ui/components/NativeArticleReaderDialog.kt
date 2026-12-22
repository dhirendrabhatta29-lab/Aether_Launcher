package com.freelauncher.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.freelauncher.app.data.service.ArticleCacheService
import com.freelauncher.app.data.service.CachedArticleContent

@Composable
fun NativeArticleReaderDialog(
    url: String,
    title: String,
    sourceName: String,
    snippet: String,
    onOpenInBrowser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var content by remember(url) { mutableStateOf(ArticleCacheService.getCachedIfAvailable(context, url, title)) }
    var isLoading by remember(url) { mutableStateOf(content == null) }
    var fontSizeSp by remember { mutableFloatStateOf(16f) }

    LaunchedEffect(url) {
        if (content == null) {
            isLoading = true
            content = ArticleCacheService.fetchOrLoadArticle(context, url, title, snippet)
            isLoading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E1118))
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = Color(0xFF0E1118)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Reader Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sourceName.ifBlank { "Aether Reader" }.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = Color(0xFF8AB4F8)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TextButton(
                            onClick = { fontSizeSp = (fontSizeSp - 1.5f).coerceAtLeast(13f) },
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text("A-", color = Color.White.copy(alpha = 0.85f))
                        }
                        TextButton(
                            onClick = { fontSizeSp = (fontSizeSp + 1.5f).coerceAtMost(24f) },
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text("A+", color = Color.White.copy(alpha = 0.85f))
                        }
                        IconButton(onClick = { onOpenInBrowser(url) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = "Open in Browser",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Reader",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                if (isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = Color(0xFF8AB4F8))
                            Text(
                                text = "Caching story for distraction-free reading...",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                    }
                } else {
                    val article = content ?: CachedArticleContent(url, title, listOf(snippet))
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item(key = "reader_title") {
                            Text(
                                text = article.title,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 32.sp
                                ),
                                color = Color.White
                            )
                        }
                        itemsIndexed(article.paragraphs) { _, paragraph ->
                            Text(
                                text = paragraph,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * 1.58f).sp
                                ),
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        item(key = "reader_footer") {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { onOpenInBrowser(url) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open Original Article in Browser", color = Color(0xFF8AB4F8))
                            }
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                }
            }
        }
    }
}
