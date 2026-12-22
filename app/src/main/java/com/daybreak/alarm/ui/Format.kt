package com.daybreak.alarm.ui

import android.content.Context
import android.text.format.DateFormat
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun is24h(ctx: Context): Boolean = DateFormat.is24HourFormat(ctx)

/** ("6:30", "AM") or ("06:30", "") depending on the phone's 12/24h setting. */
fun timeParts(ctx: Context, hour: Int, minute: Int): Pair<String, String> {
    return if (is24h(ctx)) {
        String.format(Locale.US, "%02d:%02d", hour, minute) to ""
    } else {
        val h12 = if (hour % 12 == 0) 12 else hour % 12
        String.format(Locale.US, "%d:%02d", h12, minute) to (if (hour < 12) "AM" else "PM")
    }
}

fun formatClock(ctx: Context, epochMs: Long): String {
    val t = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalTime()
    val (a, b) = timeParts(ctx, t.hour, t.minute)
    return if (b.isEmpty()) a else "$a $b"
}

fun formatClock(ctx: Context, time: LocalTime): String {
    val (a, b) = timeParts(ctx, time.hour, time.minute)
    return if (b.isEmpty()) a else "$a $b"
}

/** "7h 12m", "45m", "under a minute". */
fun formatDuration(ms: Long): String {
    if (ms < 60_000L) return "under a minute"
    val totalMin = ms / 60_000L
    val d = totalMin / (60 * 24)
    val h = (totalMin / 60) % 24
    val m = totalMin % 60
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m}m"
        else -> "${m}m"
    }
}

private val SHORT_DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
val DAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

fun daysLabel(days: Set<Int>): String = when {
    days.isEmpty() -> "Once"
    days.size == 7 -> "Every day"
    days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
    days == setOf(6, 7) -> "Weekends"
    else -> days.sorted().joinToString(" ") { SHORT_DAYS[it - 1] }
}

fun greeting(hour: Int): String = when (hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Good night"
}

fun dateLine(): String =
    java.time.LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
