package com.freelauncher.app

import com.freelauncher.app.data.service.AetherCommandPetEngine
import com.freelauncher.app.ui.util.BikramSambatCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AetherPhase23UnitTest {

    @Test
    fun devanagariDigitsAndMonths_formatCorrectly() {
        assertEquals("२०८३", BikramSambatCalendar.toDevanagariDigits("2083"))
        assertEquals("१५", BikramSambatCalendar.toDevanagariDigits("15"))
        assertEquals("पुष", BikramSambatCalendar.DEVANAGARI_MONTH_NAMES[8])
        assertEquals(7, BikramSambatCalendar.DEVANAGARI_WEEKDAYS.size)
    }

    @Test
    fun commandPetEngine_parsesSmartVolumeBrightnessWhatsAppAndCalls() {
        val volMax = AetherCommandPetEngine.parseCommand("take the volume to the max")
        assertTrue(volMax is AetherCommandPetEngine.ParsedCommand.Volume)
        assertEquals("max", (volMax as AetherCommandPetEngine.ParsedCommand.Volume).level)

        val brightMax = AetherCommandPetEngine.parseCommand("take brightness to the max")
        assertTrue(brightMax is AetherCommandPetEngine.ParsedCommand.Brightness)
        assertEquals(100, (brightMax as AetherCommandPetEngine.ParsedCommand.Brightness).percent)

        val waChat = AetherCommandPetEngine.parseCommand("open whatsapp chat with Didi")
        assertTrue(waChat is AetherCommandPetEngine.ParsedCommand.SendWhatsApp)
        assertEquals("Didi", (waChat as AetherCommandPetEngine.ParsedCommand.SendWhatsApp).recipient)

        val call = AetherCommandPetEngine.parseCommand("call Mom")
        assertTrue(call is AetherCommandPetEngine.ParsedCommand.CallContact)
        assertEquals("Mom", (call as AetherCommandPetEngine.ParsedCommand.CallContact).query)

        val open = AetherCommandPetEngine.parseCommand("open Chrome")
        assertTrue(open is AetherCommandPetEngine.ParsedCommand.OpenApp)
        assertEquals("Chrome", (open as AetherCommandPetEngine.ParsedCommand.OpenApp).query)
    }
}
