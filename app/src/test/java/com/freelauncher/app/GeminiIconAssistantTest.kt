package com.freelauncher.app

import com.freelauncher.app.data.service.AiIconStyleRecipe
import com.freelauncher.app.data.service.GeminiIconAssistant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GeminiIconAssistantTest {

    @Test
    fun recipesSerializeAndDeserializeRoundTrip() {
        val original = mapOf(
            "com.spotify.music" to AiIconStyleRecipe(
                packageName = "com.spotify.music",
                shape = "squircle",
                bgHex = "#112233",
                bgEndHex = "#0B1622",
                fgHex = "#4ADE80",
                borderHex = "#2DD4BF",
                monogram = "SP",
                tintOriginalForeground = true
            ),
            "com.whatsapp" to AiIconStyleRecipe(
                packageName = "com.whatsapp",
                shape = "circle",
                bgHex = "#0A2E1E",
                bgEndHex = "#071E14",
                fgHex = "#86EFAC",
                borderHex = "#4ADE80",
                monogram = "WA",
                tintOriginalForeground = false
            )
        )

        val serialized = GeminiIconAssistant.serializeRecipes(original)
        val restored = GeminiIconAssistant.deserializeRecipes(serialized)

        assertEquals(2, restored.size)
        val spot = restored["com.spotify.music"]
        assertTrue(spot != null)
        assertEquals("squircle", spot?.shape)
        assertEquals("#4ADE80", spot?.fgHex)
        assertEquals("SP", spot?.monogram)
        assertEquals(true, spot?.tintOriginalForeground)

        val wa = restored["com.whatsapp"]
        assertTrue(wa != null)
        assertEquals("circle", wa?.shape)
        assertEquals(false, wa?.tintOriginalForeground)
    }
}
