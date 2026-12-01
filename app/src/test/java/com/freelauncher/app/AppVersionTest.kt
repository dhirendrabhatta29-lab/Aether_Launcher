package com.freelauncher.app

import com.freelauncher.app.ui.components.pickReleaseApkAssetName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AppVersionTest {

    @Test
    fun `verify build config version name is defined`() {
        assertNotNull(BuildConfig.VERSION_NAME)
        assertFalse(BuildConfig.VERSION_NAME.isBlank())
    }

    @Test
    fun `pickReleaseApkAssetName prefers app-release apk when present`() {
        val selected = pickReleaseApkAssetName(
            listOf("Aether-v9.0.1-debug.apk", "Aether-v9.0.1-release.apk", "app-release.apk")
        )
        assertEquals("app-release.apk", selected)
    }

    @Test
    fun `pickReleaseApkAssetName falls back to versioned release apk`() {
        val selected = pickReleaseApkAssetName(
            listOf("Aether-v9.0-debug.apk", "Aether-v9.0-release.apk")
        )
        assertEquals("Aether-v9.0-release.apk", selected)
    }

    @Test
    fun `pickReleaseApkAssetName avoids debug apk when release keyword absent`() {
        val selected = pickReleaseApkAssetName(
            listOf("Aether-v9.0-debug.apk", "Aether-v9.0.apk")
        )
        assertEquals("Aether-v9.0.apk", selected)
    }

    @Test
    fun `pickReleaseApkAssetName returns null when no apk assets exist`() {
        val selected = pickReleaseApkAssetName(listOf("checksums.txt", "notes.md"))
        assertNull(selected)
    }
}
