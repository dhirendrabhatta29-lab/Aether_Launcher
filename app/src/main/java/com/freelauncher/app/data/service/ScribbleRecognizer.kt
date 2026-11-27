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

    private val _modelStatus = MutableStateFlow("downloading")
    val modelStatus: StateFlow<String> = _modelStatus.asStateFlow()

    init {
        initializeModel(languageTag)
    }

    fun retryModelDownload() {
        isDownloadingModel = false
        mlKitDownloadFailed = false
        _modelStatus.value = "downloading"
        checkOrDownloadModel()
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
                if (!isDownloadingModel) {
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
         * preserving multi-letter words intact ahead of single-letter fragments and
         * boosting installed-app matches.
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
            for (cand in fallbackRaw.take(8)) {
                val up = when {
                    cand == "|" -> "I"
                    cand.equals("i", ignoreCase = true) -> "I"
                    else -> cand.uppercase(Locale.ROOT)
                }
                if (up !in normalizedPool) normalizedPool.add(up)
            }

            val wordCandidates = normalizedPool.filter { c -> c.length >= 2 && c.all { it.isLetterOrDigit() } }
            val hasWordCandidates = wordCandidates.isNotEmpty()

            val rankedPool = if (hasWordCandidates) {
                // Keep multi-letter words strictly ahead of 1-letter fragments so whole words never collapse to 1 letter
                (wordCandidates + normalizedPool.filter { it !in wordCandidates }).toMutableList()
            } else if (isMultiStroke) {
                normalizedPool.sortedByDescending { c ->
                    when {
                        c.length == 1 && c[0].isLetter() && c != "I" -> 2
                        c.length == 1 && c[0].isLetterOrDigit() -> 1
                        else -> 0
                    }
                }.toMutableList()
            } else {
                normalizedPool
            }

            if (installedApps.isEmpty()) {
                return rankedPool.take(limit)
            }

            val ordered = linkedSetOf<String>()
            val primaryPool = if (hasWordCandidates) wordCandidates else rankedPool
            // 1. Direct candidates from primary pool that match installed apps
            for (cand in primaryPool) {
                val probeQuery = if (existingQuery.isNotBlank()) existingQuery + cand else cand
                if (InstalledAppMatcher.matchApps(installedApps, probeQuery, limit = 1, isScribbleSearch = true).isNotEmpty()) {
                    ordered.add(cand)
                }
            }
            // 2. Remaining multi-letter word candidates before single-letter fallbacks
            if (hasWordCandidates) {
                for (cand in wordCandidates) {
                    ordered.add(cand)
                }
            }
            // 3. Lookalike corrections (only when not overriding valid multi-letter words)
            for (cand in rankedPool) {
                val alt = LOOKALIKE_FALLBACKS[cand] ?: continue
                val probeQuery = if (existingQuery.isNotBlank()) existingQuery + alt else alt
                if (InstalledAppMatcher.matchApps(installedApps, probeQuery, limit = 1, isScribbleSearch = true).isNotEmpty()) {
                    ordered.add(alt)
                }
            }
            // 4. All remaining candidates
            for (cand in rankedPool) {
                ordered.add(cand)
            }

            return ordered.take(limit)
        }
    }
}
