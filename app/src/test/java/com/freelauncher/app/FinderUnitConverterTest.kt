package com.freelauncher.app

import com.freelauncher.app.ui.screens.evaluateQuickUnitConversion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FinderUnitConverterTest {

    @Test
    fun `explicit conversions work cleanly`() {
        assertEquals("3.11 mi", evaluateQuickUnitConversion("5 km to mi"))
        assertEquals("86 °F", evaluateQuickUnitConversion("30 c to f"))
        assertEquals("154.32 lb", evaluateQuickUnitConversion("70 kg in lb"))
        assertEquals("2048 MB", evaluateQuickUnitConversion("2 gb to mb"))
    }

    @Test
    fun `single unit shorthand defaults to common counterpart`() {
        assertEquals("3.11 mi", evaluateQuickUnitConversion("5km"))
        assertEquals("86 °F", evaluateQuickUnitConversion("30c"))
        assertEquals("154.32 lb", evaluateQuickUnitConversion("70 kg"))
        assertEquals("1.83 m", evaluateQuickUnitConversion("6 ft"))
        assertEquals("120 min", evaluateQuickUnitConversion("2 hr"))
    }

    @Test
    fun `percentage helpers evaluate accurately`() {
        assertEquals("90", evaluateQuickUnitConversion("20% of 450"))
        assertEquals("1700", evaluateQuickUnitConversion("15% off 2000"))
    }

    @Test
    fun `non matching text returns null`() {
        assertNull(evaluateQuickUnitConversion("whatsapp"))
        assertNull(evaluateQuickUnitConversion("hello world"))
        assertNull(evaluateQuickUnitConversion(""))
    }
}
