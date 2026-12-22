package com.daybreak.alarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.daybreak.alarm.Graph

class AlarmReceiver : BroadcastReceiver() {

    /** Start the ringing service; if the phone blocks it, ring through a loud notification instead. */
    private fun startOrFallback(context: Context, id: Int, kind: Int) {
        val ok = runCatching { AlarmService.start(context, id, kind) }.isSuccess
        if (!ok) Notifications.showBackupRing(context, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, -1)
        when (intent.action) {
            ACTION_CONFIRM_AWAKE -> {
                AlarmScheduler.cancelRecheck(context, id)
                NotificationManagerCompat.from(context).cancel(Notifications.CHECK_ID)
            }

            ACTION_FIRE -> when (val kind = intent.getIntExtra(EXTRA_KIND, Kind.ALARM)) {
                Kind.BEDTIME -> Notifications.showBedtime(context)

                Kind.CHECK -> {
                    Notifications.showWakeCheck(context, id)
                    AlarmScheduler.scheduleRecheck(context, id)
                }

                Kind.BACKUP -> {
                    // Only ring if the real alarm never managed to start.
                    if (RingLog.rang(context, id) < RingLog.fired(context, id)) {
                        startOrFallback(context, id, Kind.BACKUP)
                    }
                }

                else -> {
                    val alarm = Graph.alarms.get(id) ?: return
                    if (kind == Kind.ALARM) {
                        if (alarm.isRepeating) {
                            // Queue tomorrow's (or the next matching day's) ring right away.
                            val cleaned = if (alarm.skipUntil != 0L && alarm.skipUntil < System.currentTimeMillis()) {
                                alarm.copy(skipUntil = 0L).also { Graph.alarms.saveOnly(it) }
                            } else alarm
                            AlarmScheduler.schedule(context, cleaned, System.currentTimeMillis() + 60_000L)
                        } else if (!alarm.oneShot) {
                            Graph.alarms.saveOnly(alarm.copy(enabled = false))
                        }
                        AlarmScheduler.scheduleBedtime(context)
                    }
                    if (kind == Kind.RECHECK) {
                        NotificationManagerCompat.from(context).cancel(Notifications.CHECK_ID)
                    }
                    if (kind == Kind.ALARM || kind == Kind.SNOOZE) {
                        RingLog.markFired(context, id)
                        AlarmScheduler.scheduleBackup(context, id)
                    }
                    startOrFallback(context, id, kind)
                }
            }
        }
    }
}
