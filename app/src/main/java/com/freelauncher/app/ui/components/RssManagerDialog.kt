package com.freelauncher.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.freelauncher.app.data.db.RssFeedEntity

@Composable
fun RssManagerDialog(
    feeds: List<RssFeedEntity>,
    onAddFeed: (title: String, url: String) -> Unit,
    onUpdateFeed: (id: Long, title: String, url: String) -> Unit = { _, _, _ -> },
    onToggleFeed: (RssFeedEntity) -> Unit,
    onDeleteFeed: (Long) -> Unit,
    onManualRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    var formTitle by remember { mutableStateOf("") }
    var formUrl by remember { mutableStateOf("") }
    var isFormVisible by remember { mutableStateOf(false) }
    var editingFeedId by remember { mutableStateOf<Long?>(null) }

    val cs = MaterialTheme.colorScheme

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(28.dp))
                .border(0.75.dp, cs.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(28.dp))
                .testTag("rss_manager_dialog"),
            color = cs.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF14B8A6).copy(alpha = 0.16f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.RssFeed,
                                    contentDescription = null,
                                    tint = Color(0xFF14B8A6),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "RSS Feeds Manager",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 18.sp
                                ),
                                color = cs.onSurface
                            )
                            Text(
                                text = "${feeds.count { it.isEnabled }} of ${feeds.size} sources active",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = onManualRefresh,
                            shape = CircleShape,
                            color = cs.surfaceContainerHighest,
                            modifier = Modifier.size(36.dp).testTag("refresh_rss_in_dialog")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh Feeds",
                                    tint = cs.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = cs.surfaceContainerHighest,
                            modifier = Modifier.size(36.dp).testTag("close_rss_manager")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = cs.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Add / Edit Feed Form
                if (isFormVisible) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cs.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (editingFeedId != null) "Edit Feed Source" else "Add New Feed Source",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.primary
                            )
                            OutlinedTextField(
                                value = formTitle,
                                onValueChange = { formTitle = it },
                                label = { Text("Feed Name") },
                                placeholder = { Text("e.g. BBC News") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("new_feed_title_input")
                            )
                            OutlinedTextField(
                                value = formUrl,
                                onValueChange = { formUrl = it },
                                label = { Text("RSS Feed URL") },
                                placeholder = { Text("https://...") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("new_feed_url_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OrionTonalButton(
                                    onClick = {
                                        isFormVisible = false
                                        editingFeedId = null
                                        formTitle = ""
                                        formUrl = ""
                                    }
                                ) {
                                    Text("Cancel")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OrionButton(
                                    onClick = {
                                        if (formUrl.isNotBlank()) {
                                            val editId = editingFeedId
                                            if (editId != null) {
                                                onUpdateFeed(editId, formTitle, formUrl)
                                            } else {
                                                onAddFeed(formTitle, formUrl)
                                            }
                                            formTitle = ""
                                            formUrl = ""
                                            editingFeedId = null
                                            isFormVisible = false
                                        }
                                    }
                                ) {
                                    Text(if (editingFeedId != null) "Update Feed" else "Save Feed")
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                } else {
                    OrionButton(
                        onClick = {
                            editingFeedId = null
                            formTitle = ""
                            formUrl = ""
                            isFormVisible = true
                        },
                        modifier = Modifier.fillMaxWidth().testTag("open_add_feed_form")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add News Feed URL")
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    val presetDefaultFeeds = remember {
                        listOf(
                            "OnlineKhabar" to "https://www.onlinekhabar.com/feed",
                            "eKantipur" to "https://ekantipur.com/rss",
                            "Kathmandu Post" to "https://kathmandupost.com/rss",
                            "NY Times" to "https://rss.nytimes.com/services/xml/rss/nyt/HomePage.xml",
                            "Setopati" to "https://en.setopati.com/feed",
                            "Ratopati" to "https://www.ratopati.com/feed",
                            "Nepali Times" to "https://nepalitimes.com/feed",
                            "Himalayan Times" to "https://thehimalayantimes.com/feed",
                            "TechPana" to "https://www.techpana.com/feed"
                        )
                    }
                    val existingUrls = remember(feeds) { feeds.map { it.url.trim().lowercase() }.toSet() }
                    val missingPresets = remember(existingUrls) {
                        presetDefaultFeeds.filter { it.second.lowercase() !in existingUrls }
                    }
                    if (missingPresets.isNotEmpty()) {
                        Text(
                            text = "QUICK ADD FEEDS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = cs.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(missingPresets, key = { it.second }) { (presetTitle, presetUrl) ->
                                OrionChoiceSlot(
                                    label = { Text("+ $presetTitle") },
                                    selected = false,
                                    onClick = { onAddFeed(presetTitle, presetUrl) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                // Segmented Orion Feed List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp)),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(feeds, key = { it.id }) { feed ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cs.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = feed.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (feed.isEnabled) cs.onSurface else cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = feed.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OrionSwitch(
                                        checked = feed.isEnabled,
                                        onCheckedChange = { onToggleFeed(feed) }
                                    )
                                    IconButton(
                                        onClick = {
                                            editingFeedId = feed.id
                                            formTitle = feed.title
                                            formUrl = feed.url
                                            isFormVisible = true
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit Feed",
                                            tint = cs.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteFeed(feed.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete Feed",
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
