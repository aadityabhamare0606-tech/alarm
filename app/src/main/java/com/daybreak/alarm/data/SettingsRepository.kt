package com.daybreak.alarm.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

val ALL_CATEGORIES: List<String> =
    listOf("general", "science", "geography", "history", "sports", "movies", "words", "food")

fun categoryLabel(c: String): String = when (c) {
    "general" -> "General"
    "science" -> "Science"
    "geography" -> "Geography"
    "history" -> "History"
    "sports" -> "Sports"
    "movies" -> "Movies & Music"
    "words" -> "Words"
    "food" -> "Food"
    "math" -> "Math"
    else -> c.replaceFirstChar { it.uppercase() }
}

data class Settings(
    val pauseUntil: Long = 0L,
    val categories: Set<String> = ALL_CATEGORIES.toSet(),
    val soundUri: String? = null,
    val gentleWake: Boolean = true,
    val motion: Boolean = true,
    val bedtimeNudge: Boolean = true,
    val sleepGoalMin: Int = 480,
    val wakeCheckMin: Int = 3,
    /** Epoch day of the last time the shared Daily Question was answered. */
    val dailyDoneDay: Long = -1L,
    /** The user's reason to get up, shown on the alarm screen. */
    val why: String = "",
    /** When you used to wake up before Daybreak, minutes after midnight (-1 = not set). */
    val baselineMin: Int = -1,
)

class SettingsRepository(context: Context) {

    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings

    private fun read(): Settings = Settings(
        pauseUntil = prefs.getLong("pauseUntil", 0L),
        categories = prefs.getStringSet("cats", null)?.toSet()?.ifEmpty { null }
            ?: ALL_CATEGORIES.toSet(),
        soundUri = prefs.getString("sound", null),
        gentleWake = prefs.getBoolean("gentle", true),
        motion = prefs.getBoolean("motion", true),
        bedtimeNudge = prefs.getBoolean("bedtime", true),
        sleepGoalMin = prefs.getInt("sleepGoal", 480),
        wakeCheckMin = prefs.getInt("checkMin", 3),
        dailyDoneDay = prefs.getLong("dailyDone", -1L),
        why = prefs.getString("why", "") ?: "",
        baselineMin = prefs.getInt("baseline", -1),
    )

    @Synchronized
    fun update(block: (Settings) -> Settings) {
        val n = block(_settings.value)
        prefs.edit()
            .putLong("pauseUntil", n.pauseUntil)
            .putStringSet("cats", HashSet(n.categories))
            .putString("sound", n.soundUri)
            .putBoolean("gentle", n.gentleWake)
            .putBoolean("motion", n.motion)
            .putBoolean("bedtime", n.bedtimeNudge)
            .putInt("sleepGoal", n.sleepGoalMin)
            .putInt("checkMin", n.wakeCheckMin)
            .putLong("dailyDone", n.dailyDoneDay)
            .putString("why", n.why)
            .putInt("baseline", n.baselineMin)
            .apply()
        _settings.value = n
    }
}
