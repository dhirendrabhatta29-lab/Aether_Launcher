package com.freelauncher.app.ui.util

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.TimeZone

data class BsDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..32
) {
    val monthName: String
        get() = BikramSambatCalendar.MONTH_NAMES.getOrElse(month - 1) { "Baisakh" }

    val shortMonthName: String
        get() = monthName.take(3)

    override fun toString(): String = "$year $monthName $day"
}

data class BsCalendarEvent(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val bsDate: BsDate
)

/**
 * Bidirectional Bikram Sambat (BS) <-> Gregorian (AD) converter and device CalendarContract sync.
 * Lookup table covers 2000 BS through 2099 BS anchored at 2000-01-01 BS == 1943-04-14 AD.
 */
object BikramSambatCalendar {

    val MONTH_NAMES = listOf(
        "Baisakh", "Jestha", "Ashadh", "Shrawan",
        "Bhadra", "Ashwin", "Kartik", "Mangsir",
        "Poush", "Magh", "Falgun", "Chaitra"
    )

    val DEVANAGARI_MONTH_NAMES = listOf(
        "वैशाख", "जेठ", "असार", "साउन",
        "भदौ", "असोज", "कात्तिक", "मंसिर",
        "पुष", "माघ", "फागुन", "चैत"
    )

    val DEVANAGARI_WEEKDAYS = listOf("आइ", "सोम", "मंग", "बुध", "बिहि", "शुक्र", "शनि")

