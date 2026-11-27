package com.freelauncher.app.data.service

import com.freelauncher.app.ui.util.ScribbleStroke
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin offline geometric handwriting recognizer for A-Z.
 * Serves as an instant zero-network fallback when Google ML Kit's Digital Ink model
 * has not finished downloading or returns empty candidates.
 */
object OfflineLetterRecognizer {

    private const val RESAMPLE_COUNT = 24

    private data class NormPt(val x: Float, val y: Float)

    private data class LetterTemplate(
        val letter: String,
        val strokes: List<List<NormPt>>
    )

    private fun tStroke(vararg coords: Pair<Float, Float>): List<NormPt> =
        resampleRaw(coords.map { NormPt(it.first, it.second) }, RESAMPLE_COUNT)

    private val TEMPLATES: List<LetterTemplate> by lazy {
        listOf(
            // A (2-stroke tent + bar, 3-stroke, and 1-stroke cursive)
            LetterTemplate("A", listOf(tStroke(0.5f to 0.08f, 0.14f to 0.92f), tStroke(0.5f to 0.08f, 0.86f to 0.92f), tStroke(0.24f to 0.62f, 0.76f to 0.62f))),
            LetterTemplate("A", listOf(tStroke(0.14f to 0.92f, 0.5f to 0.08f, 0.86f to 0.92f), tStroke(0.24f to 0.62f, 0.76f to 0.62f))),
            LetterTemplate("A", listOf(tStroke(0.84f to 0.25f, 0.35f to 0.15f, 0.15f to 0.55f, 0.45f to 0.88f, 0.85f to 0.45f, 0.85f to 0.92f))),

            // B
            LetterTemplate("B", listOf(tStroke(0.22f to 0.08f, 0.22f to 0.92f), tStroke(0.22f to 0.08f, 0.72f to 0.14f, 0.78f to 0.32f, 0.24f to 0.48f, 0.82f to 0.64f, 0.76f to 0.88f, 0.22f to 0.92f))),
            LetterTemplate("B", listOf(tStroke(0.22f to 0.08f, 0.22f to 0.92f, 0.22f to 0.12f, 0.74f to 0.16f, 0.74f to 0.38f, 0.24f to 0.5f, 0.8f to 0.66f, 0.74f to 0.9f, 0.22f to 0.92f))),

            // C
            LetterTemplate("C", listOf(tStroke(0.84f to 0.22f, 0.55f to 0.08f, 0.22f to 0.24f, 0.14f to 0.52f, 0.24f to 0.80f, 0.56f to 0.92f, 0.84f to 0.78f))),

            // D
            LetterTemplate("D", listOf(tStroke(0.2f to 0.08f, 0.2f to 0.92f), tStroke(0.2f to 0.08f, 0.68f to 0.14f, 0.86f to 0.5f, 0.68f to 0.86f, 0.2f to 0.92f))),
            LetterTemplate("D", listOf(tStroke(0.2f to 0.08f, 0.2f to 0.92f, 0.68f to 0.86f, 0.86f to 0.5f, 0.68f to 0.14f, 0.2f to 0.08f))),

            // E
            LetterTemplate("E", listOf(tStroke(0.22f to 0.1f, 0.22f to 0.9f, 0.82f to 0.9f), tStroke(0.22f to 0.1f, 0.82f to 0.1f), tStroke(0.22f to 0.5f, 0.72f to 0.5f))),
            LetterTemplate("E", listOf(tStroke(0.8f to 0.12f, 0.2f to 0.12f, 0.2f to 0.5f, 0.7f to 0.5f, 0.2f to 0.5f, 0.2f to 0.88f, 0.82f to 0.88f))),
            LetterTemplate("E", listOf(tStroke(0.22f to 0.1f, 0.22f to 0.9f), tStroke(0.22f to 0.1f, 0.82f to 0.1f), tStroke(0.22f to 0.5f, 0.72f to 0.5f), tStroke(0.22f to 0.9f, 0.82f to 0.9f))),

            // F
            LetterTemplate("F", listOf(tStroke(0.24f to 0.1f, 0.24f to 0.92f), tStroke(0.24f to 0.1f, 0.84f to 0.1f), tStroke(0.24f to 0.48f, 0.72f to 0.48f))),
            LetterTemplate("F", listOf(tStroke(0.84f to 0.1f, 0.24f to 0.1f, 0.24f to 0.92f), tStroke(0.24f to 0.48f, 0.72f to 0.48f))),

            // G
            LetterTemplate("G", listOf(tStroke(0.82f to 0.22f, 0.52f to 0.08f, 0.18f to 0.28f, 0.16f to 0.68f, 0.48f to 0.92f, 0.84f to 0.76f, 0.84f to 0.52f, 0.52f to 0.52f))),
            LetterTemplate("G", listOf(tStroke(0.82f to 0.22f, 0.52f to 0.08f, 0.18f to 0.28f, 0.16f to 0.68f, 0.48f to 0.92f, 0.84f to 0.76f), tStroke(0.55f to 0.52f, 0.86f to 0.52f, 0.86f to 0.9f))),

            // H
            LetterTemplate("H", listOf(tStroke(0.2f to 0.08f, 0.2f to 0.92f), tStroke(0.8f to 0.08f, 0.8f to 0.92f), tStroke(0.2f to 0.5f, 0.8f to 0.5f))),
            LetterTemplate("H", listOf(tStroke(0.2f to 0.08f, 0.2f to 0.92f), tStroke(0.2f to 0.5f, 0.8f to 0.5f, 0.8f to 0.92f))),

            // I
            LetterTemplate("I", listOf(tStroke(0.5f to 0.08f, 0.5f to 0.92f))),
            LetterTemplate("I", listOf(tStroke(0.25f to 0.1f, 0.75f to 0.1f), tStroke(0.5f to 0.1f, 0.5f to 0.9f), tStroke(0.25f to 0.9f, 0.75f to 0.9f))),

            // J
            LetterTemplate("J", listOf(tStroke(0.72f to 0.1f, 0.72f to 0.72f, 0.48f to 0.92f, 0.2f to 0.76f))),
            LetterTemplate("J", listOf(tStroke(0.32f to 0.1f, 0.82f to 0.1f), tStroke(0.62f to 0.1f, 0.62f to 0.74f, 0.4f to 0.92f, 0.16f to 0.74f))),

            // K
            LetterTemplate("K", listOf(tStroke(0.22f to 0.08f, 0.22f to 0.92f), tStroke(0.82f to 0.12f, 0.24f to 0.5f, 0.84f to 0.9f))),
            LetterTemplate("K", listOf(tStroke(0.22f to 0.08f, 0.22f to 0.92f), tStroke(0.8f to 0.12f, 0.24f to 0.5f), tStroke(0.32f to 0.46f, 0.84f to 0.9f))),

            // L
            LetterTemplate("L", listOf(tStroke(0.22f to 0.08f, 0.22f to 0.9f, 0.84f to 0.9f))),
            LetterTemplate("L", listOf(tStroke(0.22f to 0.08f, 0.22f to 0.9f), tStroke(0.22f to 0.9f, 0.84f to 0.9f))),

            // M
            LetterTemplate("M", listOf(tStroke(0.12f to 0.9f, 0.16f to 0.1f, 0.5f to 0.58f, 0.84f to 0.1f, 0.88f to 0.9f))),
            LetterTemplate("M", listOf(tStroke(0.12f to 0.9f, 0.16f to 0.1f), tStroke(0.16f to 0.1f, 0.5f to 0.58f, 0.84f to 0.1f, 0.88f to 0.9f))),

            // N
            LetterTemplate("N", listOf(tStroke(0.18f to 0.9f, 0.18f to 0.1f, 0.82f to 0.9f, 0.82f to 0.1f))),
            LetterTemplate("N", listOf(tStroke(0.18f to 0.9f, 0.18f to 0.1f), tStroke(0.18f to 0.1f, 0.82f to 0.9f, 0.82f to 0.1f))),

            // O (CCW and CW)
            LetterTemplate("O", listOf(tStroke(0.5f to 0.08f, 0.16f to 0.26f, 0.14f to 0.68f, 0.5f to 0.92f, 0.86f to 0.68f, 0.84f to 0.26f, 0.5f to 0.08f))),
            LetterTemplate("O", listOf(tStroke(0.5f to 0.08f, 0.84f to 0.26f, 0.86f to 0.68f, 0.5f to 0.92f, 0.14f to 0.68f, 0.16f to 0.26f, 0.5f to 0.08f))),

            // P
            LetterTemplate("P", listOf(tStroke(0.22f to 0.08f, 0.22f to 0.92f), tStroke(0.22f to 0.08f, 0.76f to 0.14f, 0.82f to 0.36f, 0.66f to 0.54f, 0.22f to 0.54f))),
            LetterTemplate("P", listOf(tStroke(0.22f to 0.92f, 0.22f to 0.08f, 0.76f to 0.14f, 0.82f to 0.36f, 0.66f to 0.54f, 0.22f to 0.54f))),

            // Q
            LetterTemplate("Q", listOf(tStroke(0.5f to 0.08f, 0.16f to 0.26f, 0.14f to 0.68f, 0.5f to 0.9f, 0.84f to 0.68f, 0.82f to 0.26f, 0.5f to 0.08f), tStroke(0.55f to 0.62f, 0.88f to 0.94f))),

            // R
            LetterTemplate("R", listOf(tStroke(0.22f to 0.08f, 0.22f to 0.92f), tStroke(0.22f to 0.08f, 0.76f to 0.14f, 0.78f to 0.38f, 0.24f to 0.52f, 0.84f to 0.92f))),
            LetterTemplate("R", listOf(tStroke(0.22f to 0.92f, 0.22f to 0.08f, 0.76f to 0.14f, 0.78f to 0.38f, 0.24f to 0.52f, 0.84f to 0.92f))),

            // S
            LetterTemplate("S", listOf(tStroke(0.8f to 0.2f, 0.5f to 0.08f, 0.2f to 0.24f, 0.42f to 0.48f, 0.78f to 0.66f, 0.52f to 0.92f, 0.18f to 0.8f))),

            // T
            LetterTemplate("T", listOf(tStroke(0.12f to 0.12f, 0.88f to 0.12f), tStroke(0.5f to 0.12f, 0.5f to 0.92f))),

            // U
            LetterTemplate("U", listOf(tStroke(0.16f to 0.12f, 0.18f to 0.72f, 0.5f to 0.92f, 0.82f to 0.72f, 0.84f to 0.12f))),

            // V
            LetterTemplate("V", listOf(tStroke(0.14f to 0.12f, 0.5f to 0.9f, 0.86f to 0.12f))),

            // W
            LetterTemplate("W", listOf(tStroke(0.08f to 0.12f, 0.28f to 0.88f, 0.5f to 0.28f, 0.72f to 0.88f, 0.92f to 0.12f))),

            // X
            LetterTemplate("X", listOf(tStroke(0.16f to 0.14f, 0.84f to 0.86f), tStroke(0.84f to 0.14f, 0.16f to 0.86f))),

            // Y
            LetterTemplate("Y", listOf(tStroke(0.16f to 0.12f, 0.5f to 0.52f), tStroke(0.84f to 0.12f, 0.5f to 0.52f, 0.5f to 0.92f))),
            LetterTemplate("Y", listOf(tStroke(0.16f to 0.12f, 0.5f to 0.52f, 0.84f to 0.12f), tStroke(0.5f to 0.52f, 0.5f to 0.92f))),
            LetterTemplate("Y", listOf(tStroke(0.18f to 0.12f, 0.45f to 0.52f, 0.78f to 0.12f, 0.78f to 0.86f, 0.35f to 0.92f))),

            // Z
            LetterTemplate("Z", listOf(tStroke(0.14f to 0.14f, 0.86f to 0.14f, 0.14f to 0.86f, 0.86f to 0.86f)))
        )
    }

