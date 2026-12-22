package com.daybreak.alarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.daybreak.alarm.Graph

/**
 * Alarms are wiped on reboot, app update and clock changes. Put them all back.
 * Also runs on LOCKED_BOOT_COMPLETED, so alarms come back before the phone is unlocked.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Graph.plan.sync(Graph.alarms)
        Graph.alarms.rescheduleAll()
    }
}
