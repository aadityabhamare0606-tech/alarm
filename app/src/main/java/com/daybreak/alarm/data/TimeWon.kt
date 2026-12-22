package com.daybreak.alarm.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * "Time won": minutes you got back each morning compared with when you used to wake up.
 * Real numbers about your own mornings instead of generic motivation.
 */
object TimeWon {

    /** Minutes after midnight that a wake-up happened. */
    fun wokeMinute(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val t = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalTime()
        return t.hour * 60 + t.minute
    }

    /** Minutes won by waking at [wokeMin] instead of [baselineMin]. Never negative, capped at 4 h. */
    fun gained(wokeMin: Int, baselineMin: Int): Int =
        if (baselineMin < 0) 0 else (baselineMin - wokeMin).coerceIn(0, 240)

    fun total(records: List<WakeRecord>, baselineMin: Int, fromDay: Long = Long.MIN_VALUE): Int =
        records.filter { it.day >= fromDay }
            .groupBy { it.day }
            .values.sumOf { day -> day.maxOf { gained(wokeMinute(it.solvedAt), baselineMin) } }

    fun thisMonth(records: List<WakeRecord>, baselineMin: Int, today: LocalDate = LocalDate.now()): Int =
        total(records, baselineMin, today.withDayOfMonth(1).toEpochDay())

    /** "6h 10m", "45m". */
    fun format(min: Int): String = when {
        min >= 60 && min % 60 == 0 -> "${min / 60}h"
        min >= 60 -> "${min / 60}h ${min % 60}m"
        else -> "${min}m"
    }

    /** Turn minutes into something you can picture, based on your reason to wake up. */
    fun worth(min: Int, why: String): String? {
        if (min < 30) return null
        val w = why.lowercase()
        val (each, word) = when {
            "gym" in w || "workout" in w || "run" in w || "yoga" in w -> 45 to "workouts"
            "study" in w || "exam" in w || "read" in w || "learn" in w -> 60 to "study hours"
            "pray" in w || "puja" in w || "namaz" in w -> 20 to "prayers"
            "me time" in w || "calm" in w || "medit" in w -> 30 to "calm mornings"
            "work" in w || "office" in w -> 60 to "hours of work"
            else -> 60 to "extra hours"
        }
        val n = min / each
        return if (n >= 1) "= $n $word" else null
    }
}
