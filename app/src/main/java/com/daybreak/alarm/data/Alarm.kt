package com.daybreak.alarm.data

import org.json.JSONArray
import org.json.JSONObject

/** What the user must do to stop the alarm. */
enum class Mission { QUESTION, MATH, NONE }

/**
 * One alarm. [days] uses ISO day numbers: 1 = Monday ... 7 = Sunday. Empty = rings once.
 * [skipUntil]: any occurrence at or before this time is skipped ("Skip next").
 * [oneShot]: naps and tests, removed after they ring.
 * [note]: one line shown on the Good morning screen, cleared once seen.
 * [reminder]: a loud named reminder instead of a wake-up alarm.
 * [date]: epoch day for a one-time reminder (0 = next time the clock reaches hour:minute).
 */
data class Alarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val days: Set<Int> = emptySet(),
    val label: String = "",
    val enabled: Boolean = true,
    val mission: Mission = Mission.QUESTION,
    val difficulty: Int = 1,
    val snoozeLimit: Int = 1,
    val snoozeMinutes: Int = 5,
    val wakeCheck: Boolean = true,
    val vibrate: Boolean = true,
    val skipUntil: Long = 0L,
    val oneShot: Boolean = false,
    val note: String = "",
    val reminder: Boolean = false,
    val date: Long = 0L,
) {
    val isRepeating: Boolean get() = days.isNotEmpty()
    val minuteOfDay: Int get() = hour * 60 + minute

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("h", hour)
        put("m", minute)
        put("days", JSONArray(days.toList()))
        put("label", label)
        put("on", enabled)
        put("mission", mission.name)
        put("diff", difficulty)
        put("snz", snoozeLimit)
        put("snzMin", snoozeMinutes)
        put("check", wakeCheck)
        put("vib", vibrate)
        put("skip", skipUntil)
        put("shot", oneShot)
        put("note", note)
        put("rem", reminder)
        put("date", date)
    }

    companion object {
        fun fromJson(o: JSONObject): Alarm {
            val arr = o.optJSONArray("days")
            val days = mutableSetOf<Int>()
            if (arr != null) for (i in 0 until arr.length()) days.add(arr.getInt(i))
            return Alarm(
                id = o.getInt("id"),
                hour = o.getInt("h"),
                minute = o.getInt("m"),
                days = days,
                label = o.optString("label", ""),
                enabled = o.optBoolean("on", true),
                mission = runCatching { Mission.valueOf(o.optString("mission", "QUESTION")) }
                    .getOrDefault(Mission.QUESTION),
                difficulty = o.optInt("diff", 1),
                snoozeLimit = o.optInt("snz", 1),
                snoozeMinutes = o.optInt("snzMin", 5),
                wakeCheck = o.optBoolean("check", true),
                vibrate = o.optBoolean("vib", true),
                skipUntil = o.optLong("skip", 0L),
                oneShot = o.optBoolean("shot", false),
                note = o.optString("note", ""),
                reminder = o.optBoolean("rem", false),
                date = o.optLong("date", 0L),
            )
        }
    }
}
