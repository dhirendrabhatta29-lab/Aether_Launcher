package com.freelauncher.app.ui.util

import android.app.AlarmManager
import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dynamic Zone Priority Scoring (Optional #3 — At a Glance).
 * Scores candidate items and surfaces the single highest-priority live cue:
 * Alarm (within 8h) > Upcoming Event (within 24h) > Charging / Low Battery > Weather.
 */
object DynamicZoneEngine {

    enum class CueKind { ALARM, EVENT, BATTERY, WEATHER, NONE }

    data class DynamicCue(
        val kind: CueKind,
        val text: String,
        val score: Int
    )

    fun resolveTopCue(
        context: Context,
        batteryPercent: Int,
        isCharging: Boolean,
        weatherSummary: String?,
        upcomingEvents: List<BsCalendarEvent>
    ): DynamicCue {
        val candidates = mutableListOf<DynamicCue>()
        val now = System.currentTimeMillis()

        // 1. Next system alarm within 8 hours (score 95)
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            val nextAlarm = am?.nextAlarmClock
            if (nextAlarm != null) {
                val deltaMs = nextAlarm.triggerTime - now
                if (deltaMs in 1..(8 * 3_600_000L)) {
                    val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
                    candidates += DynamicCue(
                        kind = CueKind.ALARM,
                        text = "Alarm ${fmt.format(Date(nextAlarm.triggerTime))}",
                        score = 95
                    )
                }
            }
        } catch (_: Throwable) {}

        // 2. Next calendar event within 24 hours (score 80)
        val nextEv = upcomingEvents.firstOrNull { it.startMillis >= now - 15 * 60_000L && it.startMillis <= now + 24 * 3_600_000L }
        if (nextEv != null) {
            val minsAway = ((nextEv.startMillis - now) / 60_000L).coerceAtLeast(0L)
            val label = when {
                minsAway <= 5 -> "${nextEv.title} · Now"
                minsAway < 60 -> "${nextEv.title} · in ${minsAway}m"
                else -> "${nextEv.title} · in ${minsAway / 60}h"
            }
            candidates += DynamicCue(
                kind = CueKind.EVENT,
                text = label,
                score = if (minsAway <= 60) 88 else 75
            )
        }

        // 3. Battery charging or low (score 65 / 72)
        if (batteryPercent in 1..20 && !isCharging) {
            candidates += DynamicCue(
                kind = CueKind.BATTERY,
                text = "Low battery · $batteryPercent%",
                score = 72
            )
        } else if (isCharging) {
            candidates += DynamicCue(
                kind = CueKind.BATTERY,
                text = "Charging · $batteryPercent%",
                score = 62
            )
        }

        // 4. Weather fallback (score 40)
        if (!weatherSummary.isNullOrBlank()) {
            candidates += DynamicCue(
                kind = CueKind.WEATHER,
                text = weatherSummary,
                score = 40
            )
        }

        return candidates.maxByOrNull { it.score } ?: DynamicCue(CueKind.NONE, "", 0)
    }
}