    /**
     * Recognizes handwritten strokes offline into top candidate uppercase letters (A-Z).
     */
    fun recognize(strokes: List<ScribbleStroke>, limit: Int = 5): List<String> {
        val validStrokes = strokes.filter { it.points.size >= 2 }
        if (validStrokes.isEmpty()) return emptyList()

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var totalLen = 0f

        validStrokes.forEach { stroke ->
            val pts = stroke.points
            for (i in pts.indices) {
                val p = pts[i]
                minX = min(minX, p.x)
                maxX = max(maxX, p.x)
                minY = min(minY, p.y)
                maxY = max(maxY, p.y)
                if (i > 0) {
                    totalLen += hypot(p.x - pts[i - 1].x, p.y - pts[i - 1].y)
                }
            }
        }
        if (totalLen < 12f) return emptyList()

        val width = max(0f, maxX - minX)
        val height = max(0f, maxY - minY)

        if (validStrokes.size == 1 && height > 24f && width < height * 0.22f) {
            return listOf("I", "L", "T", "J").take(limit)
        }
        if (validStrokes.size == 1 && width > 24f && height < width * 0.22f) {
            return listOf("Z", "T", "E", "L").take(limit)
        }

        val scale = maxOf(width, height, 1f)
        val padX = (scale - width) / 2f
        val padY = (scale - height) / 2f

        val normalizedInputStrokes = validStrokes.map { stroke ->
            val rawNorm = stroke.points.map { p ->
                NormPt(
                    x = ((p.x - minX + padX) / scale).coerceIn(0f, 1f),
                    y = ((p.y - minY + padY) / scale).coerceIn(0f, 1f)
                )
            }
            resampleRaw(rawNorm, RESAMPLE_COUNT)
        }

        val scored = mutableListOf<Pair<String, Float>>()
        val inputCount = normalizedInputStrokes.size

        for (template in TEMPLATES) {
            val tmplCount = template.strokes.size
            val diff = abs(inputCount - tmplCount)
            if (diff > 1) continue

            val score = if (inputCount == tmplCount) {
                scoreSameStrokeCount(normalizedInputStrokes, template.strokes)
            } else {
                // Compare merged single path when stroke counts differ by 1 (e.g., lifted pen mid-letter)
                val mergedIn = resampleRaw(normalizedInputStrokes.flatten(), RESAMPLE_COUNT)
                val mergedTmpl = resampleRaw(template.strokes.flatten(), RESAMPLE_COUNT)
                strokeDistance(mergedIn, mergedTmpl) + 0.14f
            }
            scored.add(template.letter to score)
        }

        if (scored.isEmpty()) return emptyList()

        val bestPerLetter = linkedMapOf<String, Float>()
        scored.sortedBy { it.second }.forEach { (letter, score) ->
            if (!bestPerLetter.containsKey(letter)) {
                bestPerLetter[letter] = score
            }
        }
        return bestPerLetter.entries
            .sortedBy { it.value }
            .take(limit)
            .map { it.key }
    }

