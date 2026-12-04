package com.freelauncher.app.ui.util

import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

enum class ClockScriptMode(val id: String, val label: String) {
    ENGLISH("english", "English (12:30)"),
    DEVANAGARI("devanagari", "देवनागरी (१२:३०)");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: ENGLISH
    }
}

enum class DateCalendarMode(val id: String, val label: String) {
    ENGLISH_AD("english_ad", "English (Fri, Dec 4)"),
    DEVANAGARI_AD("devanagari_ad", "देवनागरी - इ.सं. (शुक्रबार, डिसेम्बर ४)"),
    DEVANAGARI_BS("devanagari_bs", "देवनागरी - वि.सं. (शुक्रबार, १८ मंसिर २०८३)");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: ENGLISH_AD
    }
}

object DevanagariDateTimeFormatter {

    private val devanagariDigits = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')

    private val nepaliWeekdays = arrayOf(
        "सोमबार", "मंगलबार", "बुधबार", "बिहीबार", "शुक्रबार", "शनिबार", "आइतबार"
    )

    private val adMonthsDevanagari = arrayOf(
        "जनवरी", "फेब्रुअरी", "मार्च", "अप्रिल", "मे", "जुन",
        "जुलाई", "अगस्ट", "सेप्टेम्बर", "अक्टोबर", "नोभेम्बर", "डिसेम्बर"
    )

    private val bsMonthsDevanagari = arrayOf(
        "वैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज",
        "कार्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत"
    )

    // Verified BS anchor: 1 Baishakh 2082 BS = 14 April 2025 AD
    private val bsAnchorAd = LocalDate.of(2025, 4, 14)
    private const val BS_ANCHOR_YEAR = 2082

    private val bsMonthDays = mapOf(
        2082 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2083 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2084 to intArrayOf(31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 30, 30),
        2085 to intArrayOf(31, 32, 31, 32, 30, 31, 30, 30, 29, 30, 30, 30),
        2086 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30)
    )

    fun toDevanagariDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            append(if (ch in '0'..'9') devanagariDigits[ch - '0'] else ch)
        }
    }

    fun formatTime(
        time: LocalTime,
        is24Hour: Boolean,
        scriptMode: ClockScriptMode,
        includePeriodLabel: Boolean = false
    ): String {
        val hour = if (is24Hour) {
            time.hour
        } else {
            val h = time.hour % 12
            if (h == 0) 12 else h
        }
        val raw = if (is24Hour) {
            "%02d:%02d".format(hour, time.minute)
        } else {
            "%d:%02d".format(hour, time.minute)
        }

        val period = if (!is24Hour && includePeriodLabel) {
            when (scriptMode) {
                ClockScriptMode.ENGLISH -> if (time.hour < 12) " AM" else " PM"
                ClockScriptMode.DEVANAGARI -> when (time.hour) {
                    in 4..11 -> " बिहान"
                    in 12..16 -> " दिउँसो"
                    in 17..19 -> " साँझ"
                    else -> " राति"
                }
            }
        } else ""

        return when (scriptMode) {
            ClockScriptMode.ENGLISH -> "$raw$period"
            ClockScriptMode.DEVANAGARI -> "${toDevanagariDigits(raw)}$period"
        }
    }

    fun formatDayDate(
        date: LocalDate,
        mode: DateCalendarMode,
        showYear: Boolean = false
    ): String {
        val weekdayNp = nepaliWeekdays[date.dayOfWeek.value - 1]
        return when (mode) {
            DateCalendarMode.ENGLISH_AD -> {
                val pattern = if (showYear) "EEE, MMM d, yyyy" else "EEE, MMM d"
                date.format(java.time.format.DateTimeFormatter.ofPattern(pattern))
            }
            DateCalendarMode.DEVANAGARI_AD -> {
                val month = adMonthsDevanagari[date.monthValue - 1]
                val day = toDevanagariDigits(date.dayOfMonth.toString())
                if (showYear) {
                    val year = toDevanagariDigits(date.year.toString())
                    "$weekdayNp, $day $month $year"
                } else {
                    "$weekdayNp, $month $day"
                }
            }
            DateCalendarMode.DEVANAGARI_BS -> {
                val bs = adToBs(date)
                if (bs != null) {
                    val (bsYear, bsMonth, bsDay) = bs
                    val monthName = bsMonthsDevanagari[bsMonth - 1]
                    val dayStr = toDevanagariDigits(bsDay.toString())
                    if (showYear) {
                        "$weekdayNp, $dayStr $monthName ${toDevanagariDigits(bsYear.toString())}"
                    } else {
                        "$weekdayNp, $dayStr $monthName"
                    }
                } else {
                    formatDayDate(date, DateCalendarMode.DEVANAGARI_AD, showYear)
                }
            }
        }
    }

    private fun adToBs(adDate: LocalDate): Triple<Int, Int, Int>? {
        var remaining = ChronoUnit.DAYS.between(bsAnchorAd, adDate).toInt()
        if (remaining < 0) return null

        var year = BS_ANCHOR_YEAR
        while (true) {
            val months = bsMonthDays[year] ?: return null
            for (m in months.indices) {
                if (remaining < months[m]) {
                    return Triple(year, m + 1, remaining + 1)
                }
                remaining -= months[m]
            }
            year++
        }
    }
}
