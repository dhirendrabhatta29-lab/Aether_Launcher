package com.freelauncher.app

import com.freelauncher.app.data.models.AppItemCustomization
import com.freelauncher.app.data.models.ContextProfile
import com.freelauncher.app.data.models.ShowInMode
import com.freelauncher.app.data.service.TieredSearchRanker
import com.freelauncher.app.data.service.UniversalSearchManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TelosFeaturesTest {

    @Test
    fun tieredRanker_exactBeatsPrefixAndUsageTieBreaker() {
        val exact = TieredSearchRanker.scoreCandidate("set", "Set", usageCount = 0, maxUsageCount = 100)
        val prefixHighUsage = TieredSearchRanker.scoreCandidate("set", "Settings", usageCount = 100, maxUsageCount = 100)
        val substringHighUsage = TieredSearchRanker.scoreCandidate("set", "Preset Tool", usageCount = 100, maxUsageCount = 100)
        assertTrue("Exact must beat heavily-used prefix", exact > prefixHighUsage)
        assertTrue("Prefix must beat heavily-used substring", prefixHighUsage > substringHighUsage)
    }

    @Test
    fun tieredRanker_foldsDiacriticsAndMatchesPackage() {
        val score = TieredSearchRanker.scoreCandidate(
            query = "cafe",
            primaryLabel = "Café",
            packageName = "com.example.coffee"
        )
        assertTrue("Diacritic folding should produce exact match", score >= 9.0)
        val pkgScore = TieredSearchRanker.scoreCandidate(
            query = "maps",
            primaryLabel = "नक्सा",
            packageName = "com.google.android.apps.maps"
        )
        assertTrue("Package fallback should match localized label", pkgScore > 0.0)
    }

    @Test
    fun calculator_supportsHexBinaryOctalAndCommaDecimals() {
        assertEquals("255", UniversalSearchManager.evaluateMathExpression("0xFF"))
        assertEquals("5", UniversalSearchManager.evaluateMathExpression("0b101"))
        assertEquals("15", UniversalSearchManager.evaluateMathExpression("017"))
        assertEquals("4", UniversalSearchManager.evaluateMathExpression("1,5 + 2,5"))
        assertEquals("16", UniversalSearchManager.evaluateMathExpression("0x0A + 6"))
    }

    @Test
    fun appCustomizationAndContextProfiles_roundTrip() {
        val map = mapOf(
            "com.example.a" to AppItemCustomization("com.example.a", "Mail", ShowInMode.SEARCH_ONLY, "com.example.b")
        )
        val restored = AppItemCustomization.deserializeMap(AppItemCustomization.serializeMap(map))
        assertEquals("Mail", restored["com.example.a"]?.customLabel)
        assertEquals(ShowInMode.SEARCH_ONLY, restored["com.example.a"]?.showInMode)
        assertEquals("com.example.b", restored["com.example.a"]?.shutterPackage)

        val profiles = listOf(ContextProfile("work", "Work", listOf("phone", "calendar"), listOf("com.game.test")))
        val restoredProfiles = ContextProfile.deserializeList(ContextProfile.serializeList(profiles))
        assertEquals(1, restoredProfiles.size)
        assertEquals("Work", restoredProfiles[0].name)
        assertEquals(listOf("com.game.test"), restoredProfiles[0].freezePackages)
    }
}
