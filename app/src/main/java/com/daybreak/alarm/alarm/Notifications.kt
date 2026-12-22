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
    const val BACKUP_CHANNEL = "backup"
    const val BACKUP_ID = 1005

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
        // Used only if the ringing service can't start: the notification itself plays the alarm sound.
        val backup = NotificationChannel(BACKUP_CHANNEL, "Backup alarm", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Rings if the main alarm could not start"
            setSound(
                android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM),
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        nm.createNotificationChannels(listOf(ring, check, info, backup))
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
                        .build()

    @SuppressLint("MissingPermission")
    fun showWakeCheck(ctx: Context, alarmId: Int) {
        if (!canPost(ctx)) return
        val n = NotificationCompat.Builder(ctx, CHECK_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setColor(ACCENT)
            .setContentTitle("Still up?")
            .setContentText("Tap to confirm")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(95_000L)
            .setContentIntent(AlarmScheduler.confirmPi(ctx, alarmId))
            .addAction(0, "I'm up", AlarmScheduler.confirmPi(ctx, alarmId))
            .build()
        NotificationManagerCompat.from(ctx).notify(CHECK_ID, n)
    }

    @SuppressLint("MissingPermission")
    fun showBedtime(ctx: Context) {
        if (!canPost(ctx)) return
        val s = Graph.settings.settings.value
        val next = AlarmScheduler.nextWake(Graph.alarms.alarms.value.filter { !it.oneShot }) ?: return
        val n = NotificationCompat.Builder(ctx, INFO_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setColor(ACCENT)
            .setContentTitle("Bedtime soon")
            .setContentText("Alarm at ${formatClock(ctx, next.second)}")
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .build()
        NotificationManagerCompat.from(ctx).notify(INFO_ID, n)
    }

    @SuppressLint("MissingPermission")
    /** Loud notification that plays the alarm sound by itself and opens the alarm screen. */
    fun showBackupRing(ctx: Context, alarmId: Int) {
        if (!canPost(ctx)) return
        val label = Graph.alarms.get(alarmId)?.label?.ifBlank { null } ?: formatClock(ctx, System.currentTimeMillis())
        val open = PendingIntent.getActivity(
            ctx, 7_000 + alarmId,
            Intent(ctx, com.daybreak.alarm.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, BACKUP_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setColor(0xFFFFB347.toInt())
            .setContentTitle(label)
            .setContentText("Wake up")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(open, true)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        n.flags = n.flags or android.app.Notification.FLAG_INSISTENT // repeat sound until opened
        NotificationManagerCompat.from(ctx).notify(BACKUP_ID, n)
    }

    fun showMissed(ctx: Context, label: String) {
        if (!canPost(ctx)) return
        val n = NotificationCompat.Builder(ctx, INFO_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setColor(ACCENT)
            .setContentTitle("Missed alarm")
            .setContentText(label.ifBlank { "It stopped after 10 min" })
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
