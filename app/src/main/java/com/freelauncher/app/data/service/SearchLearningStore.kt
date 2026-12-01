package com.freelauncher.app.data.service

import android.content.Context
import org.json.JSONObject
import java.util.Locale

/**
 * Lightweight on-device learning store that remembers which app the user most frequently selects
 * for a given search query (e.g., "gallery" -> Samsung Gallery vs Google Photos), boosting that
 * choice to the top of future Finder / App Drawer recommendations.
 */
object SearchLearningStore {

    private const val PREFS_NAME = "aether_search_learning"
    private const val KEY_MAP = "query_pkg_counts_json"
    private const val MAX_QUERIES = 180

    @Volatile
    private var cachedMap: MutableMap<String, MutableMap<String, Int>>? = null

    @Synchronized
    private fun loadMap(context: Context): MutableMap<String, MutableMap<String, Int>> {
        cachedMap?.let { return it }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_MAP, null)
        val map = linkedMapOf<String, MutableMap<String, Int>>()
        if (!raw.isNullOrBlank()) {
            try {
                val root = JSONObject(raw)
                val qIter = root.keys()
                while (qIter.hasNext()) {
                    val qKey = qIter.next()
                    val pkgObj = root.optJSONObject(qKey) ?: continue
                    val inner = linkedMapOf<String, Int>()
                    val pIter = pkgObj.keys()
                    while (pIter.hasNext()) {
                        val pkg = pIter.next()
                        val cnt = pkgObj.optInt(pkg, 0)
                        if (cnt > 0) inner[pkg] = cnt
                    }
                    if (inner.isNotEmpty()) map[qKey] = inner
                }
            } catch (_: Exception) {
            }
        }
        cachedMap = map
        return map
    }

    @Synchronized
    private fun persistMap(context: Context, map: MutableMap<String, MutableMap<String, Int>>) {
        while (map.size > MAX_QUERIES) {
            val firstKey = map.keys.firstOrNull() ?: break
            map.remove(firstKey)
        }
        val root = JSONObject()
        map.forEach { (qKey, pkgCounts) ->
            val inner = JSONObject()
            pkgCounts.forEach { (pkg, cnt) -> inner.put(pkg, cnt) }
            root.put(qKey, inner)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MAP, root.toString())
            .apply()
    }

    fun recordSelection(context: Context, rawQuery: String, packageName: String) {
        val normQ = rawQuery.trim().lowercase(Locale.ROOT)
        val pkg = packageName.trim()
        if (normQ.length < 2 || pkg.isBlank()) return

        synchronized(this) {
            val map = loadMap(context)
            val entry = map.getOrPut(normQ) { linkedMapOf() }
            entry[pkg] = (entry[pkg] ?: 0) + 1
            // Also reinforce clean word prefix (min 3 chars) so "gal" starts learning toward "gallery" choice
            if (normQ.length >= 4) {
                val prefix = normQ.take(3)
                val pEntry = map.getOrPut(prefix) { linkedMapOf() }
                pEntry[pkg] = (pEntry[pkg] ?: 0) + 1
            }
            persistMap(context, map)
        }
    }

    fun getBoostsForQuery(context: Context, rawQuery: String): Map<String, Int> {
        val normQ = rawQuery.trim().lowercase(Locale.ROOT)
        if (normQ.length < 2) return emptyMap()
        val map = loadMap(context)

        val exact = map[normQ]
        if (!exact.isNullOrEmpty()) return exact.toMap()

        // Partial prefix match: aggregate learned counts from saved queries starting with normQ
        val merged = mutableMapOf<String, Int>()
        for ((storedQ, counts) in map) {
            if (storedQ.startsWith(normQ) || normQ.startsWith(storedQ)) {
                counts.forEach { (pkg, cnt) ->
                    merged[pkg] = (merged[pkg] ?: 0) + cnt
                }
            }
        }
        return merged
    }
}
