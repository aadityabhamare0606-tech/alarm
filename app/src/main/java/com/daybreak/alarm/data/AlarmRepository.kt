package com.daybreak.alarm.data

import android.content.Context
import com.daybreak.alarm.alarm.AlarmScheduler
import com.daybreak.alarm.widget.NextAlarmWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import java.time.LocalDateTime

/** Stores alarms as JSON in SharedPreferences and keeps the system schedule in sync. */
class AlarmRepository(private val context: Context) {

    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("alarms", Context.MODE_PRIVATE)
    private val _alarms = MutableStateFlow(load())
    val alarms: StateFlow<List<Alarm>> = _alarms

    private fun load(): List<Alarm> {
        val raw = prefs.getString("list", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { Alarm.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList()).sortedBy { it.minuteOfDay }
    }

    private fun persist(list: List<Alarm>) {
        val sorted = list.sortedBy { it.minuteOfDay }
        val arr = JSONArray()
        sorted.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("list", arr.toString()).apply()
        _alarms.value = sorted
        NextAlarmWidget.updateAll(context)
    }

    fun get(id: Int): Alarm? = _alarms.value.firstOrNull { it.id == id }

    fun newId(): Int = (_alarms.value.maxOfOrNull { it.id } ?: 0) + 1

    /** Save and (re)schedule. */
    @Synchronized
    fun upsert(alarm: Alarm) {
        persist(_alarms.value.filterNot { it.id == alarm.id } + alarm)
        AlarmScheduler.schedule(context, alarm)
        AlarmScheduler.scheduleBedtime(context)
    }

    /** Save without touching the system schedule (used while an alarm is firing). */
    @Synchronized
    fun saveOnly(alarm: Alarm) {
        persist(_alarms.value.filterNot { it.id == alarm.id } + alarm)
    }

    @Synchronized
    fun delete(id: Int) {
        AlarmScheduler.cancel(context, id)
        persist(_alarms.value.filterNot { it.id == id })
        AlarmScheduler.scheduleBedtime(context)
    }

    fun setEnabled(alarm: Alarm, enabled: Boolean) =
        upsert(alarm.copy(enabled = enabled, skipUntil = 0L))

    fun rescheduleAll() {
        _alarms.value.forEach { AlarmScheduler.schedule(context, it) }
        AlarmScheduler.scheduleBedtime(context)
        NextAlarmWidget.updateAll(context)
    }

    /** One-tap power nap: a one-shot alarm with no mission. Returns the alarm. */
    fun createNap(minutes: Int): Alarm {
        val t = LocalDateTime.now().plusMinutes(minutes.toLong())
        val alarm = Alarm(
            id = newId(),
            hour = t.hour,
            minute = t.minute,
            label = "Power nap · $minutes min",
            mission = Mission.NONE,
            snoozeLimit = 0,
            wakeCheck = false,
            oneShot = true,
        )
        upsert(alarm)
        return alarm
    }
}
