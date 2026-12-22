package com.daybreak.alarm.alarm

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.daybreak.alarm.Graph
import com.daybreak.alarm.ui.ring.RingActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.min

/** Snapshot of the alarm that is ringing right now, observed by [RingActivity]. */
data class RingInfo(val alarmId: Int, val kind: Int, val startedAt: Long, val snoozesUsed: Int)

/**
 * Foreground service that owns the ringing: sound (with a gentle ramp and an escalation
 * ladder), vibration, wake lock and the full-screen notification.
 */
class AlarmService : Service() {

    companion object {
        const val ACTION_RING = "com.daybreak.alarm.action.RING"
        const val ACTION_STOP = "com.daybreak.alarm.action.STOP"
        const val ACTION_SNOOZE = "com.daybreak.alarm.action.SNOOZE"
        const val ACTION_QUIET = "com.daybreak.alarm.action.QUIET"

        private const val RING_TIMEOUT_MS = 10 * 60_000L
        private const val ESCALATE_AFTER_MS = 150_000L
        private const val QUIET_MS = 20_000L

        private val _ringing = MutableStateFlow<RingInfo?>(null)
        val ringing: StateFlow<RingInfo?> = _ringing

        fun start(ctx: Context, id: Int, kind: Int) {
            val i = Intent(ctx, AlarmService::class.java)
                .setAction(ACTION_RING)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_KIND, kind)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun send(ctx: Context, action: String) {
            runCatching { ctx.startService(Intent(ctx, AlarmService::class.java).setAction(action)) }
        }

        fun snoozesUsed(ctx: Context, id: Int): Int =
            ctx.createDeviceProtectedStorageContext().getSharedPreferences("ring", Context.MODE_PRIVATE).getInt("snz_$id", 0)

        private fun setSnoozes(ctx: Context, id: Int, value: Int) {
            ctx.createDeviceProtectedStorageContext().getSharedPreferences("ring", Context.MODE_PRIVATE).edit().putInt("snz_$id", value).apply()
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var currentId = -1
    private var currentKind = Kind.ALARM
    private var startedAt = 0L
    private var quietUntil = 0L
    private var escalated = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RING -> startRinging(
                intent.getIntExtra(EXTRA_ID, -1),
                intent.getIntExtra(EXTRA_KIND, Kind.ALARM),
            )
            ACTION_STOP -> finishRing(dismissed = true)
            ACTION_SNOOZE -> snooze()
            ACTION_QUIET -> quietUntil = System.currentTimeMillis() + QUIET_MS
            else -> if (_ringing.value == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startRinging(id: Int, kind: Int) {
        val alarm = Graph.alarms.get(id)
        val open = PendingIntent.getActivity(
            this,
            id,
            Intent(this, RingActivity::class.java)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_KIND, kind)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = alarm?.label?.ifBlank { null }
            ?: com.daybreak.alarm.ui.formatClock(this, System.currentTimeMillis())
        val text = when {
            alarm?.reminder == true -> "Reminder"
            kind == Kind.RECHECK -> "Still asleep?"
            alarm?.mission == com.daybreak.alarm.data.Mission.NONE -> "Tap to stop"
            else -> "Tap to wake up"
        }
        val notification = Notifications.ring(this, title, text, open)

        // Must be called right away for every startForegroundService().
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(Notifications.RING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
        } else {
            startForeground(Notifications.RING_ID, notification)
        }

        if (alarm == null) {
            stopSelfClean()
            return
        }

        stopOutputs()
        SleepSoundService.stop(this) // never keep rain playing over an alarm
        currentId = id
        currentKind = kind
        RingLog.markRang(this, id)
        AlarmScheduler.cancelBackup(this, id)
        startedAt = System.currentTimeMillis()
        quietUntil = 0L
        escalated = false

        acquireWakeLock()
        ensureAlarmVolumeNotMuted()
        playSound(primaryUri())
        if (alarm.vibrate) startVibration()

        _ringing.value = RingInfo(id, kind, startedAt, snoozesUsed(this, id))
        handler.post(tick)

        // On an unlocked phone the full-screen intent shows as a heads-up; also try to open directly.
        runCatching {
            startActivity(
                Intent(this, RingActivity::class.java)
                    .putExtra(EXTRA_ID, id)
                    .putExtra(EXTRA_KIND, kind)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    /** Volume ramp, "quiet while you think", escalation ladder and timeout. */
    private val tick = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            val elapsed = now - startedAt
            val gentle = Graph.settings.settings.value.gentleWake
            var volume = if (gentle) min(1f, 0.12f + elapsed / 45_000f) else 1f
            if (now < quietUntil) volume = 0.10f
            runCatching { player?.setVolume(volume, volume) }

            if (!escalated && elapsed > ESCALATE_AFTER_MS) {
                // Habituation breaker: switch to a different sound if still ringing.
                escalated = true
                playSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
            }
            if (elapsed > RING_TIMEOUT_MS) {
                Notifications.showMissed(this@AlarmService, Graph.alarms.get(currentId)?.label ?: "")
                finishRing(dismissed = false)
                return
            }
            handler.postDelayed(this, 500L)
        }
    }

    private fun snooze() {
        val id = currentId
        val alarm = Graph.alarms.get(id)
        stopOutputs()
        _ringing.value = null
        if (alarm != null) {
            setSnoozes(this, id, snoozesUsed(this, id) + 1)
            AlarmScheduler.scheduleSnooze(this, id, alarm.snoozeMinutes)
        }
        stopSelfClean()
    }

    private fun finishRing(dismissed: Boolean) {
        val id = currentId
        val kind = currentKind
        stopOutputs()
        _ringing.value = null
        runCatching { Graph.plan.sync(Graph.alarms) } // Early Riser: move to tomorrow's time
        if (id != -1) {
            setSnoozes(this, id, 0)
            val alarm = Graph.alarms.get(id)
            if (dismissed && alarm != null) {
                if (alarm.oneShot || (alarm.reminder && !alarm.isRepeating)) {
                    Graph.alarms.delete(alarm.id)
                } else if (alarm.reminder) {
                    Unit
                } else if (alarm.wakeCheck) {
                    when (kind) {
                        // Test alarms check after 30 seconds so you can try the feature right away.
                        Kind.TEST -> AlarmScheduler.scheduleWakeCheckSeconds(this, id, 30)
                        // You were re-woken and solved again: you're up, no endless loop.
                        Kind.RECHECK -> Unit
                        else -> AlarmScheduler.scheduleWakeCheck(this, id, Graph.settings.settings.value.wakeCheckMin)
                    }
                }
            }
        }
        currentId = -1
        stopSelfClean()
    }

    private fun primaryUri(): Uri {
        val custom = Graph.settings.settings.value.soundUri
        return custom?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    }

    private fun playSound(uri: Uri?) {
        stopPlayer()
        val candidates = listOfNotNull(
            uri,
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
        ).distinct()
        for (u in candidates) {
            val mp = MediaPlayer()
            try {
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                mp.setDataSource(this, u)
                mp.isLooping = true
                mp.prepare()
                mp.setVolume(0.12f, 0.12f)
                mp.start()
                player = mp
                return
            } catch (e: Exception) {
                mp.release()
            }
        }
    }

    /** "Never silent": if the alarm stream is at 0, raise it to half. */
    private fun ensureAlarmVolumeNotMuted() {
        runCatching {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (am.getStreamVolume(AudioManager.STREAM_ALARM) == 0) {
                val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                am.setStreamVolume(AudioManager.STREAM_ALARM, (max / 2).coerceAtLeast(1), 0)
            }
        }
    }

    private fun startVibration() {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = v
        val effect = VibrationEffect.createWaveform(longArrayOf(0L, 700L, 500L), 0)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(
                    effect,
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
                )
            }
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Daybreak:ring").apply {
            setReferenceCounted(false)
            acquire(RING_TIMEOUT_MS + 60_000L)
        }
    }

    private fun stopPlayer() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
    }

    private fun stopOutputs() {
        handler.removeCallbacks(tick)
        stopPlayer()
        vibrator?.cancel()
        vibrator = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun stopSelfClean() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopOutputs()
        _ringing.value = null
        super.onDestroy()
    }
}