    fun toDevanagariDigits(input: String): String {
        val dev = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') sb.append(dev[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    // Month lengths for BS years 2000..2099
    private val BS_MONTH_DAYS: Map<Int, IntArray> = mapOf(
        2000 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2001 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2002 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2003 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2004 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2005 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2006 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2007 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2008 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        2009 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2010 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2011 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2012 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2013 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2014 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2015 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2016 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2017 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2018 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2019 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2020 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2021 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2022 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2023 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2024 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2025 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2026 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2027 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2028 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2029 to intArrayOf(31, 31, 32, 31, 32, 30, 30, 29, 30, 29, 30, 30),
        2030 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2031 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2032 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2033 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2034 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2035 to intArrayOf(30, 32, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        2036 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2037 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2038 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2039 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2040 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2041 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2042 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2043 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2044 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2045 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2046 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2047 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2048 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2049 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2050 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2051 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2052 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2053 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2054 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2055 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2056 to intArrayOf(31, 31, 32, 31, 32, 30, 30, 29, 30, 29, 30, 30),
        2057 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2058 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2059 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2060 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2061 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2062 to intArrayOf(30, 32, 31, 32, 31, 31, 29, 30, 29, 30, 29, 31),
        2063 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2064 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2065 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2066 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        2067 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2068 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2069 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2070 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2071 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2072 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2073 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2074 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2075 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2076 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2077 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2078 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2079 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2080 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2081 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2082 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2083 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2084 to intArrayOf(31, 32, 31, 32, 30, 31, 30, 29, 30, 29, 30, 31),
        2085 to intArrayOf(31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 29, 31),
        2086 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2087 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2088 to intArrayOf(30, 31, 32, 32, 30, 31, 30, 29, 30, 29, 30, 30),
        2089 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2090 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2091 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2092 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2093 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2094 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2095 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2096 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2097 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2098 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2099 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31)
    )

    private const val DAY_MS = 86_400_000L

    private fun utcDayNumber(year: Int, month1to12: Int, day: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1to12 - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
        return cal.timeInMillis / DAY_MS
    }

    private val ANCHOR_AD_DAYS = utcDayNumber(1943, 4, 14) // 2000-01-01 BS

    fun daysInBsMonth(bsYear: Int, bsMonth: Int): Int {
        val row = BS_MONTH_DAYS[bsYear] ?: BS_MONTH_DAYS[2083]!!
        return row[(bsMonth - 1).coerceIn(0, 11)]
    }

    fun daysInBsYear(bsYear: Int): Int {
        val row = BS_MONTH_DAYS[bsYear] ?: BS_MONTH_DAYS[2083]!!
        return row.sum()
    }

    fun dayOfYearBs(bsDate: BsDate): Int {
        val row = BS_MONTH_DAYS[bsDate.year] ?: BS_MONTH_DAYS[2083]!!
        var sum = 0
        for (mIdx in 0 until (bsDate.month - 1).coerceIn(0, 11)) {
            sum += row[mIdx]
        }
        return sum + bsDate.day.coerceIn(1, row[(bsDate.month - 1).coerceIn(0, 11)])
    }

    fun adToBs(adYear: Int, adMonth1to12: Int, adDay: Int): BsDate {
        val targetDays = utcDayNumber(adYear, adMonth1to12, adDay)
        var offset = (targetDays - ANCHOR_AD_DAYS).toInt()
        if (offset < 0) return BsDate(2000, 1, 1)

        for (yr in 2000..2099) {
            val row = BS_MONTH_DAYS[yr] ?: break
            val yrDays = row.sum()
            if (offset < yrDays) {
                for (mIdx in 0..11) {
                    val mDays = row[mIdx]
                    if (offset < mDays) {
                        return BsDate(yr, mIdx + 1, offset + 1)
                    }
                    offset -= mDays
                }
            }
            offset -= yrDays
        }
        return BsDate(2099, 12, 30)
    }

    fun bsToAd(bsYear: Int, bsMonth1to12: Int, bsDay: Int): Triple<Int, Int, Int> {
        val y = bsYear.coerceIn(2000, 2099)
        val m = bsMonth1to12.coerceIn(1, 12)
        val d = bsDay.coerceIn(1, daysInBsMonth(y, m))

        var totalDays = 0L
        for (yr in 2000 until y) {
            totalDays += (BS_MONTH_DAYS[yr] ?: BS_MONTH_DAYS[2083]!!).sum()
        }
        val row = BS_MONTH_DAYS[y] ?: BS_MONTH_DAYS[2083]!!
        for (mIdx in 0 until (m - 1)) {
            totalDays += row[mIdx]
        }
        totalDays += (d - 1)

        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = (ANCHOR_AD_DAYS + totalDays) * DAY_MS
        }
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun todayBs(): BsDate {
        val now = Calendar.getInstance()
        return adToBs(
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun bsToLocalEpochMillis(bsDate: BsDate, hour: Int = 9, minute: Int = 0): Long {
        val (adY, adM, adD) = bsToAd(bsDate.year, bsDate.month, bsDate.day)
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, adY)
            set(Calendar.MONTH, adM - 1)
            set(Calendar.DAY_OF_MONTH, adD)
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun firstDayOfWeekForBsMonth(bsYear: Int, bsMonth: Int): Int {
        val (adY, adM, adD) = bsToAd(bsYear, bsMonth, 1)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, adY)
            set(Calendar.MONTH, adM - 1)
            set(Calendar.DAY_OF_MONTH, adD)
        }
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0..6
    }

    fun queryEventsForBsMonth(context: Context, bsYear: Int, bsMonth: Int): Map<Int, List<BsCalendarEvent>> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return emptyMap()
        }
        val monthDays = daysInBsMonth(bsYear, bsMonth)
        val startMs = bsToLocalEpochMillis(BsDate(bsYear, bsMonth, 1), 0, 0)
        val endMs = bsToLocalEpochMillis(BsDate(bsYear, bsMonth, monthDays), 23, 59) + 60_000L

