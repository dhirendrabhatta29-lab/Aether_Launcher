package com.freelauncher.app.data.service

import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.ui.util.AppMatchResult
import java.util.Locale

object InstalledAppMatcher {

    /**
     * Filters and ranks installed apps based on a recognized search query string,
     * returning [AppMatchResult] objects containing highlighting indices.
     */
    fun matchAppsWithHighlight(
        installedApps: List<AppItem>,
        query: String,
        limit: Int = 100,
        isScribbleSearch: Boolean = false
    ): List<AppMatchResult> {
        val cleanQuery = query.trim().lowercase(Locale.ROOT)
        if (cleanQuery.isBlank()) return emptyList()

        val queriesToTest = if (isScribbleSearch) {
            when (cleanQuery) {
                "i" -> listOf("i")
                "l" -> listOf("l")
                "1", "|" -> listOf("i", "l")
                else -> listOf(cleanQuery)
            }
        } else {
            if (cleanQuery == "l" || cleanQuery == "1" || cleanQuery == "i") {
                listOf("i", "l")
            } else {
                listOf(cleanQuery)
            }
        }

        val scoredList = mutableListOf<AppMatchResult>()

        for (app in installedApps) {
            val labelLower = app.label.lowercase(Locale.ROOT).trim()
            val packageName = app.packageName.lowercase(Locale.ROOT).trim()
            var bestScore = -1
            var bestHighlightStart = -1
            var bestHighlightEnd = -1

            for (q in queriesToTest) {
                var score = -1
                var hStart = -1
                var hEnd = -1

                if (isScribbleSearch) {
                    // Exact prefix & word boundary first, then fuzzy subsequence & typo tolerance for multi-char scribble
                    if (labelLower.startsWith(q)) {
                        score = 800 - labelLower.length
                        hStart = 0
                        hEnd = q.length
                    } else if (labelLower.split(" ", "-", "_", ".").any { word -> word.startsWith(q) }) {
                        val idx = labelLower.indexOf(q)
                        if (idx >= 0) {
                            score = 600 - labelLower.length
                            hStart = idx
                            hEnd = idx + q.length
                        }
                    } else if (q.length >= 2 && labelLower.contains(q)) {
                        val idx = labelLower.indexOf(q)
                        score = 420 - idx
                        hStart = idx
                        hEnd = idx + q.length
                    } else if (q.length >= 2) {
                        val fuzzy = fuzzyScore(labelLower, q)
                        if (fuzzy > 0) {
                            score = fuzzy
                        }
                    }
                } else {
                    if (labelLower == q) {
                        score = 1000
                        hStart = 0
                        hEnd = app.label.length
                    } else if (labelLower.startsWith(q)) {
                        score = 800 - labelLower.length
                        hStart = 0
                        hEnd = q.length
                    } else if (labelLower.split(" ", "-", "_", ".").any { word -> word.startsWith(q) }) {
                        val idx = labelLower.indexOf(q)
                        if (idx >= 0) {
                            score = 600 - labelLower.length
                            hStart = idx
                            hEnd = idx + q.length
                        }
                    } else if (getInitials(labelLower) == q) {
                        score = 500
                        hStart = 0
                        hEnd = q.length
                    } else if (labelLower.contains(q)) {
                        val idx = labelLower.indexOf(q)
                        score = 400 - idx
                        hStart = idx
                        hEnd = idx + q.length
                    } else if (packageName.contains(q)) {
                        score = 180
                    } else if (q.length >= 2) {
                        val fuzzy = fuzzyScore(labelLower, q)
                        if (fuzzy > 0) {
                            score = fuzzy
                        }
                    }
                }

                if (score > bestScore) {
                    bestScore = score
                    bestHighlightStart = hStart
                    bestHighlightEnd = hEnd
                }
            }

            if (bestScore > 0) {
                scoredList.add(
                    AppMatchResult(
                        app = app,
                        highlightStart = bestHighlightStart,
                        highlightEnd = bestHighlightEnd,
                        score = bestScore
                    )
                )
            }
        }

        return scoredList
            .sortedByDescending { it.score }
            .distinctBy { it.app.id.ifBlank { it.app.packageName } }
            .take(limit)
    }

    /**
     * Legacy wrapper returning list of AppItems directly.
     */
    fun matchApps(
        installedApps: List<AppItem>,
        query: String,
        limit: Int = 100,
        isScribbleSearch: Boolean = false
    ): List<AppItem> {
        return matchAppsWithHighlight(installedApps, query, limit, isScribbleSearch)
            .map { it.app }
    }

    private fun getInitials(label: String): String {
        val parts = label.split(" ", "-", "_").filter { it.isNotBlank() }
        if (parts.size <= 1) return ""
        return parts.mapNotNull { it.firstOrNull()?.lowercaseChar() }.joinToString("")
    }

    /**
     * Fuzzy matcher supporting both ordered subsequence ("ytb" -> "youtube", "wsp" -> "whatsapp")
     * and Levenshtein edit distance for typos ("spotfy" -> "spotify", "whstapp" -> "whatsapp").
     */
    private fun fuzzyScore(label: String, query: String): Int {
        // 1. Ordered subsequence match
        var qi = 0
        var firstIdx = -1
        var lastIdx = -1
        for (i in label.indices) {
            if (qi < query.length && label[i] == query[qi]) {
                if (firstIdx == -1) firstIdx = i
                lastIdx = i
                qi++
            }
        }
        if (qi == query.length) {
            val span = (lastIdx - firstIdx + 1).coerceAtLeast(query.length)
            return (310 - span * 4 - firstIdx * 2).coerceAtLeast(120)
        }

        // 2. Typo-tolerant Levenshtein distance against full label or individual words
        if (query.length >= 3) {
            val maxDist = if (query.length >= 6) 2 else 1
            val candidates = listOf(label) + label.split(" ", "-", "_").filter { it.length >= 2 }
            for (cand in candidates) {
                val slice = if (cand.length > query.length + 2) cand.take(query.length + 1) else cand
                val dist = levenshtein(slice, query)
                if (dist <= maxDist) {
                    return (260 - dist * 55).coerceAtLeast(110)
                }
            }
        }
        return -1
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        val prev = IntArray(n + 1) { it }
        val curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
            }
            for (j in 0..n) prev[j] = curr[j]
        }
        return prev[n]
    }
}
