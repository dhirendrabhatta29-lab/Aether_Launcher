package com.freelauncher.app.data.models

import java.util.Locale

/**
 * Independent customization settings for each Home Screen hero element so users can toggle,
 * scale, space, and style Clock, Date, Weather & Battery, Quick Actions, and Greetings separately.
 */
data class HomeElementsConfig(
    val showClock: Boolean = true,
    val clockScale: Float = 1.0f,
    val clockOffsetYDp: Int = 0,
    val clockOpacity: Float = 1.0f,
    val showDate: Boolean = true,
    val dateScale: Float = 1.0f,
    val dateTopGapDp: Int = 10,
    val weatherBatteryScale: Float = 1.0f,
    val weatherBatteryStyle: String = "plain", // "plain", "pill", "frosted"
    val weatherBatteryTopGapDp: Int = 4,
    val showWeatherPart: Boolean = true,
    val showBatteryPart: Boolean = true,
    val quickActionsSpacingDp: Int = 12,
    val quickActionsTopGapDp: Int = 10,
    val quickActionsOpacity: Float = 1.0f,
    val showGreeting: Boolean = true,
    val greetingScale: Float = 1.0f,
    val greetingStyle: String = "plain", // "plain", "italic", "pill", "frosted"
    val greetingTopGapDp: Int = 8,
    val greetingOpacity: Float = 0.85f
) {
    companion object {
        fun serialize(cfg: HomeElementsConfig): String {
            return listOf(
                "showClock=${cfg.showClock}",
                "clockScale=${String.format(Locale.US, "%.2f", cfg.clockScale.coerceIn(0.6f, 1.5f))}",
                "clockOffsetYDp=${cfg.clockOffsetYDp.coerceIn(-40, 40)}",
                "clockOpacity=${String.format(Locale.US, "%.2f", cfg.clockOpacity.coerceIn(0.2f, 1.0f))}",
                "showDate=${cfg.showDate}",
                "dateScale=${String.format(Locale.US, "%.2f", cfg.dateScale.coerceIn(0.7f, 1.5f))}",
                "dateTopGapDp=${cfg.dateTopGapDp.coerceIn(0, 32)}",
                "weatherBatteryScale=${String.format(Locale.US, "%.2f", cfg.weatherBatteryScale.coerceIn(0.7f, 1.5f))}",
                "weatherBatteryStyle=${cfg.weatherBatteryStyle}",
                "weatherBatteryTopGapDp=${cfg.weatherBatteryTopGapDp.coerceIn(0, 28)}",
                "showWeatherPart=${cfg.showWeatherPart}",
                "showBatteryPart=${cfg.showBatteryPart}",
                "quickActionsSpacingDp=${cfg.quickActionsSpacingDp.coerceIn(2, 36)}",
                "quickActionsTopGapDp=${cfg.quickActionsTopGapDp.coerceIn(0, 32)}",
                "quickActionsOpacity=${String.format(Locale.US, "%.2f", cfg.quickActionsOpacity.coerceIn(0.25f, 1.0f))}",
                "showGreeting=${cfg.showGreeting}",
                "greetingScale=${String.format(Locale.US, "%.2f", cfg.greetingScale.coerceIn(0.7f, 1.5f))}",
                "greetingStyle=${cfg.greetingStyle}",
                "greetingTopGapDp=${cfg.greetingTopGapDp.coerceIn(0, 32)}",
                "greetingOpacity=${String.format(Locale.US, "%.2f", cfg.greetingOpacity.coerceIn(0.2f, 1.0f))}"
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
                dateScale = f("dateScale", 1.0f, 0.7f, 1.5f),
                dateTopGapDp = i("dateTopGapDp", 10, 0, 32),
                weatherBatteryScale = f("weatherBatteryScale", 1.0f, 0.7f, 1.5f),
                weatherBatteryStyle = map["weatherBatteryStyle"]?.takeIf { it in setOf("plain", "pill", "frosted") } ?: "plain",
                weatherBatteryTopGapDp = i("weatherBatteryTopGapDp", 4, 0, 28),
                showWeatherPart = b("showWeatherPart", true),
                showBatteryPart = b("showBatteryPart", true),
                quickActionsSpacingDp = i("quickActionsSpacingDp", 12, 2, 36),
                quickActionsTopGapDp = i("quickActionsTopGapDp", 10, 0, 32),
                quickActionsOpacity = f("quickActionsOpacity", 1.0f, 0.25f, 1.0f),
                showGreeting = b("showGreeting", true),
                greetingScale = f("greetingScale", 1.0f, 0.7f, 1.5f),
                greetingStyle = map["greetingStyle"]?.takeIf { it in setOf("plain", "italic", "pill", "frosted") } ?: "plain",
                greetingTopGapDp = i("greetingTopGapDp", 8, 0, 32),
                greetingOpacity = f("greetingOpacity", 0.85f, 0.2f, 1.0f)
            )
        }
    }
}
