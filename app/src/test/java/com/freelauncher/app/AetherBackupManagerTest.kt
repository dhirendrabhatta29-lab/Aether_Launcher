package com.freelauncher.app

import com.freelauncher.app.data.service.AetherBackupManager
import com.freelauncher.app.data.service.BackupFeedEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AetherBackupManagerTest {

    @Test
    fun serializeAndParseFullV2BackupRoundTrip() {
        val raw = AetherBackupManager.serializeBackup(
            appVersion = "9.1",
            settings = mapOf(
                "theme_mode" to "aurora_midnight",
                "theme_accent_preset" to "emerald",
                "theme_contrast_mode" to "amoled",
                "liquid_glass_preset" to "crystal",
                "finder_button_offset_y_dp" to "52",
                "home_elements_config" to "freeGridEnabled=true;clockPosX=0.25",
                "pin_hash" to "secret_should_be_excluded",
                "pin_salt" to "salt_should_be_excluded",
                "custom_pin" to "1234",
                "bound_widgets_json" to "[{\"id\":99}]",
                "bound_widgets_v1" to "[{\"appWidgetId\":42}]"
            ),
            pinnedAppIds = listOf("app_1", "app_2"),
            feeds = listOf(
                BackupFeedEntry("Tech", "https://example.com/rss", "News", true)
            ),
            wallpaperId = "obsidian_mist",
            themeModeName = "AURORA_MIDNIGHT",
            fontFamilyName = "MONOSPACE",
            clockStyleName = "LARGE_DIGITAL",
            showMonograms = false,
            sixAppsScale = 1.2f
        )

        val parsed = AetherBackupManager.parseBackup(raw)
        assertNotNull(parsed)
        assertEquals(2, parsed?.schemaVersion)
        assertEquals("emerald", parsed?.settings?.get("theme_accent_preset"))
        assertEquals("crystal", parsed?.settings?.get("liquid_glass_preset"))
        assertEquals("52", parsed?.settings?.get("finder_button_offset_y_dp"))
        assertEquals(listOf("app_1", "app_2"), parsed?.pinnedAppIds)
        assertEquals(1, parsed?.feeds?.size)
        assertEquals("https://example.com/rss", parsed?.feeds?.first()?.url)

        // Sensitive / device-bound entries must never be exported
        assertFalse(parsed!!.settings.containsKey("pin_hash"))
        assertFalse(parsed.settings.containsKey("pin_salt"))
        assertFalse(parsed.settings.containsKey("custom_pin"))
        assertFalse(parsed.settings.containsKey("bound_widgets_json"))
        assertFalse(parsed.settings.containsKey("bound_widgets_v1"))
    }

    @Test
    fun parseBackupSupportsLegacyV1AndStripsUtf8Bom() {
        val legacyWithBom = "\uFEFF" + """
            {
              "wallpaper_id": "pure_black",
              "theme_mode": "OLED_BLACK",
              "font_family": "SANS_SERIF",
              "clock_style": "MINIMAL_WORDMARK",
              "show_monograms": true,
              "six_apps_scale": 1.15,
              "pinned_app_ids": ["p1", "p2"]
            }
        """.trimIndent()

        val parsed = AetherBackupManager.parseBackup(legacyWithBom)
        assertNotNull(parsed)
        assertEquals(1, parsed?.schemaVersion)
        assertEquals("pure_black", parsed?.legacyWallpaperId)
        assertEquals("OLED_BLACK", parsed?.legacyThemeMode)
        assertEquals(listOf("p1", "p2"), parsed?.pinnedAppIds)
        assertTrue(parsed?.legacyShowMonograms == true)
    }

    @Test
    fun parseBackupReturnsNullOnMalformedInput() {
        assertNull(AetherBackupManager.parseBackup("not json at all"))
        assertNull(AetherBackupManager.parseBackup("{}"))
    }
}
