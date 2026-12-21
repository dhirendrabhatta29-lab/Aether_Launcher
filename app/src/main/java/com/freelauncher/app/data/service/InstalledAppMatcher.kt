package com.freelauncher.app.data.service

import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.ui.util.AppMatchResult
import java.text.Normalizer
import java.util.Locale

object InstalledAppMatcher {

    private const val PACKAGE_ONLY_SCORE = 150

    /**
     * Well-known app aliases so Finder resolves the app people *mean* rather than an app whose
     * package name happens to contain the word (e.g. "messenger" -> Facebook Messenger
     * `com.facebook.orca`, not Telegram `org.telegram.messenger`).
     */
    private val APP_ALIASES: Map<String, List<String>> = mapOf(
        "messenger" to listOf("com.facebook.orca", "com.facebook.mlite"),
        "facebook" to listOf("com.facebook.katana", "com.facebook.lite"),
        "fb" to listOf("com.facebook.katana", "com.facebook.lite", "com.facebook.orca"),
        "insta" to listOf("com.instagram.android"),
        "ig" to listOf("com.instagram.android"),
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "wa" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "yt" to listOf("com.google.android.youtube", "com.google.android.apps.youtube.music"),
        "gmail" to listOf("com.google.android.gm"),
        "mail" to listOf("com.google.android.gm", "com.samsung.android.email.provider", "com.microsoft.office.outlook"),
        "email" to listOf("com.google.android.gm", "com.samsung.android.email.provider", "com.microsoft.office.outlook"),
        "maps" to listOf("com.google.android.apps.maps"),
        "twitter" to listOf("com.twitter.android"),
        "x" to listOf("com.twitter.android"),
        "gallery" to listOf("com.sec.android.gallery3d", "com.google.android.apps.photos", "com.miui.gallery"),
        "photos" to listOf("com.google.android.apps.photos", "com.sec.android.gallery3d"),
        "camera" to listOf("com.sec.android.app.camera", "com.google.android.GoogleCamera", "com.android.camera"),
        "settings" to listOf("com.android.settings"),
        "files" to listOf("com.sec.android.app.myfiles", "com.google.android.apps.nbu.files", "com.google.android.documentsui"),
        "file manager" to listOf("com.sec.android.app.myfiles", "com.google.android.apps.nbu.files", "com.google.android.documentsui"),
        "playstore" to listOf("com.android.vending"),
        "play store" to listOf("com.android.vending"),
        "store" to listOf("com.android.vending", "com.sec.android.app.samsungapps"),
        "calc" to listOf("com.sec.android.app.popupcalculator", "com.google.android.calculator", "com.miui.calculator"),
        "alarm" to listOf("com.sec.android.app.clockpackage", "com.google.android.deskclock"),
        "clock" to listOf("com.sec.android.app.clockpackage", "com.google.android.deskclock"),
        "dialer" to listOf("com.samsung.android.dialer", "com.google.android.dialer"),
        "call" to listOf("com.samsung.android.dialer", "com.google.android.dialer"),
        "sms" to listOf("com.samsung.android.messaging", "com.google.android.apps.messaging"),
        "messages" to listOf("com.samsung.android.messaging", "com.google.android.apps.messaging"),
        "texts" to listOf("com.samsung.android.messaging", "com.google.android.apps.messaging"),
        "browser" to listOf("com.sec.android.app.sbrowser", "com.android.chrome", "org.mozilla.firefox"),
        "internet" to listOf("com.sec.android.app.sbrowser", "com.android.chrome"),
        "notes" to listOf("com.samsung.android.app.notes", "com.google.android.keep"),
        "keep" to listOf("com.google.android.keep"),
        "wellbeing" to listOf("com.samsung.android.forest", "com.google.android.apps.wellbeing"),
        "tiktok" to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
        "music" to listOf("com.spotify.music", "com.google.android.apps.youtube.music", "com.sec.android.app.music"),
        "drive" to listOf("com.google.android.apps.docs"),
        "meet" to listOf("com.google.android.apps.tachyon", "com.google.android.apps.meetings"),
        "teams" to listOf("com.microsoft.teams"),
        "linkedin" to listOf("com.linkedin.android"),
        "snap" to listOf("com.snapchat.android"),
        "reddit" to listOf("com.reddit.frontpage"),
        "netflix" to listOf("com.netflix.mediaclient"),
        "esewa" to listOf("com.f1soft.esewa"),
        "khalti" to listOf("com.khalti")
    )

