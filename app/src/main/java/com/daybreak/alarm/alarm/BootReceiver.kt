package com.daybreak.alarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.daybreak.alarm.Graph

/** Alarms are wiped on reboot, app update and clock changes. Put them all back. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Graph.alarms.rescheduleAll()
    }
}
