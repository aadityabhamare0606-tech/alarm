package com.daybreak.alarm.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.ceil

/**
 * 21-day Early Riser plan: moves one alarm a little earlier every 3 days,
 * from the time you wake up now to your goal, so it never feels like a shock.
 */
data class RiserPlan(
    val alarmId: Int,
    val startMin: Int,   // minutes after midnight you wake up today
    val goalMin: Int,    // minutes after midnight you want to wake up
    val startDay: Long,  // epoch day the plan began
) {
    /** 7 steps, one every 3 days, so the plan always takes 21 days. */
    private val stepMin: Int get() = ceil((startMin - goalMin) / STEPS.toDouble()).toInt().coerceAtLeast(1)

    fun dayNumber(today: Long): Int = (today - startDay + 1).toInt().coerceIn(1, DAYS)
    fun isDone(today: Long): Boolean = today - startDay + 1 > DAYS
    fun progress(today: Long): Float = ((today - startDay).toFloat() / DAYS).coerceIn(0f, 1f)

    /** Wake-up minute for a given day of the plan. */
    fun targetMin(day: Long): Int {
        val step = ((day - startDay) / EVERY_DAYS).toInt().coerceAtLeast(0) + 1
        return (startMin - step * stepMin).coerceAtLeast(goalMin)
    }

    fun targetTime(day: Long): LocalTime = LocalTime.of(targetMin(day) / 60, targetMin(day) % 60)

    companion object {
        const val DAYS = 21
        const val STEPS = 7
        const val EVERY_DAYS = 3
    }
}

class PlanRepository(context: Context) {
    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("plan", Context.MODE_PRIVATE)
    private val _plan = MutableStateFlow(read())
    val plan: StateFlow<RiserPlan?> = _plan

    private fun read(): RiserPlan? {
        if (!prefs.contains("alarm")) return null
        return RiserPlan(
            alarmId = prefs.getInt("alarm", 0),
            startMin = prefs.getInt("start", 480),
            goalMin = prefs.getInt("goal", 390),
            startDay = prefs.getLong("day", LocalDate.now().toEpochDay()),
        )
    }

    fun save(p: RiserPlan?) {
        if (p == null) {
            prefs.edit().clear().apply()
        } else {
            prefs.edit()
                .putInt("alarm", p.alarmId)
                .putInt("start", p.startMin)
                .putInt("goal", p.goalMin)
                .putLong("day", p.startDay)
                .apply()
        }
        _plan.value = p
    }

    /** Move the plan's alarm to the right time for its next ring. Safe to call any time. */
    fun sync(alarms: AlarmRepository) {
        val p = _plan.value ?: return
        val alarm = alarms.get(p.alarmId)
        if (alarm == null) { save(null); return } // alarm deleted: plan ends
        val now = LocalTime.now()
        val today = LocalDate.now().toEpochDay()
        val todayT = p.targetTime(today)
        val day = if (now.isBefore(todayT)) today else today + 1
        val t = p.targetTime(day)
        if (alarm.hour != t.hour || alarm.minute != t.minute) {
            alarms.upsert(alarm.copy(hour = t.hour, minute = t.minute))
        }
    }
}
