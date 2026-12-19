package com.freelauncher.app.data.models

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Per-item visibility modes (#11).
 */
enum class ShowInMode(val id: String, val label: String) {
    GRID_AND_SEARCH("grid_and_search", "Grid & Search"),
    SEARCH_ONLY("search_only", "Search Only"),
    HIDDEN("hidden", "Hidden");

    companion object {
        fun fromId(raw: String?): ShowInMode =
            entries.firstOrNull { it.id == raw } ?: GRID_AND_SEARCH
    }
}

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
private fun dec(s: String): String = try { URLDecoder.decode(s, "UTF-8") } catch (_: Throwable) { s }

/**
 * Per-item customization (#11) + Shutter secondary action (Optional #1).
 */
data class AppItemCustomization(
    val packageName: String,
    val customLabel: String = "",
    val showInMode: ShowInMode = ShowInMode.GRID_AND_SEARCH,
    val shutterPackage: String = ""
) {
    companion object {
        fun serializeMap(map: Map<String, AppItemCustomization>): String {
            return map.values.filterNot { item ->
                item.customLabel.isBlank() &&
                    item.showInMode == ShowInMode.GRID_AND_SEARCH &&
                    item.shutterPackage.isBlank()
            }.joinToString("\n") { item ->
                listOf(enc(item.packageName), enc(item.customLabel), item.showInMode.id, enc(item.shutterPackage)).joinToString("|")
            }
        }

        fun deserializeMap(raw: String?): Map<String, AppItemCustomization> {
            if (raw.isNullOrBlank()) return emptyMap()
            return buildMap {
                raw.lineSequence().forEach { line ->
                    val parts = line.split("|")
                    if (parts.size >= 4) {
                        val pkg = dec(parts[0])
                        if (pkg.isNotBlank()) {
                            put(
                                pkg,
                                AppItemCustomization(
                                    packageName = pkg,
                                    customLabel = dec(parts[1]),
                                    showInMode = ShowInMode.fromId(parts[2]),
                                    shutterPackage = dec(parts[3])
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Context Profile (Optional #2) — temporarily swaps dock/quick-action icons & freeze preset.
 */
data class ContextProfile(
    val id: String,
    val name: String,
    val quickIconKeys: List<String> = emptyList(),
    val freezePackages: List<String> = emptyList()
) {
    companion object {
        fun serializeList(list: List<ContextProfile>): String {
            return list.joinToString("\n") { p ->
                val q = p.quickIconKeys.joinToString(",") { enc(it) }
                val f = p.freezePackages.joinToString(",") { enc(it) }
                listOf(enc(p.id), enc(p.name), q, f).joinToString("|")
            }
        }

        fun deserializeList(raw: String?): List<ContextProfile> {
            if (raw.isNullOrBlank()) return emptyList()
            return buildList {
                raw.lineSequence().forEach { line ->
                    val parts = line.split("|")
                    if (parts.size >= 4) {
                        val id = dec(parts[0])
                        if (id.isNotBlank()) {
                            val name = dec(parts[1])
                            val q = parts[2].split(",").filter { it.isNotBlank() }.map { dec(it) }
                            val f = parts[3].split(",").filter { it.isNotBlank() }.map { dec(it) }
                            add(ContextProfile(id = id, name = name, quickIconKeys = q, freezePackages = f))
                        }
                    }
                }
            }
        }
    }
}
