package com.freelauncher.app.data.service

import android.content.Context
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.ui.util.ScribbleStroke
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.Ink
import com.google.mlkit.vision.digitalink.RecognitionContext
import com.google.mlkit.vision.digitalink.RecognitionResult
import com.google.mlkit.vision.digitalink.WritingArea
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class ScribbleRecognitionOutput(
    val candidates: List<String>,
    val source: String
)

/**
 * On-device ML Kit Digital Ink Recognition service with instant offline geometric fallback.
 * Performs asynchronous handwriting recognition off the UI thread,
 * supporting multi-stroke handwriting, writing-area context, and installed-app disambiguation.
 */
class ScribbleRecognizer(
    private val context: Context,
    languageTag: String = "en-US"
) {

    private var recognizer: DigitalInkRecognizer? = null
    private var model: DigitalInkRecognitionModel? = null
    @Volatile private var isDownloadingModel = false
    @Volatile private var isModelReady = false
    @Volatile private var mlKitDownloadFailed = false
    @Volatile private var lastRepairAttemptMs = 0L

    private val _modelStatus = MutableStateFlow("downloading")
    val modelStatus: StateFlow<String> = _modelStatus.asStateFlow()

    init {
        initializeModel(languageTag)
    }

    fun retryModelDownload() {
        isDownloadingModel = false
        mlKitDownloadFailed = false
        lastRepairAttemptMs = 0L
        _modelStatus.value = "downloading"
        repairAndRedownloadModel()
    }

    private fun initializeModel(languageTag: String) {
        try {
            val modelIdentifier = DigitalInkRecognitionModelIdentifier.fromLanguageTag(languageTag)
                ?: DigitalInkRecognitionModelIdentifier.fromLanguageTag("en-US")

            if (modelIdentifier != null) {
                val recognitionModel = DigitalInkRecognitionModel.builder(modelIdentifier).build()
                model = recognitionModel
                recognizer = DigitalInkRecognition.getClient(
                    DigitalInkRecognizerOptions.builder(recognitionModel).build()
                )
                checkOrDownloadModel()
            } else {
                _modelStatus.value = "offline_fallback"
            }
        } catch (e: Exception) {
            android.util.Log.e("ScribbleRecognizer", "Failed to initialize ML Kit Digital Ink Recognition", e)
            _modelStatus.value = "offline_fallback"
        }
    }

    private fun checkOrDownloadModel() {
        val targetModel = model ?: run {
            _modelStatus.value = "offline_fallback"
            return
        }
        val remoteModelManager = RemoteModelManager.getInstance()

        remoteModelManager.isModelDownloaded(targetModel)
            .addOnSuccessListener { downloaded ->
                if (downloaded) {
                    isModelReady = true
                    mlKitDownloadFailed = false
                    _modelStatus.value = "ready"
                } else if (!isDownloadingModel) {
                    isDownloadingModel = true
                    _modelStatus.value = "downloading"
                    remoteModelManager.download(targetModel, DownloadConditions.Builder().build())
                        .addOnSuccessListener {
                            isModelReady = true
                            isDownloadingModel = false
                            mlKitDownloadFailed = false
                            _modelStatus.value = "ready"
                            android.util.Log.d("ScribbleRecognizer", "Digital Ink Model downloaded successfully")
                        }
                        .addOnFailureListener { e ->
                            isDownloadingModel = false
                            mlKitDownloadFailed = true
                            _modelStatus.value = "offline_fallback"
                            android.util.Log.e("ScribbleRecognizer", "Failed to download Digital Ink Model", e)
                        }
                }
            }
            .addOnFailureListener { e ->
                mlKitDownloadFailed = true
                _modelStatus.value = "offline_fallback"
                android.util.Log.e("ScribbleRecognizer", "Failed to check model download status", e)
            }
    }

    private fun repairAndRedownloadModel() {
        val targetModel = model ?: run {
            _modelStatus.value = "offline_fallback"
            return
        }
        isModelReady = false
        isDownloadingModel = true
        _modelStatus.value = "downloading"
        val remoteModelManager = RemoteModelManager.getInstance()
        remoteModelManager.deleteDownloadedModel(targetModel)
            .addOnCompleteListener {
                remoteModelManager.download(targetModel, DownloadConditions.Builder().build())
                    .addOnSuccessListener {
                        try {
                            recognizer?.close()
                        } catch (_: Exception) {}
                        recognizer = DigitalInkRecognition.getClient(
                            DigitalInkRecognizerOptions.builder(targetModel).build()
                        )
                        isModelReady = true
                        isDownloadingModel = false
                        mlKitDownloadFailed = false
                        _modelStatus.value = "ready"
                        android.util.Log.d("ScribbleRecognizer", "Digital Ink Model repaired and downloaded successfully")
                    }
                    .addOnFailureListener { e ->
                        isDownloadingModel = false
                        mlKitDownloadFailed = true
                        _modelStatus.value = "offline_fallback"
                        android.util.Log.e("ScribbleRecognizer", "Failed to re-download Digital Ink Model", e)
                    }
            }
    }

    suspend fun recognizeStrokes(
        strokes: List<ScribbleStroke>,
        preContext: String = "",
        writingAreaWidth: Float = 0f,
        writingAreaHeight: Float = 0f
    ): List<String> = recognizeStrokesDetailed(
        strokes = strokes,
        preContext = preContext,
        writingAreaWidth = writingAreaWidth,
        writingAreaHeight = writingAreaHeight
    ).candidates

    /**
     * Converts UI strokes directly to an ML Kit Ink object (matching upstream Noma Launcher's
     * multi-letter word recognition without WritingArea/preContext constraints) and falls back
     * to [OfflineLetterRecognizer] only if ML Kit fails or returns zero alphanumeric candidates.
     */
    suspend fun recognizeStrokesDetailed(
        strokes: List<ScribbleStroke>,
        preContext: String = "",
        writingAreaWidth: Float = 0f,
        writingAreaHeight: Float = 0f
    ): ScribbleRecognitionOutput = withContext(Dispatchers.Default) {
        if (strokes.isEmpty()) return@withContext ScribbleRecognitionOutput(emptyList(), "none")

        val activeRecognizer = recognizer
        if (activeRecognizer != null) {
            try {
                val inkBuilder = Ink.builder()
                var lastTs = -1L
                for (stroke in strokes) {
                    if (stroke.points.isEmpty()) continue
                    val mlStrokeBuilder = Ink.Stroke.builder()
                    for (pt in stroke.points) {
                        val monotonicTs = maxOf(pt.timestamp, lastTs + 1L)
                        lastTs = monotonicTs
                        mlStrokeBuilder.addPoint(Ink.Point.create(pt.x, pt.y, monotonicTs))
                    }
                    inkBuilder.addStroke(mlStrokeBuilder.build())
                }

                val ink = inkBuilder.build()
                if (ink.strokes.isNotEmpty()) {
                    val result: RecognitionResult = activeRecognizer.recognize(ink).await()
                    val mlCands = result.candidates.map { it.text }.filter { it.isNotBlank() }
                    val hasAlphaNum = mlCands.any { it.any { ch -> ch.isLetterOrDigit() } }
                    if (hasAlphaNum) {
                        isModelReady = true
                        _modelStatus.value = "ready"
                        return@withContext ScribbleRecognitionOutput(mlCands, "mlkit")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("ScribbleRecognizer", "ML Kit ink recognition unavailable, triggering model check", e)
                val isCorruptOrMissing = generateSequence<Throwable>(e) { it.cause }.any { err ->
                    err is java.io.FileNotFoundException ||
                        err is com.google.mlkit.common.MlKitException ||
                        (err.message?.let { msg ->
                            msg.contains("reading model files", ignoreCase = true) ||
                                msg.contains("ENOENT", ignoreCase = true) ||
                                msg.contains("not downloaded", ignoreCase = true)
                        } == true)
                }
                val now = System.currentTimeMillis()
                if (isCorruptOrMissing && !isDownloadingModel && now - lastRepairAttemptMs > 30_000L) {
                    lastRepairAttemptMs = now
                    repairAndRedownloadModel()
                } else if (!isDownloadingModel) {
                    checkOrDownloadModel()
                }
            }
        }

        if (strokes.size <= 3) {
            val offline = OfflineLetterRecognizer.recognize(strokes)
            if (offline.isNotEmpty()) {
                return@withContext ScribbleRecognitionOutput(offline, "offline")
            }
        }
        ScribbleRecognitionOutput(emptyList(), "offline")
    }

    fun close() {
        try {
            recognizer?.close()
        } catch (_: Exception) {}
    }

    companion object {
        private val LOOKALIKE_FALLBACKS = mapOf(
            "0" to "O",
            "1" to "I",
            "2" to "Z",
            "5" to "S",
            "6" to "G",
            "8" to "B",
            "|" to "I"
        )

        private val EMBEDDED_DIGIT_TO_LETTER = mapOf(
            '0' to 'O',
            '1' to 'I',
            '2' to 'Z',
            '3' to 'E',
            '4' to 'A',
            '5' to 'S',
            '6' to 'G',
            '7' to 'T',
            '8' to 'B',
            '9' to 'G'
        )

        /** Repairs digits or ligatures embedded in multi-char handwriting ("SP0T" -> "SPOT", "RN" -> "M"). */
        private fun healCandidateVariants(cand: String): List<String> {
            val out = linkedSetOf(cand)
            if (cand.length >= 2) {
                if (cand.any { it in EMBEDDED_DIGIT_TO_LETTER }) {
                    val healedDigits = buildString {
                        for (ch in cand) append(EMBEDDED_DIGIT_TO_LETTER[ch] ?: ch)
                    }
                    out.add(healedDigits)
                }
                if (cand.contains("RN")) out.add(cand.replace("RN", "M"))
                if (cand.contains("VV")) out.add(cand.replace("VV", "W"))
                if (cand.contains("CL")) out.add(cand.replace("CL", "D"))
            }
            return out.toList()
        }

        fun resolveCandidate(
            candidates: List<String>,
            isMultiStroke: Boolean,
            installedApps: List<AppItem> = emptyList(),
            existingQuery: String = ""
        ): String {
            return resolveCandidates(
                candidates = candidates,
                isMultiStroke = isMultiStroke,
                installedApps = installedApps,
                existingQuery = existingQuery,
                limit = 1
            ).firstOrNull() ?: ""
        }

        /**
         * Resolves and ranks up to [limit] candidate strings from recognition results,
         * preserving multi-letter words intact ahead of single-letter fragments, healing
         * common digit/ligature confusions, and ranking by installed-app match strength.
         */
        fun resolveCandidates(
            candidates: List<String>,
            isMultiStroke: Boolean,
            installedApps: List<AppItem> = emptyList(),
            existingQuery: String = "",
            limit: Int = 5
        ): List<String> {
            if (candidates.isEmpty()) return emptyList()

            val cleanedRaw = candidates
                .map { it.trim().replace(Regex("[^a-zA-Z0-9]"), "") }
                .filter { it.isNotEmpty() }
                .distinctBy { it.uppercase(Locale.ROOT) }

            val fallbackRaw = if (cleanedRaw.isEmpty()) {
                candidates.map { it.trim() }.filter { it.isNotEmpty() }
            } else cleanedRaw

            if (fallbackRaw.isEmpty()) return emptyList()

            val normalizedPool = mutableListOf<String>()
            for (cand in fallbackRaw.take(10)) {
                val up = when {
                    cand == "|" -> "I"
                    cand.equals("i", ignoreCase = true) -> "I"
                    else -> cand.uppercase(Locale.ROOT)
                }
                if (up !in normalizedPool) normalizedPool.add(up)
            }

            val expandedPool = mutableListOf<String>()
            for (cand in normalizedPool) {
                for (variant in healCandidateVariants(cand)) {
                    if (variant !in expandedPool) expandedPool.add(variant)
                }
            }

            val wordCandidates = expandedPool.filter { c -> c.length >= 2 && c.all { it.isLetterOrDigit() } }
            val hasWordCandidates = wordCandidates.isNotEmpty()

            val rankedPool = if (hasWordCandidates) {
                // Keep multi-letter words strictly ahead of 1-letter fragments so whole words never collapse to 1 letter
                (wordCandidates + expandedPool.filter { it !in wordCandidates }).toMutableList()
            } else if (isMultiStroke) {
                expandedPool.sortedByDescending { c ->
                    when {
                        c.length == 1 && c[0].isLetter() && c != "I" -> 2
                        c.length == 1 && c[0].isLetterOrDigit() -> 1
                        else -> 0
                    }
                }.toMutableList()
            } else {
                expandedPool
            }

            if (installedApps.isEmpty()) {
                return rankedPool.take(limit)
            }

            // Score each candidate against installed apps (combined with existingQuery first, then fresh)
            val scoredCandidates = mutableMapOf<String, Int>()
            val primaryPool = if (hasWordCandidates) wordCandidates else rankedPool
            primaryPool.forEachIndexed { idx, cand ->
                val mlRankBonus = ((10 - idx).coerceAtLeast(0)) * 12
                val combinedProbe = if (existingQuery.isNotBlank() && cand.length == 1) existingQuery + cand else cand
                val combinedScore = InstalledAppMatcher.matchAppsWithHighlight(
                    installedApps, combinedProbe, limit = 1, isScribbleSearch = true
                ).firstOrNull()?.score ?: -1
                val standaloneScore = if (cand.length >= 2) {
                    InstalledAppMatcher.matchAppsWithHighlight(
                        installedApps, cand, limit = 1, isScribbleSearch = true
                    ).firstOrNull()?.score ?: -1
                } else -1
                val bestAppScore = maxOf(combinedScore, standaloneScore)
                if (bestAppScore > 0) {
                    scoredCandidates[cand] = bestAppScore + mlRankBonus + (if (cand.length >= 2) 120 else 0)
                }
            }

            // Lookalike corrections for single-character digits/symbols
            rankedPool.forEachIndexed { idx, cand ->
                val alt = LOOKALIKE_FALLBACKS[cand] ?: return@forEachIndexed
                val probeQuery = if (existingQuery.isNotBlank()) existingQuery + alt else alt
                val matchScore = InstalledAppMatcher.matchAppsWithHighlight(
                    installedApps, probeQuery, limit = 1, isScribbleSearch = true
                ).firstOrNull()?.score ?: -1
                if (matchScore > 0) {
                    val total = matchScore + ((8 - idx).coerceAtLeast(0)) * 8
                    scoredCandidates[alt] = maxOf(scoredCandidates[alt] ?: -1, total)
                }
            }

            val ordered = linkedSetOf<String>()
            scoredCandidates.entries
                .sortedByDescending { it.value }
                .forEach { ordered.add(it.key) }

            if (hasWordCandidates) {
                wordCandidates.forEach { ordered.add(it) }
            }
            rankedPool.forEach { ordered.add(it) }

            return ordered.take(limit)
        }
    }
}
