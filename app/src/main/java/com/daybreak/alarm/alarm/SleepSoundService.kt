package com.daybreak.alarm.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.daybreak.alarm.MainActivity
import com.daybreak.alarm.R
import com.daybreak.alarm.ui.formatClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class SleepSound(val title: String, val emoji: String) {
    RAIN("Rain", "🌧"),
    WAVES("Waves", "🌊"),
    FAN("Fan", "🌀"),
    WHITE("White", "☁"),
}

/** What is playing and when it stops (0 = no timer). */
data class SleepState(val sound: SleepSound, val endsAt: Long)

/**
 * Plays calm noise generated on the device (no audio files), with a sleep timer and a slow fade-out.
 * Stops by itself when an alarm starts ringing.
 */
class SleepSoundService : Service() {

    companion object {
        private const val ACTION_PLAY = "com.daybreak.alarm.sleep.PLAY"
        private const val ACTION_STOP = "com.daybreak.alarm.sleep.STOP"
        private const val EXTRA_SOUND = "sound"
        private const val EXTRA_MINUTES = "minutes"
        private const val CHANNEL = "sleep"
        private const val NOTIF_ID = 1004
        private const val RATE = 22_050
        private const val FADE_OUT_MS = 30_000L

        private val _state = MutableStateFlow<SleepState?>(null)
        val state: StateFlow<SleepState?> = _state

        /** [minutes] = 0 plays until stopped. */
        fun play(ctx: Context, sound: SleepSound, minutes: Int) {
            val i = Intent(ctx, SleepSoundService::class.java)
                .setAction(ACTION_PLAY)
                .putExtra(EXTRA_SOUND, sound.name)
                .putExtra(EXTRA_MINUTES, minutes)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            if (_state.value == null) return
            runCatching { ctx.startService(Intent(ctx, SleepSoundService::class.java).setAction(ACTION_STOP)) }
        }
    }

    @Volatile private var sound = SleepSound.RAIN
    @Volatile private var endsAt = 0L
    @Volatile private var running = false
    @Volatile private var gen = 0
    private var thread: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                sound = runCatching { SleepSound.valueOf(intent.getStringExtra(EXTRA_SOUND) ?: "") }
                    .getOrDefault(SleepSound.RAIN)
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 30)
                endsAt = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
                _state.value = SleepState(sound, endsAt)
                goForeground()
                if (!running) startEngine()
            }
            else -> shutdown()
        }
        return START_NOT_STICKY
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(CHANNEL, "Sleep sounds", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 8, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 9, Intent(this, SleepSoundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setColor(0xFFFFB347.toInt())
            .setContentTitle("${sound.emoji} ${sound.title}")
            .setContentText(if (endsAt > 0) "Stops at ${formatClock(this, endsAt)}" else "Playing")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun startEngine() {
        running = true
        val myGen = ++gen
        thread = Thread({ engine(myGen) }, "sleep-sound").apply { start() }
    }

    private fun engine(myGen: Int) {
        val minBuf = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuf * 4)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track.play()

        val buf = ShortArray(2048)
        val rnd = Random(System.nanoTime())
        var brown = 0f
        var low = 0f
        var low2 = 0f
        var drop = 0f
        var t = 0L // samples played
        var gain = 0f // smoothed, avoids clicks when switching sounds
        val startMs = System.currentTimeMillis()

        try {
            while (running && gen == myGen) {
                val now = System.currentTimeMillis()
                val end = endsAt
                if (end > 0 && now >= end) break
                // Fade in over 3 s, fade out over the last 30 s of the timer.
                var target = min(1f, (now - startMs) / 3_000f)
                if (end > 0 && end - now < FADE_OUT_MS) target *= (end - now).toFloat() / FADE_OUT_MS
                val s = sound
                for (i in buf.indices) {
                    gain += (target - gain) * 0.0005f
                    val white = rnd.nextFloat() * 2f - 1f
                    brown = (brown + white * 0.02f) * 0.998f
                    low += (white - low) * 0.12f
                    low2 += (low - low2) * 0.12f
                    val v = when (s) {
                        SleepSound.WHITE -> white * 0.22f
                        SleepSound.FAN -> low2 * 1.4f + brown * 1.6f
                        SleepSound.WAVES -> {
                            // a wave every ~9 seconds, swelling and pulling back
                            val phase = (t % (RATE * 9L)).toFloat() / (RATE * 9f)
                            val swell = sin(phase * PI).toFloat()
                            (brown * 2.2f + low * 0.35f) * (0.25f + 0.75f * swell * swell)
                        }
                        SleepSound.RAIN -> {
                            if (rnd.nextFloat() < 0.0009f) drop = 0.35f + rnd.nextFloat() * 0.4f
                            drop *= 0.992f
                            (white - low) * 0.18f + low * 0.25f + (white * drop * 0.5f)
                        }
                    }
                    buf[i] = ((v * gain).coerceIn(-1f, 1f) * 26_000f).toInt().toShort()
                    t++
                }
                track.write(buf, 0, buf.size)
            }
        } finally {
            runCatching { track.stop() }
            track.release()
        }
        // Timer finished on its own.
        if (running && gen == myGen) {
            running = false
            ContextCompat.getMainExecutor(this).execute { shutdown() }
        }
    }

    private fun shutdown() {
        running = false
        thread = null
        _state.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        _state.value = null
        super.onDestroy()
    }
}
