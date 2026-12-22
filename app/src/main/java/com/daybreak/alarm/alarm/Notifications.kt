package com.daybreak.alarm.alarm

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.daybreak.alarm.Graph
import com.daybreak.alarm.MainActivity
import com.daybreak.alarm.R
import com.daybreak.alarm.ui.formatClock

object Notifications {
    const val RING_CHANNEL = "ring"
    const val CHECK_CHANNEL = "wake_check"
    const val INFO_CHANNEL = "info"

    const val RING_ID = 1001
    const val CHECK_ID = 1002
    const val INFO_ID = 1003

    private const val ACCENT = 0xFFFFB347.toInt()

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val ring = NotificationChannel(RING_CHANNEL, "Ringing alarms", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Shows the alarm screen when an alarm rings"
            setSound(null, null) // the service plays the sound itself
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val check = NotificationChannel(CHECK_CHANNEL, "Wake check", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Makes sure you didn't fall back asleep"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val info = NotificationChannel(INFO_CHANNEL, "Bedtime & reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Bedtime nudges and missed alarms"
        }
        nm.createNotificationChannels(listOf(ring, check, info))
    }

    fun canPost(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun ring(ctx: Context, title: String, text: String, open: PendingIntent): Notification =
        NotificationCompat.Builder(ctx, RING_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setColor(ACCENT)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(open, true)
            .setContentIntent(open)
            .addAction(0, "Open", open)
            .build()

    @SuppressLint("MissingPermission")
    fun showWakeCheck(ctx: Context, alarmId: Int) {
        if (!canPost(ctx)) return
        val n = NotificationCompat.Builder(ctx, CHECK_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setColor(ACCENT)
            .setContentTitle("Still awake?")
            .setContentText("Tap \"I'm up\" within 90 seconds or the alarm rings again.")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(95_000L)
            .setContentIntent(AlarmScheduler.confirmPi(ctx, alarmId))
            .addAction(0, "I'm up ✓", AlarmScheduler.confirmPi(ctx, alarmId))
            .build()
        NotificationManagerCompat.from(ctx).notify(CHECK_ID, n)
    }

    @SuppressLint("MissingPermission")
    fun showBedtime(ctx: Context) {
        if (!canPost(ctx)) return
        val s = Graph.settings.settings.value
        val next = AlarmScheduler.nextOverall(Graph.alarms.alarms.value.filter { !it.oneShot }) ?: return
        val hours = s.sleepGoalMin / 60f
        val hoursText = if (s.sleepGoalMin % 60 == 0) "${s.sleepGoalMin / 60}h" else "%.1fh".format(hours)
        val n = NotificationCompat.Builder(ctx, INFO_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setColor(ACCENT)
            .setContentTitle("Wind down in 30 minutes")
            .setContentText("Sleep by then to get $hoursText before your ${formatClock(ctx, next.second)} alarm.")
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .build()
        NotificationManagerCompat.from(ctx).notify(INFO_ID, n)
    }

    @SuppressLint("MissingPermission")
    fun showMissed(ctx: Context, label: String) {
        if (!canPost(ctx)) return
        val n = NotificationCompat.Builder(ctx, INFO_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setColor(ACCENT)
            .setContentTitle("Missed alarm")
            .setContentText(label.ifBlank { "Your alarm rang for 10 minutes and stopped." })
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .build()
        NotificationManagerCompat.from(ctx).notify(INFO_ID, n)
    }

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx,
        7,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
