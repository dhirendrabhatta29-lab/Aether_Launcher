package com.freelauncher.app

import com.freelauncher.app.ui.util.BikramSambatCalendar
import com.freelauncher.app.ui.util.BsDate
import org.junit.Assert.assertEquals
import org.junit.Test

class BikramSambatCalendarTest {

    @Test
    fun `round trip adToBs and bsToAd is exact across years`() {
        val anchorBs = BikramSambatCalendar.adToBs(1943, 4, 14)
        assertEquals(BsDate(2000, 1, 1), anchorBs)
        assertEquals(Triple(1943, 4, 14), BikramSambatCalendar.bsToAd(2000, 1, 1))

        val adDates = listOf(
            Triple(2024, 4, 13),
            Triple(2025, 1, 1),
            Triple(2026, 11, 27),
            Triple(2030, 6, 15)
        )
        for ((y, m, d) in adDates) {
            val bs = BikramSambatCalendar.adToBs(y, m, d)
            val backAd = BikramSambatCalendar.bsToAd(bs.year, bs.month, bs.day)
            assertEquals("Round trip failed for $y-$m-$d", Triple(y, m, d), backAd)
        }
    }

    @Test
    fun `2083 BS dates match official Nepal Panchanga calendar`() {
        assertEquals(BsDate(2083, 1, 1), BikramSambatCalendar.adToBs(2026, 4, 14))
        assertEquals(BsDate(2083, 8, 12), BikramSambatCalendar.adToBs(2026, 11, 28))
        assertEquals(Triple(2026, 11, 28), BikramSambatCalendar.bsToAd(2083, 8, 12))
        assertEquals(BsDate(2084, 1, 1), BikramSambatCalendar.adToBs(2027, 4, 14))
        assertEquals(31, BikramSambatCalendar.daysInBsMonth(2083, 6)) // Ashwin
        assertEquals(29, BikramSambatCalendar.daysInBsMonth(2083, 8)) // Mangsir
        assertEquals(365, BikramSambatCalendar.daysInBsYear(2083))
        assertEquals(31 + 31 + 32 + 31 + 31 + 31 + 30 + 12, BikramSambatCalendar.dayOfYearBs(BsDate(2083, 8, 12)))
    }
}