    private fun scoreSameStrokeCount(
        inputStrokes: List<List<NormPt>>,
        templateStrokes: List<List<NormPt>>
    ): Float {
        if (inputStrokes.size == 1) {
            return strokeDistance(inputStrokes[0], templateStrokes[0])
        }
        val permutations = generatePermutations(inputStrokes.size)
        var bestScore = Float.POSITIVE_INFINITY
        for (perm in permutations) {
            var sum = 0f
            for (i in perm.indices) {
                val inS = inputStrokes[perm[i]]
                val tmplS = templateStrokes[i]
                val fwd = strokeDistance(inS, tmplS)
                val rev = strokeDistance(inS.asReversed(), tmplS) + 0.05f
                sum += min(fwd, rev)
            }
            val avg = sum / perm.size
            if (avg < bestScore) bestScore = avg
        }
        return bestScore
    }

    private fun generatePermutations(n: Int): List<IntArray> {
        return when (n) {
            2 -> listOf(intArrayOf(0, 1), intArrayOf(1, 0))
            3 -> listOf(
                intArrayOf(0, 1, 2), intArrayOf(0, 2, 1),
                intArrayOf(1, 0, 2), intArrayOf(1, 2, 0),
                intArrayOf(2, 0, 1), intArrayOf(2, 1, 0)
            )
            else -> listOf(IntArray(n) { it })
        }
    }

