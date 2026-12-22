package com.daybreak.alarm

import android.content.Context
import com.daybreak.alarm.data.AlarmRepository
import com.daybreak.alarm.data.QuestionBank
import com.daybreak.alarm.data.SettingsRepository
import com.daybreak.alarm.data.StatsRepository

/** Tiny service locator. Initialised in [DaybreakApp] before any receiver or activity runs. */
object Graph {
    lateinit var settings: SettingsRepository
        private set
    lateinit var alarms: AlarmRepository
        private set
    lateinit var stats: StatsRepository
        private set
    lateinit var questions: QuestionBank
        private set
    lateinit var plan: com.daybreak.alarm.data.PlanRepository
        private set

    /** False right after a reboot until the user enters their PIN. */
    fun isUnlocked(context: Context): Boolean =
        androidx.core.os.UserManagerCompat.isUserUnlocked(context)

    fun init(context: Context) {
        val app = context.applicationContext
        // Keep data in device-protected storage so alarms can ring after a restart, before the
        // phone is unlocked (Samsung's night-time auto restart, OTA updates). Move old data once.
        if (isUnlocked(app)) {
            val de = app.createDeviceProtectedStorageContext()
            listOf("alarms", "settings", "stats", "ring", "sleep", "plan", "ringlog", "setup").forEach { name ->
                runCatching { de.moveSharedPreferencesFrom(app, name) }
            }
        }
        settings = SettingsRepository(app)
        alarms = AlarmRepository(app)
        stats = StatsRepository(app)
        questions = QuestionBank(app)
        plan = com.daybreak.alarm.data.PlanRepository(app)
    }
}
