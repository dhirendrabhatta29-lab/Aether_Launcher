package com.freelauncher.app.data.models

data class AppCategoryInfo(
    val id: String,
    val title: String,
    val isCustom: Boolean = false,
    val isHidden: Boolean = false,
    val order: Int = 0
)

data class AppItem(
    val id: String = "",
    val packageName: String,
    val activityName: String = "",
    val label: String,
    val category: AppCategory = AppCategory.TOOLS,
    val categoryId: String = category.name,
    val categoryTitle: String = category.title,
    val monogram: String = "",
    val isPinned: Boolean = false,
    val pinIndex: Int = -1,
    val userSerialNumber: Long = 0L,
    val isDualApp: Boolean = false
)

enum class AppCategory(val title: String) {
    COMMUNICATION("COMMUNICATION"),
    SOCIAL("SOCIAL"),
    PRODUCTIVITY("PRODUCTIVITY"),
    WORK("WORK"),
    FINANCE("FINANCE"),
    SHOPPING("SHOPPING"),
    MEDIA("MEDIA"),
    PHOTOGRAPHY("PHOTOGRAPHY"),
    TRAVEL("TRAVEL"),
    FOOD("FOOD"),
    UTILITIES("UTILITIES"),
    TOOLS("TOOLS"),
    NEWS("NEWS"),
    GAMES("GAMES"),
    HEALTH_FITNESS("HEALTH & FITNESS"),
    EDUCATION("EDUCATION"),
    ENTERTAINMENT("ENTERTAINMENT"),
    SYSTEM("SYSTEM");

    companion object {
        fun fromId(id: String): AppCategory {
            return entries.find { it.name.equals(id, ignoreCase = true) } ?: TOOLS
        }
    }
}

enum class AppDrawerStyle(val id: String, val displayName: String, val subtitle: String) {
    NEO_MINIMAL("neo_minimal", "Neo Minimal List", "Swipeable categories with Niagara A–Z wave rail"),
    IOS_LIBRARY("ios_library", "iOS App Library", "Smart 2×2 Liquid Glass category folders with expandable sheets"),
    PIXEL_DRAWER("pixel_drawer", "Pixel App Drawer", "Material You icon grid with top Suggested Apps row"),
    CLASSIC("classic", "Classic Compact", "Compact alphabetical list with quick index");

    companion object {
        fun fromName(name: String): AppDrawerStyle {
            return entries.find { it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true) } ?: NEO_MINIMAL
        }
    }
}

enum class SixAppsAlignment(val id: String, val displayName: String) {
    LEFT("left", "Left"),
    CENTER("center", "Center"),
    RIGHT("right", "Right");

    companion object {
        fun fromName(name: String): SixAppsAlignment {
            return entries.find { it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true) } ?: LEFT
        }
    }
}

enum class AllAppsAlignment(val id: String, val displayName: String) {
    LEFT("left", "Left"),
    CENTER("center", "Center"),
    RIGHT("right", "Right");

    companion object {
        fun fromName(name: String, default: AllAppsAlignment = LEFT): AllAppsAlignment {
            return entries.find { it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true) } ?: default
        }
    }
}

data class LauncherPageConfig(
    val screenName: String,
    val title: String,
    val subtitle: String,
    val isEnabled: Boolean = true,
    val order: Int = 0
)

data class BoundWidgetItem(
    val appWidgetId: Int,
    val providerPackage: String,
    val providerClass: String,
    val label: String,
    val heightDp: Int = 180,
    val glassPresetId: String = "liquid",
    val forceLiquidGlass: Boolean = true
)