    private val GENERIC_PACKAGE_SEGMENTS = setOf(
        "com", "org", "net", "io", "app", "apps", "android", "google", "mobile", "client",
        "lite", "free", "pro", "main", "ui", "launcher", "sec", "samsung", "miui", "co"
    )

    /** Lowercase, strip accents/diacritics and collapse anything non-alphanumeric to single spaces. */
    internal fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return decomposed.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
    }

    private fun aliasScore(packageName: String, q: String): Int {
        if (q.isBlank()) return -1
        var best = -1
        for ((alias, packages) in APP_ALIASES) {
            if (packages.none { packageName.equals(it, ignoreCase = true) }) continue
            val s = when {
                alias == q -> 760
                q.length >= 3 && alias.startsWith(q) -> 640
                else -> -1
            }
            if (s > best) best = s
        }
        return best
    }

    private fun packageSegmentScore(packageName: String, q: String): Int {
        if (q.length < 4) return -1
        val segments = packageName.lowercase(Locale.ROOT).split('.', '_')
            .filter { it.length >= 3 && it !in GENERIC_PACKAGE_SEGMENTS }
        return if (segments.any { it.startsWith(q) || it == q }) PACKAGE_ONLY_SCORE else -1
    }

    /**
     * Filters and ranks installed apps based on a recognized search query string,
     * returning [AppMatchResult] objects containing highlighting indices.
     */
    fun matchAppsWithHighlight(
        installedApps: List<AppItem>,
        query: String,
        limit: Int = 100,
        isScribbleSearch: Boolean = false,
        learnedBoosts: Map<String, Int> = emptyMap()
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
            val labelNorm = normalize(app.label)
            val labelCompact = labelNorm.replace(" ", "")
            val packageName = app.packageName.lowercase(Locale.ROOT).trim()
            var bestScore = -1
            var bestHighlightStart = -1
            var bestHighlightEnd = -1

            for (q in queriesToTest) {
                var score = -1
                var hStart = -1
                var hEnd = -1
                val qNorm = normalize(q).ifBlank { q }
                val qCompact = qNorm.replace(" ", "")

                if (isScribbleSearch) {
                    // Exact prefix & word boundary first, then fuzzy subsequence & typo tolerance for multi-char scribble
                    if (labelLower.startsWith(q)) {
                        score = 800 - labelLower.length
                        hStart = 0
                        hEnd = q.length
                    } else if (labelNorm.split(" ").any { word -> word.startsWith(qNorm) }) {
                        val idx = labelLower.indexOf(q)
                        if (idx >= 0) {
                            score = 600 - labelLower.length
                            hStart = idx
                            hEnd = idx + q.length
                        } else {
                            score = 560 - labelLower.length
                        }
                    } else if (q.length >= 2 && labelLower.contains(q)) {
                        val idx = labelLower.indexOf(q)
                        score = 420 - idx
                        hStart = idx
                        hEnd = idx + q.length
                    } else if (q.length >= 3 && aliasScore(packageName, qNorm) > 0) {
                        score = aliasScore(packageName, qNorm) - 200
                    } else if (q.length >= 2) {
                        val fuzzy = fuzzyScore(labelCompact, qCompact)
                        if (fuzzy > 0) {
                            score = fuzzy
                        } else if (q.length >= 3) {
                            val tiered = TieredSearchRanker.scoreCandidate(
                                query = q,
                                primaryLabel = app.label,
                                packageName = app.packageName
                            )
                            if (tiered > 0.0) {
                                score = (tiered * 14.0).toInt().coerceIn(25, 160)
                            }
                        }
                    }
                } else {
                    val alias = aliasScore(packageName, qNorm)
                    if (labelLower == q || labelNorm == qNorm || (qCompact.length >= 3 && labelCompact == qCompact)) {
                        score = 1000
                        hStart = 0
                        hEnd = app.label.length
                    } else if (labelLower.startsWith(q) || labelNorm.startsWith(qNorm)) {
                        score = 800 - labelLower.length
                        hStart = 0
                        hEnd = q.length.coerceAtMost(app.label.length)
                    } else if (alias >= 760) {
                        score = alias
                    } else if (labelNorm.split(" ").any { word -> word.startsWith(qNorm) }) {
                        val idx = labelLower.indexOf(q)
                        score = 600 - labelLower.length
                        if (idx >= 0) {
                            hStart = idx
                            hEnd = idx + q.length
                        }
                    } else if (alias > 0) {
                        score = alias
                    } else if (qCompact.length >= 3 && labelCompact.startsWith(qCompact)) {
                        score = 560 - labelCompact.length
                    } else if (getInitials(labelNorm) == qCompact) {
                        score = 500
                        hStart = 0
                        hEnd = q.length.coerceAtMost(app.label.length)
                    } else if (labelLower.contains(q)) {
                        val idx = labelLower.indexOf(q)
                        score = 400 - idx
                        hStart = idx
                        hEnd = idx + q.length
                    } else if (qCompact.length >= 3 && labelCompact.contains(qCompact)) {
                        score = 380 - labelCompact.indexOf(qCompact)
                    } else if (q.length >= 2 && fuzzyScore(labelCompact, qCompact) > 0) {
                        score = fuzzyScore(labelCompact, qCompact)
                    } else {
                        val pkgSeg = packageSegmentScore(packageName, qCompact)
                        if (pkgSeg > 0) {
                            score = pkgSeg
                        } else if (q.length >= 3) {
                            val tiered = TieredSearchRanker.scoreCandidate(
                                query = q,
                                primaryLabel = app.label,
                                packageName = app.packageName
                            )
                            if (tiered > 0.0) {
                                score = (tiered * 12.0).toInt().coerceIn(20, 140)
                            }
                        } else {
                            score = -1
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
                val boostCount = learnedBoosts[app.packageName] ?: 0
                val boostedScore = if (boostCount > 0) {
                    bestScore + 280 + (boostCount.coerceAtMost(20) * 35)
                } else bestScore
                scoredList.add(
                    AppMatchResult(
                        app = app,
                        highlightStart = bestHighlightStart,
                        highlightEnd = bestHighlightEnd,
                        score = boostedScore
                    )
                )
            }
        }

        // When the user typed something that clearly names an app, drop weak package-name-only
        // hits (e.g. Telegram's "org.telegram.messenger" for the query "messenger").
        val hasStrongLabelMatch = scoredList.any { it.score >= 400 }
        val filtered = if (hasStrongLabelMatch) {
            scoredList.filter { it.score > PACKAGE_ONLY_SCORE }
        } else {
            scoredList
        }

        return filtered
            .sortedWith(compareByDescending<AppMatchResult> { it.score }.thenBy { it.app.label.length })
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
        isScribbleSearch: Boolean = false,
        learnedBoosts: Map<String, Int> = emptyMap()
    ): List<AppItem> {
        return matchAppsWithHighlight(installedApps, query, limit, isScribbleSearch, learnedBoosts)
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
        if (label.isEmpty() || query.isEmpty()) return -1
        // 1. Ordered subsequence match (must start on the first letter of the label or a word to avoid noise)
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
            // Reject very loose subsequences (letters scattered across a long label)
            if (query.length >= 3 && span > query.length * 3) return -1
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
