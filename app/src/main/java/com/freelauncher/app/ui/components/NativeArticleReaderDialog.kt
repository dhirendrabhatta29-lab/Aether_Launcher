package com.freelauncher.app.ui.components

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.RecordVoiceOver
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.freelauncher.app.data.service.ArticleCacheService
import com.freelauncher.app.data.service.CachedArticleContent
import java.util.Locale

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

    val readerPrefs = remember(context) {
        context.getSharedPreferences("aether_reader_prefs", android.content.Context.MODE_PRIVATE)
    }
    var savedVoiceName by remember { mutableStateOf(readerPrefs.getString("tts_voice_name", "") ?: "") }
    var availableVoices by remember { mutableStateOf<List<Voice>>(emptyList()) }
    var activeVoiceName by remember { mutableStateOf("") }
    var showVoicePicker by remember { mutableStateOf(false) }

    var ttsReady by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var currentSpeakingParagraphIdx by remember { mutableIntStateOf(-1) }
    var speechRate by remember { mutableFloatStateOf(1.0f) }
    var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }

    fun voiceScore(v: Voice): Int {
        val name = v.name.lowercase(Locale.ROOT)
        var score = v.quality
        if (name.contains("neural") || name.contains("-tpf-") || name.contains("-sfg-") ||
            name.contains("-iol-") || name.contains("-gba-") || name.contains("-x-")
        ) score += 250
        if (!v.isNetworkConnectionRequired) score += 60
        if (name.contains("espeak") || name.contains("pico")) score -= 500
        return score
    }

    fun formatVoiceLabel(v: Voice, index: Int): String {
        val loc = v.locale.displayCountry.ifBlank { v.locale.language.uppercase(Locale.ROOT) }
        val q = when {
            v.quality >= Voice.QUALITY_VERY_HIGH -> "Studio"
            v.quality >= Voice.QUALITY_HIGH -> "Natural"
            else -> "Standard"
        }
        val net = if (v.isNetworkConnectionRequired) " · HD" else ""
        return "$loc $q #${index + 1}$net"
    }

    DisposableEffect(context) {
        var tts: TextToSpeech? = null
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val devLocale = Locale.getDefault()
                engine.language = devLocale
                engine.setPitch(0.94f)
                val langVoices = engine.voices
                    ?.filter { it.locale.language == devLocale.language }
                    ?.sortedByDescending { voiceScore(it) }
                    .orEmpty()
                val fallbackVoices = if (langVoices.isEmpty()) {
                    engine.voices?.sortedByDescending { voiceScore(it) }?.take(12).orEmpty()
                } else {
                    langVoices.take(15)
                }
                availableVoices = fallbackVoices
                val preferred = fallbackVoices.firstOrNull { it.name == savedVoiceName }
                    ?: fallbackVoices.firstOrNull()
                if (preferred != null) {
                    try {
                        engine.voice = preferred
                        activeVoiceName = preferred.name
                    } catch (_: Throwable) {}
                }
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val idx = utteranceId?.removePrefix("p_")?.toIntOrNull()
                        if (idx != null) currentSpeakingParagraphIdx = idx
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == "end") {
                            isSpeaking = false
                            currentSpeakingParagraphIdx = -1
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isSpeaking = false
                        currentSpeakingParagraphIdx = -1
                    }
                })
                ttsReady = true
            }
        }
        ttsInstance = tts
        onDispose {
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Throwable) {}
            ttsInstance = null
        }
    }

    fun startReadAloud(article: CachedArticleContent) {
        val tts = ttsInstance ?: return
        if (!ttsReady) {
            android.widget.Toast.makeText(context, "Speech engine initializing...", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        tts.stop()
        tts.setSpeechRate(speechRate)
        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceAtLeast(1000)
        tts.speak(article.title, TextToSpeech.QUEUE_FLUSH, null, "title")
        article.paragraphs.forEachIndexed { idx, para ->
            val clean = para.trim()
            if (clean.isNotEmpty()) {
                val id = if (idx == article.paragraphs.lastIndex) "end" else "p_$idx"
                if (clean.length <= maxLen) {
                    tts.speak(clean, TextToSpeech.QUEUE_ADD, null, id)
                } else {
                    var start = 0
                    while (start < clean.length) {
                        val end = (start + maxLen).coerceAtMost(clean.length)
                        val chunkId = if (end == clean.length && idx == article.paragraphs.lastIndex) "end" else "p_$idx"
                        tts.speak(clean.substring(start, end), TextToSpeech.QUEUE_ADD, null, chunkId)
                        start = end
                    }
                }
            }
        }
        isSpeaking = true
    }

    fun stopReadAloud() {
        try {
            ttsInstance?.stop()
        } catch (_: Throwable) {}
        isSpeaking = false
        currentSpeakingParagraphIdx = -1
    }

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
                        if (!isLoading) {
                            val currentArticle = content ?: CachedArticleContent(url, title, listOf(snippet))
                            if (isSpeaking) {
                                TextButton(
                                    onClick = {
                                        val nextRate = when {
                                            speechRate < 1.15f -> 1.25f
                                            speechRate < 1.40f -> 1.5f
                                            else -> 1.0f
                                        }
                                        speechRate = nextRate
                                        startReadAloud(currentArticle)
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text("${speechRate}x", color = Color(0xFF8AB4F8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (availableVoices.isNotEmpty()) {
                                IconButton(onClick = { showVoicePicker = true }) {
                                    Icon(
                                        imageVector = Icons.Outlined.RecordVoiceOver,
                                        contentDescription = "Choose Reader Voice",
                                        tint = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (isSpeaking) stopReadAloud() else startReadAloud(currentArticle)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = if (isSpeaking) "Stop Reading" else "Read Article Aloud",
                                    tint = if (isSpeaking) Color(0xFF8AB4F8) else Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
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
                        IconButton(onClick = {
                            stopReadAloud()
                            onDismiss()
                        }) {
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
                        itemsIndexed(article.paragraphs) { idx, paragraph ->
                            val isActivePara = isSpeaking && currentSpeakingParagraphIdx == idx
                            Text(
                                text = paragraph,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * 1.58f).sp
                                ),
                                color = if (isActivePara) Color(0xFFD2E3FC) else Color.White.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isActivePara) Color(0xFF8AB4F8).copy(alpha = 0.12f) else Color.Transparent)
                                    .padding(horizontal = if (isActivePara) 8.dp else 0.dp, vertical = if (isActivePara) 4.dp else 0.dp)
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

    if (showVoicePicker) {
        AlertDialog(
            onDismissRequest = { showVoicePicker = false },
            containerColor = Color(0xFF151923),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.88f),
            title = { Text("Reader Voice", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(availableVoices) { idx, voice ->
                        val selected = voice.name == activeVoiceName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) Color(0xFF8AB4F8).copy(alpha = 0.16f) else Color.Transparent)
                                .clickable {
                                    activeVoiceName = voice.name
                                    savedVoiceName = voice.name
                                    readerPrefs.edit().putString("tts_voice_name", voice.name).apply()
                                    try {
                                        ttsInstance?.voice = voice
                                        ttsInstance?.setPitch(0.94f)
                                    } catch (_: Throwable) {}
                                    showVoicePicker = false
                                    if (isSpeaking) {
                                        val currentArticle = content ?: CachedArticleContent(url, title, listOf(snippet))
                                        startReadAloud(currentArticle)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = formatVoiceLabel(voice, idx),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color(0xFF8AB4F8) else Color.White
                                )
                                Text(
                                    text = voice.name,
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.45f),
                                    maxLines = 1
                                )
                            }
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF8AB4F8), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVoicePicker = false }) {
                    Text("Close", color = Color(0xFF8AB4F8))
                }
            }
        )
    }
}
