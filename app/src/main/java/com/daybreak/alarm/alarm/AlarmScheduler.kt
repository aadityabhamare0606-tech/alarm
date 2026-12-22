package com.daybreak.alarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.daybreak.alarm.Graph
import com.daybreak.alarm.MainActivity
import com.daybreak.alarm.data.Alarm
import java.time.Instant
import java.time.ZoneId

const val ACTION_FIRE = "com.daybreak.alarm.action.FIRE"
const val ACTION_CONFIRM_AWAKE = "com.daybreak.alarm.action.CONFIRM_AWAKE"
const val EXTRA_ID = "alarm_id"
const val EXTRA_KIND = "kind"

/** Why a broadcast fired. Also used to build unique PendingIntent request codes. */
object Kind {
    const val ALARM = 0
    const val SNOOZE = 1
    const val CHECK = 2
    const val RECHECK = 3
    const val TEST = 4
    const val BEDTIME = 5
    const val CONFIRM = 6
    /** Safety net: rings 3 minutes later if the real alarm never started. */
    const val BACKUP = 7
}

object AlarmScheduler {

    /** Next ring time in epoch millis, or null if the alarm never rings again. */
    fun nextTrigger(
        alarm: Alarm,
        fromMs: Long = System.currentTimeMillis(),
        pauseUntil: Long = Graph.settings.settings.value.pauseUntil,
    ): Long? {
        if (!alarm.enabled) return null
        val zone = ZoneId.systemDefault()
        if (!alarm.isRepeating && alarm.date > 0L) {
            val ms = java.time.LocalDate.ofEpochDay(alarm.date).atTime(alarm.hour, alarm.minute)
                .atZone(zone).toInstant().toEpochMilli()
            return if (ms > fromMs && ms > alarm.skipUntil) ms else null
        }
        val startDate = Instant.ofEpochMilli(fromMs).atZone(zone).toLocalDate()
        for (i in 0..370) {
            val dt = startDate.plusDays(i.toLong()).atTime(alarm.hour, alarm.minute).atZone(zone)
            val ms = dt.toInstant().toEpochMilli()
            if (ms <= fromMs) continue
            if (alarm.isRepeating && dt.dayOfWeek.value !in alarm.days) continue
            if (ms <= alarm.skipUntil) continue
            if (alarm.isRepeating && ms < pauseUntil) continue
            return ms
        }
        return null
    }

    fun nextOverall(alarms: List<Alarm>, fromMs: Long = System.currentTimeMillis()): Pair<Alarm, Long>? =
        alarms.filter { it.enabled }
            .mapNotNull { a -> nextTrigger(a, fromMs)?.let { a to it } }
            .minByOrNull { it.second }

    /** Next wake-up alarm, ignoring reminders. */
    fun nextWake(alarms: List<Alarm>, fromMs: Long = System.currentTimeMillis()): Pair<Alarm, Long>? =
        nextOverall(alarms.filter { !it.reminder }, fromMs)

    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager(ctx).canScheduleExactAlarms()

    /** Schedule the next regular occurrence. [fromMs] lets the receiver skip the one that just fired. */
    fun schedule(ctx: Context, alarm: Alarm, fromMs: Long = System.currentTimeMillis()) {
        cancel(ctx, alarm.id)
        val at = nextTrigger(alarm, fromMs) ?: return
        setClock(ctx, at, firePi(ctx, alarm.id, Kind.ALARM))
    }

    /** Arm the safety net for an alarm that is firing right now. */
    fun scheduleBackup(ctx: Context, id: Int) =
        setClock(ctx, System.currentTimeMillis() + 3 * 60_000L, firePi(ctx, id, Kind.BACKUP))

    fun cancelBackup(ctx: Context, id: Int) = manager(ctx).cancel(firePi(ctx, id, Kind.BACKUP))

    fun cancel(ctx: Context, id: Int) {
        val m = manager(ctx)
        m.cancel(firePi(ctx, id, Kind.ALARM))
        m.cancel(firePi(ctx, id, Kind.SNOOZE))
        m.cancel(firePi(ctx, id, Kind.TEST))
    }

    fun scheduleSnooze(ctx: Context, id: Int, minutes: Int) =
        setClock(ctx, System.currentTimeMillis() + minutes * 60_000L, firePi(ctx, id, Kind.SNOOZE))

    fun scheduleTest(ctx: Context, id: Int, seconds: Int) =
        setClock(ctx, System.currentTimeMillis() + seconds * 1_000L, firePi(ctx, id, Kind.TEST))

    /** "Still awake?" check a few minutes after the alarm was dismissed. */
    fun scheduleWakeCheck(ctx: Context, id: Int, minutes: Int) =
        setExact(ctx, System.currentTimeMillis() + minutes * 60_000L, firePi(ctx, id, Kind.CHECK))

    /** Same as [scheduleWakeCheck] but in seconds, used by test alarms so you can see it quickly. */
    fun scheduleWakeCheckSeconds(ctx: Context, id: Int, seconds: Int) =
        setExact(ctx, System.currentTimeMillis() + seconds * 1_000L, firePi(ctx, id, Kind.CHECK))

    /** Rings again if the wake check isn't confirmed in 90 seconds. */
    fun scheduleRecheck(ctx: Context, id: Int) =
        setExact(ctx, System.currentTimeMillis() + 90_000L, firePi(ctx, id, Kind.RECHECK))

    fun cancelRecheck(ctx: Context, id: Int) {
        manager(ctx).cancel(firePi(ctx, id, Kind.RECHECK))
        manager(ctx).cancel(firePi(ctx, id, Kind.CHECK))
    }

    /** Gentle reminder to go to bed so you get your sleep goal before the next alarm. */
    fun scheduleBedtime(ctx: Context) {
        val m = manager(ctx)
        val pi = firePi(ctx, 0, Kind.BEDTIME)
        m.cancel(pi)
        val s = Graph.settings.settings.value
        if (!s.bedtimeNudge) return
        val now = System.currentTimeMillis()
        val next = nextWake(Graph.alarms.alarms.value.filter { !it.oneShot }, now) ?: return
        val at = next.second - s.sleepGoalMin * 60_000L - 30 * 60_000L
        if (at <= now + 60_000L) return
        m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun confirmPi(ctx: Context, id: Int): PendingIntent = PendingIntent.getBroadcast(
        ctx,
        Kind.CONFIRM * 100_000 + id,
        Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_CONFIRM_AWAKE).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun manager(ctx: Context): AlarmManager =
        ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun firePi(ctx: Context, id: Int, kind: Int): PendingIntent = PendingIntent.getBroadcast(
        ctx,
        kind * 100_000 + id,
        Intent(ctx, AlarmReceiver::class.java)
            .setAction(ACTION_FIRE)
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_KIND, kind),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun showPi(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx,
        0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** setAlarmClock = highest reliability, survives Doze, shows the alarm icon in the status bar. */
    private fun setClock(ctx: Context, at: Long, pi: PendingIntent) {
        val m = manager(ctx)
        try {
            if (canExact(ctx)) {
                m.setAlarmClock(AlarmManager.AlarmClockInfo(at, showPi(ctx)), pi)
            } else {
                m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun setExact(ctx: Context, at: Long, pi: PendingIntent) {
        val m = manager(ctx)
        try {
            if (canExact(ctx)) {
                m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}
