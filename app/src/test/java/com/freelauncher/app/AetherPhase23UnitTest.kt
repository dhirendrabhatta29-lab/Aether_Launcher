package com.freelauncher.app

import com.freelauncher.app.data.service.AetherCommandPetEngine
import com.freelauncher.app.data.service.MinusBudgetBridge
import com.freelauncher.app.ui.util.BikramSambatCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    fun minusQuickExpense_parsesValidAndRejectsInvalid() {
        val q1 = MinusBudgetBridge.parseQuickExpense("-250 coffee")
        assertNotNull(q1)
        assertEquals(250.0, q1!!.amount, 0.01)
        assertEquals("coffee", q1.label)

        val q2 = MinusBudgetBridge.parseQuickExpense("minus 120.50 lunch")
        assertNotNull(q2)
        assertEquals(120.50, q2!!.amount, 0.01)
        assertEquals("lunch", q2.label)

        assertNull(MinusBudgetBridge.parseQuickExpense("chrome"))
        assertNull(MinusBudgetBridge.parseQuickExpense("250"))
    }

    @Test
    fun commandPetEngine_parsesSystemContactAndAppCommands() {
        val wifiOff = AetherCommandPetEngine.parseCommand("wifi off")
        assertTrue(wifiOff is AetherCommandPetEngine.ParsedCommand.SystemToggle)
        assertEquals("wifi", (wifiOff as AetherCommandPetEngine.ParsedCommand.SystemToggle).target)
        assertEquals(false, wifiOff.enable)

        val bright = AetherCommandPetEngine.parseCommand("brightness 65")
        assertTrue(bright is AetherCommandPetEngine.ParsedCommand.Brightness)
        assertEquals(65, (bright as AetherCommandPetEngine.ParsedCommand.Brightness).percent)

        val call = AetherCommandPetEngine.parseCommand("call Mom")
        assertTrue(call is AetherCommandPetEngine.ParsedCommand.CallContact)
        assertEquals("Mom", (call as AetherCommandPetEngine.ParsedCommand.CallContact).query)

        val wa = AetherCommandPetEngine.parseCommand("whatsapp Alex running late")
        assertTrue(wa is AetherCommandPetEngine.ParsedCommand.SendWhatsApp)
        assertEquals("Alex", (wa as AetherCommandPetEngine.ParsedCommand.SendWhatsApp).recipient)
        assertEquals("running late", wa.message)

        val open = AetherCommandPetEngine.parseCommand("open Chrome")
        assertTrue(open is AetherCommandPetEngine.ParsedCommand.OpenApp)
        assertEquals("Chrome", (open as AetherCommandPetEngine.ParsedCommand.OpenApp).query)
    }
}
