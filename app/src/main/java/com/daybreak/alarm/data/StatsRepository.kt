package com.daybreak.alarm.data

import android.content.Context
import com.daybreak.alarm.widget.NextAlarmWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.min

/** One successful wake-up. [day] is the local epoch day. */
data class WakeRecord(
    val day: Long,
    val alarmMinute: Int,
    val solvedAt: Long,
    val seconds: Int,
    val tries: Int,
    val snoozes: Int,
    val daily: Boolean,
    val score: Int,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("d", day); put("am", alarmMinute); put("at", solvedAt); put("s", seconds)
        put("t", tries); put("z", snoozes); put("dq", daily); put("sc", score)
    }

    companion object {
        fun fromJson(o: JSONObject) = WakeRecord(
            day = o.getLong("d"),
            alarmMinute = o.optInt("am"),
            solvedAt = o.optLong("at"),
            seconds = o.optInt("s"),
            tries = o.optInt("t", 1),
            snoozes = o.optInt("z"),
            daily = o.optBoolean("dq"),
            score = o.optInt("sc"),
        )
    }
}

/** 10..100. Fast, first try, no snoozes = high score. */
fun wakeScore(seconds: Int, tries: Int, snoozes: Int): Int =
    (100 - 12 * snoozes - 10 * (tries - 1) - min(30, seconds / 2)).coerceIn(10, 100)

/** Consecutive days with a wake-up, counting back from today (or yesterday if not yet today). */
fun streakOf(records: List<WakeRecord>, today: Long): Int {
    val days = records.map { it.day }.toHashSet()
    var d = if (today in days) today else today - 1
    var count = 0
    while (d in days) { count++; d-- }
    return count
}

fun bestStreakOf(records: List<WakeRecord>): Int {
    val days = records.map { it.day }.distinct().sorted()
    var best = 0
    var run = 0
    var prev = Long.MIN_VALUE
    for (d in days) {
        run = if (d == prev + 1) run + 1 else 1
        if (run > best) best = run
        prev = d
    }
    return best
}

class StatsRepository(private val context: Context) {

    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("stats", Context.MODE_PRIVATE)
    private val _records = MutableStateFlow(load())
    val records: StateFlow<List<WakeRecord>> = _records

    /** Days you ticked "done" for your reason to wake up. */
    private val _wins = MutableStateFlow(prefs.getStringSet("wins", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet())
    val wins: StateFlow<Set<Long>> = _wins

    @Synchronized
    fun toggleWin(day: Long) {
        val next = if (day in _wins.value) _wins.value - day else _wins.value + day
        prefs.edit().putStringSet("wins", next.map { it.toString() }.toSet()).apply()
        _wins.value = next
    }

    private fun load(): List<WakeRecord> {
        val raw = prefs.getString("records", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { WakeRecord.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun add(record: WakeRecord) {
        val list = (_records.value + record).takeLast(400)
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("records", arr.toString()).apply()
        _records.value = list
        NextAlarmWidget.updateAll(context)
    }
}
