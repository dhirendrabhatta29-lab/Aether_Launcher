package com.freelauncher.app.data.service

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

data class SelectableTextRegion(val text: String, val bounds: Rect)
data class SelectableImageRegion(val bounds: Rect, val croppedBitmap: Bitmap)

data class RecentsSelectResult(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val textRegions: List<SelectableTextRegion>,
    val imageRegions: List<SelectableImageRegion>
)

/**
 * Runs ML Kit Text Recognition + Subject Segmentation on Dispatchers.Default
 * against a Recents card snapshot bitmap, plus manual drag-to-crop fallback.
 */
object RecentsSelectAnalyzer {

    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val subjectSegmenter by lazy {
        val options = SubjectSegmenterOptions.Builder()
            .enableMultipleSubjects(
                SubjectSegmenterOptions.SubjectResultOptions.Builder()
                    .enableSubjectBitmap()
                    .build()
            )
            .build()
        SubjectSegmentation.getClient(options)
    }

    suspend fun analyze(bitmap: Bitmap): RecentsSelectResult = withContext(Dispatchers.Default) {
        if (bitmap.isRecycled) {
            return@withContext RecentsSelectResult(1, 1, emptyList(), emptyList())
        }
        val input = InputImage.fromBitmap(bitmap, 0)

        val texts = suspendCancellableCoroutine { cont ->
            textRecognizer.process(input)
                .addOnSuccessListener { visionText ->
                    val regions = visionText.textBlocks.flatMap { block ->
                        block.lines.mapNotNull { line ->
                            val rect = line.boundingBox ?: return@mapNotNull null
                            if (line.text.isBlank()) null
                            else SelectableTextRegion(line.text.trim(), rect)
                        }
                    }
                    cont.resume(regions)
                }
                .addOnFailureListener { cont.resume(emptyList()) }
        }

        val images = suspendCancellableCoroutine { cont ->
            subjectSegmenter.process(input)
                .addOnSuccessListener { result ->
                    val minArea = (bitmap.width * bitmap.height) * 0.015f
                    val regions = result.subjects.mapNotNull { subject ->
                        val bmp = subject.bitmap ?: return@mapNotNull null
                        val rect = Rect(
                            subject.startX,
                            subject.startY,
                            (subject.startX + subject.width).coerceAtMost(bitmap.width),
                            (subject.startY + subject.height).coerceAtMost(bitmap.height)
                        )
                        if (rect.width() * rect.height() < minArea) {
                            bmp.recycle()
                            null
                        } else {
                            SelectableImageRegion(rect, bmp)
                        }
                    }
                    cont.resume(regions)
                }
                .addOnFailureListener { cont.resume(emptyList()) }
        }

        RecentsSelectResult(bitmap.width, bitmap.height, texts, images)
    }

    /** Crops any user-dragged rectangle from the snapshot bitmap (for photos inside chats/feeds). */
    fun cropManualRegion(source: Bitmap, rectInBitmapCoords: Rect): Bitmap? {
        if (source.isRecycled || source.width <= 1 || source.height <= 1) return null
        val safe = Rect(
            rectInBitmapCoords.left.coerceIn(0, source.width - 1),
            rectInBitmapCoords.top.coerceIn(0, source.height - 1),
            rectInBitmapCoords.right.coerceIn(1, source.width),
            rectInBitmapCoords.bottom.coerceIn(1, source.height)
        )
        if (safe.width() < 16 || safe.height() < 16) return null
        return Bitmap.createBitmap(source, safe.left, safe.top, safe.width(), safe.height())
    }
}