        val result = mutableMapOf<Int, MutableList<BsCalendarEvent>>()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(startMs.toString())
            .appendPath(endMs.toString())
            .build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )
        try {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val localCal = Calendar.getInstance()
                val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                val idxId = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val idxEnd = cursor.getColumnIndex(CalendarContract.Instances.END)
                val idxAllDay = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                while (cursor.moveToNext()) {
                    val title = if (idxTitle >= 0) cursor.getString(idxTitle) ?: "" else ""
                    if (title.isBlank()) continue
                    val begin = if (idxBegin >= 0) cursor.getLong(idxBegin) else 0L
                    val end = if (idxEnd >= 0) cursor.getLong(idxEnd) else begin + 3600_000L
                    val allDay = if (idxAllDay >= 0) cursor.getInt(idxAllDay) == 1 else false
                    val cal = if (allDay) utcCal else localCal
                    cal.timeInMillis = begin
                    val bs = adToBs(
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH) + 1,
                        cal.get(Calendar.DAY_OF_MONTH)
                    )
                    if (bs.year == bsYear && bs.month == bsMonth) {
                        val event = BsCalendarEvent(
                            id = if (idxId >= 0) cursor.getLong(idxId) else begin,
                            title = title,
                            startMillis = begin,
                            endMillis = end,
                            allDay = allDay,
                            bsDate = bs
                        )
                        result.getOrPut(bs.day) { mutableListOf() }.add(event)
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return result
    }

    /**
     * Queries upcoming device calendar events starting from [fromMillis] across [daysAhead]
     * converted to Bikram Sambat dates so the widget always surfaces the next scheduled event(s).
     */
    fun queryUpcomingEvents(
        context: Context,
        fromMillis: Long = System.currentTimeMillis(),
        daysAhead: Int = 90,
        limit: Int = 3
    ): List<BsCalendarEvent> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val startCal = Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = startCal.timeInMillis
        val endMs = startMs + daysAhead.toLong() * DAY_MS

        val result = mutableListOf<BsCalendarEvent>()
        val seenKeys = mutableSetOf<String>()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(startMs.toString())
            .appendPath(endMs.toString())
            .build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )
        try {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val localCal = Calendar.getInstance()
                val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                val idxId = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val idxEnd = cursor.getColumnIndex(CalendarContract.Instances.END)
                val idxAllDay = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                while (cursor.moveToNext() && result.size < limit) {
                    val title = if (idxTitle >= 0) cursor.getString(idxTitle) ?: "" else ""
                    if (title.isBlank()) continue
                    val begin = if (idxBegin >= 0) cursor.getLong(idxBegin) else 0L
                    val end = if (idxEnd >= 0) cursor.getLong(idxEnd) else begin + 3600_000L
                    val allDay = if (idxAllDay >= 0) cursor.getInt(idxAllDay) == 1 else false
                    if (!allDay && end < fromMillis) continue
                    val cal = if (allDay) utcCal else localCal
                    cal.timeInMillis = begin
                    val bs = adToBs(
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH) + 1,
                        cal.get(Calendar.DAY_OF_MONTH)
                    )
                    val evId = if (idxId >= 0) cursor.getLong(idxId) else begin
                    if (seenKeys.add("${evId}_$begin")) {
                        result.add(
                            BsCalendarEvent(
                                id = evId,
                                title = title,
                                startMillis = begin,
                                endMillis = end,
                                allDay = allDay,
                                bsDate = bs
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return result
    }

    /**
     * Converts [bsDate] into AD epoch millis and inserts directly into the primary writable device
     * calendar if WRITE_CALENDAR is granted; otherwise opens the device calendar event editor
     * pre-populated with the exact converted AD timestamp.
     * Returns true if inserted directly into CalendarProvider, false if handed off to Intent.
     */
    fun insertEventFromBsDate(
        context: Context,
        bsDate: BsDate,
        title: String,
        hour: Int = 9,
        minute: Int = 0,
        description: String = ""
    ): Boolean {
        val startMs = bsToLocalEpochMillis(bsDate, hour, minute)
        val endMs = startMs + 60L * 60L * 1000L
        val fullDescription = buildString {
            if (description.isNotBlank()) append(description).append("\n")
            append("BS Date: ${bsDate.year} ${bsDate.monthName} ${bsDate.day}")
        }

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED) {
            try {
                var calId: Long? = null
                context.contentResolver.query(
                    CalendarContract.Calendars.CONTENT_URI,
                    arrayOf(
                        CalendarContract.Calendars._ID,
                        CalendarContract.Calendars.IS_PRIMARY,
                        CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL
                    ),
                    "${CalendarContract.Calendars.VISIBLE} = 1",
                    null,
                    null
                )?.use { cursor ->
                    var firstWritable: Long? = null
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(0)
                        val primary = cursor.getInt(1) == 1
                        val level = cursor.getInt(2)
                        if (level >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) {
                            if (firstWritable == null) firstWritable = id
                            if (primary) {
                                calId = id
                                break
                            }
                        }
                    }
                    if (calId == null) calId = firstWritable
                }

                if (calId != null) {
                    val values = ContentValues().apply {
                        put(CalendarContract.Events.DTSTART, startMs)
                        put(CalendarContract.Events.DTEND, endMs)
                        put(CalendarContract.Events.TITLE, title.trim())
                        put(CalendarContract.Events.DESCRIPTION, fullDescription)
                        put(CalendarContract.Events.CALENDAR_ID, calId)
                        put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
                    }
                    val inserted = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                    if (inserted != null) return true
                }
            } catch (_: Throwable) {}
        }

        try {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, title.trim())
                putExtra(CalendarContract.Events.DESCRIPTION, fullDescription)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {}
        return false
    }
}
