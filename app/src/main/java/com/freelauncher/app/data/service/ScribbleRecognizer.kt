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
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * On-device ML Kit Digital Ink Recognition service.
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

    init {
        initializeModel(languageTag)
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
            }
        } catch (e: Exception) {
            android.util.Log.e("ScribbleRecognizer", "Failed to initialize ML Kit Digital Ink Recognition", e)
        }
    }

    private fun checkOrDownloadModel() {
        val targetModel = model ?: return
        val remoteModelManager = RemoteModelManager.getInstance()

        remoteModelManager.isModelDownloaded(targetModel)
            .addOnSuccessListener { downloaded ->
                if (downloaded) {
                    isModelReady = true
                } else if (!isDownloadingModel) {
                    isDownloadingModel = true
                    remoteModelManager.download(targetModel, DownloadConditions.Builder().build())
                        .addOnSuccessListener {
                            isModelReady = true
                            isDownloadingModel = false
                            android.util.Log.d("ScribbleRecognizer", "Digital Ink Model downloaded successfully")
                        }
                        .addOnFailureListener { e ->
                            isDownloadingModel = false
                            android.util.Log.e("ScribbleRecognizer", "Failed to download Digital Ink Model", e)
                        }
                }
            }
            .addOnFailureListener { e ->
                android.util.Log.e("ScribbleRecognizer", "Failed to check model download status", e)
            }
    }

    /**
     * Converts UI strokes to an ML Kit Ink object with monotonic timestamps and spatial
     * writing-area context, performing recognition off the main thread.
     */
    suspend fun recognizeStrokes(
        strokes: List<ScribbleStroke>,
        preContext: String = "",
        writingAreaWidth: Float = 0f,
        writingAreaHeight: Float = 0f
    ): List<String> = withContext(Dispatchers.Default) {
        val activeRecognizer = recognizer ?: return@withContext emptyList()
        if (strokes.isEmpty()) return@withContext emptyList()

        // Ensure model is downloaded before attempting first recognition
        val targetModel = model
        if (!isModelReady && targetModel != null) {
            try {
                val remoteMgr = RemoteModelManager.getInstance()
                val alreadyDownloaded = withTimeoutOrNull(1500L) {
                    remoteMgr.isModelDownloaded(targetModel).await()
                } ?: false
                if (alreadyDownloaded) {
                    isModelReady = true
                } else {
                    withTimeoutOrNull(4500L) {
                        remoteMgr.download(targetModel, DownloadConditions.Builder().build()).await()
                    }
                    val postCheck = withTimeoutOrNull(800L) {
                        remoteMgr.isModelDownloaded(targetModel).await()
                    } ?: false
                    isModelReady = postCheck
                }
            } catch (_: Exception) {}
        }

        try {
            val inkBuilder = Ink.builder()
            var lastTimestamp = 0L
            for (stroke in strokes) {
                if (stroke.points.isEmpty()) continue
                val mlStrokeBuilder = Ink.Stroke.builder()
                for (pt in stroke.points) {
                    val monotonicTs = maxOf(pt.timestamp, lastTimestamp + 1L)
                    lastTimestamp = monotonicTs
                    mlStrokeBuilder.addPoint(Ink.Point.create(pt.x, pt.y, monotonicTs))
                }
                inkBuilder.addStroke(mlStrokeBuilder.build())
            }

            val ink = inkBuilder.build()
            if (ink.strokes.isEmpty()) return@withContext emptyList()

            val result: RecognitionResult = if (preContext.isNotBlank() || (writingAreaWidth > 0f && writingAreaHeight > 0f)) {
                val contextBuilder = RecognitionContext.builder()
                if (preContext.isNotBlank()) {
                    contextBuilder.setPreContext(preContext)
                }
                if (writingAreaWidth > 0f && writingAreaHeight > 0f) {
                    contextBuilder.setWritingArea(WritingArea(writingAreaWidth, writingAreaHeight))
                }
                activeRecognizer.recognize(ink, contextBuilder.build()).await()
            } else {
                activeRecognizer.recognize(ink).await()
            }

            result.candidates.map { it.text }
        } catch (e: Exception) {
            android.util.Log.e("ScribbleRecognizer", "Error recognizing handwriting ink", e)
            emptyList()
        }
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

        /**
         * Selects and disambiguates the best candidate from ML Kit recognition results,
         * cleaning punctuation noise, preserving multi-letter cursive words, and cross-checking
         * against installed apps so visually ambiguous characters resolve to real app matches.
         */
        fun resolveCandidate(
            candidates: List<String>,
            isMultiStroke: Boolean,
            installedApps: List<AppItem> = emptyList(),
            existingQuery: String = ""
        ): String {
            if (candidates.isEmpty()) return ""

            val cleanedRaw = candidates
                .map { it.trim().replace(Regex("[^a-zA-Z0-9]"), "") }
                .filter { it.isNotEmpty() }
                .distinctBy { it.uppercase(Locale.ROOT) }

            val fallbackRaw = if (cleanedRaw.isEmpty()) {
                candidates.map { it.trim() }.filter { it.isNotEmpty() }
            } else cleanedRaw

            if (fallbackRaw.isEmpty()) return ""

            val rankedPool = mutableListOf<String>()
            for (cand in fallbackRaw.take(6)) {
                val up = when {
                    cand == "|" -> "I"
                    cand.equals("i", ignoreCase = true) -> "I"
                    else -> cand.uppercase(Locale.ROOT)
                }
                if (up !in rankedPool) rankedPool.add(up)
            }
            if (isMultiStroke) {
                // Float explicit single-letter multi-stroke characters ahead of accidental 'I'/'1' noise,
                // while preserving multi-character words intact!
                val reordered = rankedPool.sortedByDescending { c ->
                    when {
                        c.length >= 2 && c.all { it.isLetter() } -> 3
                        c.length == 1 && c[0].isLetter() && c != "I" -> 2
                        c.length == 1 && c[0].isLetterOrDigit() -> 1
                        else -> 0
                    }
                }
                rankedPool.clear()
                rankedPool.addAll(reordered)
            }

            // Cross-check top candidates against installed apps (huge accuracy boost on short scribble inputs!)
            if (installedApps.isNotEmpty()) {
                for (cand in rankedPool) {
                    val probeQuery = if (existingQuery.isNotBlank()) existingQuery + cand else cand
                    if (InstalledAppMatcher.matchApps(installedApps, probeQuery, limit = 1, isScribbleSearch = true).isNotEmpty()) {
                        return cand
                    }
                }
                // Try lookalike corrections (e.g. '5' -> 'S', '0' -> 'O', '1' -> 'I'/'L') only if direct cands had zero app matches
                for (cand in rankedPool) {
                    val alt = LOOKALIKE_FALLBACKS[cand] ?: continue
                    val probeQuery = if (existingQuery.isNotBlank()) existingQuery + alt else alt
                    if (InstalledAppMatcher.matchApps(installedApps, probeQuery, limit = 1, isScribbleSearch = true).isNotEmpty()) {
                        return alt
                    }
                }
            }

            return rankedPool.firstOrNull() ?: ""
        }
    }
}
