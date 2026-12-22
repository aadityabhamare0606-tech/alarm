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

    fun init(context: Context) {
        val app = context.applicationContext
        settings = SettingsRepository(app)
        alarms = AlarmRepository(app)
        stats = StatsRepository(app)
        questions = QuestionBank(app)
    }
}
