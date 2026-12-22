package com.daybreak.alarm

import android.app.Application
import com.daybreak.alarm.alarm.Notifications

class DaybreakApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        Notifications.createChannels(this)
    }
}
