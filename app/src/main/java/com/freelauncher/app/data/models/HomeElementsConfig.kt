package com.freelauncher.app.data.models

import java.util.Locale

/**
 * Independent customization settings for each Home Screen hero element so users can toggle,
 * scale, space, style, and independently position Clock, Date, Weather & Battery,
 * Quick Actions, and Greetings across a snap-grid canvas.
 */
data class HomeElementsConfig(
    val showClock: Boolean = true,
    val clockScale: Float = 1.0f,
    val clockOffsetYDp: Int = 0,
    val clockOpacity: Float = 1.0f,
    val showDate: Boolean = true,
    val useBikramSambatDate: Boolean = false,
    val dateScale: Float = 1.0f,
    val dateTopGapDp: Int = 10,
    val weatherBatteryScale: Float = 1.0f,
    val weatherBatteryStyle: String = "plain", // "plain", "pill", "frosted"
    val weatherBatteryTopGapDp: Int = 4,
    val showWeatherPart: Boolean = true,
    val showBatteryPart: Boolean = true,
    val quickActionsSpacingDp: Int = 12,
    val quickActionsRowGapDp: Int = 10,
    val quickActionsTopGapDp: Int = 10,
    val quickActionsOpacity: Float = 1.0f,
    val quickActionsLayoutStyle: String = "grid", // "grid", "circular", "butterfly", "arc", "diamond"
    val finderPillScale: Float = 1.0f,
    val finderPillHideBackground: Boolean = false,
    val showGreeting: Boolean = true,
    val greetingScale: Float = 1.0f,
    val greetingStyle: String = "plain", // "plain", "italic", "pill", "frosted"
    val greetingTopGapDp: Int = 8,
    val greetingOpacity: Float = 0.85f,
    // Independent free-grid coordinates (normalized 0.08..0.92 across screen width & height)
    val freeGridEnabled: Boolean = false,
    val clockPosX: Float = 0.50f,
    val clockPosY: Float = 0.28f,
    val datePosX: Float = 0.50f,
    val datePosY: Float = 0.42f,
    val weatherPosX: Float = 0.50f,
    val weatherPosY: Float = 0.48f,
    val quickActionsPosX: Float = 0.50f,
    val quickActionsPosY: Float = 0.56f,
    val greetingPosX: Float = 0.50f,
    val greetingPosY: Float = 0.65f,
    val stickyNoteLocation: String = "home" // "home", "widgets", "both"
) {
    companion object {
        fun serialize(cfg: HomeElementsConfig): String {
            fun fmt(v: Float, min: Float, max: Float) =
                String.format(Locale.US, "%.2f", v.coerceIn(min, max))
            return listOf(
                "showClock=${cfg.showClock}",
                "clockScale=${fmt(cfg.clockScale, 0.6f, 1.5f)}",
                "clockOffsetYDp=${cfg.clockOffsetYDp.coerceIn(-40, 40)}",
                "clockOpacity=${fmt(cfg.clockOpacity, 0.2f, 1.0f)}",
                "showDate=${cfg.showDate}",
                "useBikramSambatDate=${cfg.useBikramSambatDate}",
                "dateScale=${fmt(cfg.dateScale, 0.7f, 1.5f)}",
                "dateTopGapDp=${cfg.dateTopGapDp.coerceIn(0, 32)}",
                "weatherBatteryScale=${fmt(cfg.weatherBatteryScale, 0.7f, 1.5f)}",
                "weatherBatteryStyle=${cfg.weatherBatteryStyle}",
                "weatherBatteryTopGapDp=${cfg.weatherBatteryTopGapDp.coerceIn(0, 28)}",
                "showWeatherPart=${cfg.showWeatherPart}",
                "showBatteryPart=${cfg.showBatteryPart}",
                "quickActionsSpacingDp=${cfg.quickActionsSpacingDp.coerceIn(2, 36)}",
                "quickActionsRowGapDp=${cfg.quickActionsRowGapDp.coerceIn(2, 32)}",
                "quickActionsTopGapDp=${cfg.quickActionsTopGapDp.coerceIn(0, 32)}",
                "quickActionsOpacity=${fmt(cfg.quickActionsOpacity, 0.25f, 1.0f)}",
                "quickActionsLayoutStyle=${cfg.quickActionsLayoutStyle}",
                "finderPillScale=${fmt(cfg.finderPillScale, 0.75f, 1.40f)}",
                "finderPillHideBackground=${cfg.finderPillHideBackground}",
                "showGreeting=${cfg.showGreeting}",
                "greetingScale=${fmt(cfg.greetingScale, 0.7f, 1.5f)}",
                "greetingStyle=${cfg.greetingStyle}",
                "greetingTopGapDp=${cfg.greetingTopGapDp.coerceIn(0, 32)}",
                "greetingOpacity=${fmt(cfg.greetingOpacity, 0.2f, 1.0f)}",
                "freeGridEnabled=${cfg.freeGridEnabled}",
                "clockPosX=${fmt(cfg.clockPosX, 0.08f, 0.92f)}",
                "clockPosY=${fmt(cfg.clockPosY, 0.10f, 0.90f)}",
                "datePosX=${fmt(cfg.datePosX, 0.08f, 0.92f)}",
                "datePosY=${fmt(cfg.datePosY, 0.10f, 0.90f)}",
                "weatherPosX=${fmt(cfg.weatherPosX, 0.08f, 0.92f)}",
                "weatherPosY=${fmt(cfg.weatherPosY, 0.10f, 0.90f)}",
                "quickActionsPosX=${fmt(cfg.quickActionsPosX, 0.08f, 0.92f)}",
                "quickActionsPosY=${fmt(cfg.quickActionsPosY, 0.10f, 0.90f)}",
                "greetingPosX=${fmt(cfg.greetingPosX, 0.08f, 0.92f)}",
                "greetingPosY=${fmt(cfg.greetingPosY, 0.10f, 0.90f)}",
                "stickyNoteLocation=${cfg.stickyNoteLocation}"
            ).joinToString(";")
        }

        fun deserialize(raw: String?): HomeElementsConfig {
            if (raw.isNullOrBlank()) return HomeElementsConfig()
            val map = raw.split(";")
                .mapNotNull { entry ->
                    val idx = entry.indexOf('=')
                    if (idx > 0) entry.substring(0, idx) to entry.substring(idx + 1) else null
                }
                .toMap()

            fun b(key: String, def: Boolean) = map[key]?.toBooleanStrictOrNull() ?: def
            fun f(key: String, def: Float, min: Float, max: Float) =
                (map[key]?.toFloatOrNull() ?: def).coerceIn(min, max)
            fun i(key: String, def: Int, min: Int, max: Int) =
                (map[key]?.toIntOrNull() ?: def).coerceIn(min, max)

            return HomeElementsConfig(
                showClock = b("showClock", true),
                clockScale = f("clockScale", 1.0f, 0.6f, 1.5f),
                clockOffsetYDp = i("clockOffsetYDp", 0, -40, 40),
                clockOpacity = f("clockOpacity", 1.0f, 0.2f, 1.0f),
                showDate = b("showDate", true),
                useBikramSambatDate = b("useBikramSambatDate", false),
                dateScale = f("dateScale", 1.0f, 0.7f, 1.5f),
                dateTopGapDp = i("dateTopGapDp", 10, 0, 32),
                weatherBatteryScale = f("weatherBatteryScale", 1.0f, 0.7f, 1.5f),
                weatherBatteryStyle = map["weatherBatteryStyle"]?.takeIf { it in setOf("plain", "pill", "frosted") } ?: "plain",
                weatherBatteryTopGapDp = i("weatherBatteryTopGapDp", 4, 0, 28),
                showWeatherPart = b("showWeatherPart", true),
                showBatteryPart = b("showBatteryPart", true),
                quickActionsSpacingDp = i("quickActionsSpacingDp", 12, 2, 36),
                quickActionsRowGapDp = i("quickActionsRowGapDp", 10, 2, 32),
                quickActionsTopGapDp = i("quickActionsTopGapDp", 10, 0, 32),
                quickActionsOpacity = f("quickActionsOpacity", 1.0f, 0.25f, 1.0f),
                quickActionsLayoutStyle = map["quickActionsLayoutStyle"]?.takeIf {
                    it in setOf("grid", "circular", "butterfly", "arc", "diamond")
                } ?: "grid",
                finderPillScale = f("finderPillScale", 1.0f, 0.75f, 1.40f),
                finderPillHideBackground = b("finderPillHideBackground", false),
                showGreeting = b("showGreeting", true),
                greetingScale = f("greetingScale", 1.0f, 0.7f, 1.5f),
                greetingStyle = map["greetingStyle"]?.takeIf { it in setOf("plain", "italic", "pill", "frosted") } ?: "plain",
                greetingTopGapDp = i("greetingTopGapDp", 8, 0, 32),
                greetingOpacity = f("greetingOpacity", 0.85f, 0.2f, 1.0f),
                freeGridEnabled = b("freeGridEnabled", false),
                clockPosX = f("clockPosX", 0.50f, 0.08f, 0.92f),
                clockPosY = f("clockPosY", 0.28f, 0.10f, 0.90f),
                datePosX = f("datePosX", 0.50f, 0.08f, 0.92f),
                datePosY = f("datePosY", 0.42f, 0.10f, 0.90f),
                weatherPosX = f("weatherPosX", 0.50f, 0.08f, 0.92f),
                weatherPosY = f("weatherPosY", 0.48f, 0.10f, 0.90f),
                quickActionsPosX = f("quickActionsPosX", 0.50f, 0.08f, 0.92f),
                quickActionsPosY = f("quickActionsPosY", 0.56f, 0.10f, 0.90f),
                greetingPosX = f("greetingPosX", 0.50f, 0.08f, 0.92f),
                greetingPosY = f("greetingPosY", 0.65f, 0.10f, 0.90f),
                stickyNoteLocation = map["stickyNoteLocation"]?.takeIf { it in setOf("home", "widgets", "both") } ?: "home"
            )
        }
    }
}
