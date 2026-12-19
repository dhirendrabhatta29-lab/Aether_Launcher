package com.freelauncher.app.data.service

import java.text.Normalizer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Tiered Match + Normalized Usage Ranking (#1) and Transliteration / Package-Name Folding (#2).
 *
 * Score tiers guarantee Exact > Prefix > Substring > Fuzzy, while historical usage weight
 * is clamped strictly to [0.0, 0.9] so it only breaks ties within the same match tier.
 */
object TieredSearchRanker {

    private val DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val NON_ALNUM = Regex("[^a-z0-9\\s]+")

    fun foldText(input: String): String {
        if (input.isBlank()) return ""
        val normalized = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
        return DIACRITICS.replace(normalized, "")
            .lowercase(Locale.ROOT)
            .let { NON_ALNUM.replace(it, " ") }
            .trim()
    }

    /**
     * Computes a tiered match score combining text match quality and normalized usage weight.
     * Returns 0.0 when there is no meaningful match.
     */
    fun scoreCandidate(
        query: String,
        primaryLabel: String,
        secondaryAliases: List<String> = emptyList(),
        packageName: String? = null,
        usageCount: Int = 0,
        maxUsageCount: Int = 1
    ): Double {
        val q = foldText(query)
        if (q.isEmpty()) return 0.0

        val rawCandidates = buildList {
            if (primaryLabel.isNotBlank()) add(primaryLabel to 1.0)
            secondaryAliases.forEach { if (it.isNotBlank()) add(it to 0.96) }
            if (!packageName.isNullOrBlank()) {
                val tail = packageName.substringAfterLast('.')
                if (tail.isNotBlank()) add(tail to 0.88)
                add(packageName.replace('.', ' ') to 0.82)
            }
        }

        var bestTierScore = 0.0
        for ((text, weightFactor) in rawCandidates) {
            val cand = foldText(text)
            if (cand.isEmpty()) continue
            val tier = matchTierScore(q, cand) * weightFactor
            if (tier > bestTierScore) bestTierScore = tier
        }

        if (bestTierScore <= 0.0) return 0.0

        val normalizedUsage = if (maxUsageCount > 0 && usageCount > 0) {
            (usageCount.toDouble() / maxUsageCount.toDouble()).coerceIn(0.0, 1.0) * 0.9
        } else {
            0.0
        }
        return bestTierScore + normalizedUsage
    }

    private fun matchTierScore(q: String, cand: String): Double {
        // Tier 1: Exact match (9.0 - 10.0)
        if (cand == q) return 10.0

        // Tier 2: Prefix match (5.0 - 5.5)
        if (cand.startsWith(q)) {
            val closeness = (q.length.toDouble() / cand.length.toDouble()).coerceIn(0.0, 1.0)
            return 5.0 + 0.5 * closeness
        }
        val words = cand.split(' ').filter { it.isNotEmpty() }
        if (words.any { it.startsWith(q) }) {
            return 5.15
        }

        // Acronym match (e.g. "gm" -> "Google Maps")
        if (q.length >= 2 && words.size >= q.length) {
            val initials = words.map { it.first() }.joinToString("")
            if (initials.startsWith(q)) return 4.8
        }

        // Tier 3: Substring match (2.0 - 2.5)
        if (cand.contains(q)) {
            val closeness = (q.length.toDouble() / cand.length.toDouble()).coerceIn(0.0, 1.0)
            return 2.0 + 0.5 * closeness
        }

        // Tier 4: Fuzzy match via Jaro-Winkler (0.3 - 0.7)
        if (q.length >= 3) {
            val bestSim = max(
                jaroWinkler(q, cand),
                words.maxOfOrNull { jaroWinkler(q, it) } ?: 0.0
            )
            if (bestSim >= 0.80) {
                return 0.3 + ((bestSim - 0.80) / 0.20) * 0.4
            }
        }
        return 0.0
    }

    fun jaroWinkler(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        val len1 = s1.length
        val len2 = s2.length
        if (len1 == 0 || len2 == 0) return 0.0

        val matchDist = max(0, max(len1, len2) / 2 - 1)
        val s1Matches = BooleanArray(len1)
        val s2Matches = BooleanArray(len2)
        var matches = 0

        for (i in 0 until len1) {
            val start = max(0, i - matchDist)
            val end = min(i + matchDist + 1, len2)
            for (j in start until end) {
                if (s2Matches[j] || s1[i] != s2[j]) continue
                s1Matches[i] = true
                s2Matches[j] = true
                matches++
                break
            }
        }
        if (matches == 0) return 0.0

        var transpositions = 0
        var k = 0
        for (i in 0 until len1) {
            if (!s1Matches[i]) continue
            while (!s2Matches[k]) k++
            if (s1[i] != s2[k]) transpositions++
            k++
        }

        val m = matches.toDouble()
        val jaro = ((m / len1) + (m / len2) + ((m - transpositions / 2.0) / m)) / 3.0
        var prefix = 0
        for (i in 0 until min(4, min(len1, len2))) {
            if (s1[i] == s2[i]) prefix++ else break
        }
        return jaro + prefix * 0.1 * (1.0 - jaro)
    }
}