    private fun strokeDistance(a: List<NormPt>, b: List<NormPt>): Float {
        val count = min(a.size, b.size)
        if (count == 0) return 999f
        var sum = 0f
        for (i in 0 until count) {
            sum += hypot(a[i].x - b[i].x, a[i].y - b[i].y)
        }
        val endpointPenalty = (
            hypot(a.first().x - b.first().x, a.first().y - b.first().y) +
                hypot(a.last().x - b.last().x, a.last().y - b.last().y)
            ) * 0.25f
        return (sum / count) + endpointPenalty
    }

    private fun resampleRaw(points: List<NormPt>, targetCount: Int): List<NormPt> {
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) return List(targetCount) { points[0] }

        val pts = points.toMutableList()
        var totalLength = 0f
        for (i in 1 until pts.size) {
            totalLength += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
        }
        if (totalLength < 1e-4f) {
            return List(targetCount) { pts[0] }
        }

        val interval = totalLength / (targetCount - 1)
        var accDist = 0f
        val newPts = mutableListOf(pts[0])
        var i = 1
        while (i < pts.size) {
            val prev = pts[i - 1]
            val curr = pts[i]
            val seg = hypot(curr.x - prev.x, curr.y - prev.y)
            if (accDist + seg >= interval && seg > 1e-5f) {
                val t = (interval - accDist) / seg
                val q = NormPt(
                    x = prev.x + t * (curr.x - prev.x),
                    y = prev.y + t * (curr.y - prev.y)
                )
                newPts.add(q)
                pts.add(i, q)
                accDist = 0f
            } else {
                accDist += seg
            }
            i++
        }
        while (newPts.size < targetCount) {
            newPts.add(pts.last())
        }
        return if (newPts.size > targetCount) newPts.take(targetCount) else newPts
    }
}
