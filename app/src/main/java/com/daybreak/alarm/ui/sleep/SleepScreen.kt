package com.daybreak.alarm.ui.sleep

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

import android.content.Context
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.Graph
import com.daybreak.alarm.alarm.AlarmScheduler
import com.daybreak.alarm.alarm.SleepSound
import com.daybreak.alarm.alarm.SleepSoundService
import com.daybreak.alarm.ui.components.Glyph
import com.daybreak.alarm.ui.components.GlyphIcon
import com.daybreak.alarm.ui.components.IconCircle
import com.daybreak.alarm.ui.components.LivingSky
import com.daybreak.alarm.ui.components.Pill
import com.daybreak.alarm.ui.components.bounceClick
import com.daybreak.alarm.ui.components.rememberNow
import com.daybreak.alarm.ui.formatClock
import com.daybreak.alarm.ui.theme.Palette
import java.util.Locale

private val TIMERS = listOf(15 to "15m", 30 to "30m", 60 to "1h", 0 to "∞")

@Composable
fun SleepScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.createDeviceProtectedStorageContext().getSharedPreferences("sleep", Context.MODE_PRIVATE) }
    val playing by SleepSoundService.state.collectAsState()
    val alarms by Graph.alarms.alarms.collectAsState()
    val now by rememberNow(1_000L)

    var sound by remember {
        mutableStateOf(runCatching { SleepSound.valueOf(prefs.getString("sound", "") ?: "") }.getOrDefault(SleepSound.RAIN))
    }
    var minutes by remember { mutableIntStateOf(prefs.getInt("minutes", 30)) }
    val isPlaying = playing != null

    fun start(s: SleepSound = sound, m: Int = minutes) {
        prefs.edit().putString("sound", s.name).putInt("minutes", m).apply()
        SleepSoundService.play(ctx, s, m)
    }

    val glow = rememberInfiniteTransition(label = "breathe")
    val breathe by glow.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breatheScale",
    )

    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), hourOverride = 23.5f, dim = 0.2f)
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) { IconCircle(Glyph.BACK, onClick = onBack) }

            Spacer(Modifier.weight(1f))

            // Big play / stop button
            Box(
                Modifier
                    .size(190.dp)
                    .scale(if (isPlaying) breathe else 1f)
                    .shadow(if (isPlaying) 40.dp else 0.dp, CircleShape, ambientColor = Palette.Sky, spotColor = Palette.Sky)
                    .background(
                        Brush.radialGradient(
                            if (isPlaying) listOf(Color(0xFFE8ECFF), Color(0xFF9FB0FF), Color(0xFF5A63C8))
                            else listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.06f)),
                        ),
                        CircleShape,
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    .bounceClick { if (isPlaying) SleepSoundService.stop(ctx) else start() }
                    .semantics { contentDescription = if (isPlaying) "Stop" else "Play" },
                contentAlignment = Alignment.Center,
            ) {
                GlyphIcon(
                    if (isPlaying) Glyph.STOP else Glyph.PLAY,
                    Modifier.size(44.dp),
                    color = if (isPlaying) Color(0xFF1B1E4A) else Palette.Text,
                )
            }

            Spacer(Modifier.height(22.dp))
            val p = playing
            Text(
                when {
                    p == null -> "Tap to play"
                    p.endsAt > 0 -> {
                        val left = ((p.endsAt - now) / 1000L).coerceAtLeast(0L)
                        String.format(Locale.US, "%d:%02d", left / 60, left % 60)
                    }
                    else -> "Playing"
                },
                color = Palette.Text,
                fontSize = 22.sp,
                fontWeight = FontWeight.Light,
            )
            AlarmScheduler.nextWake(alarms, now)?.let { (_, at) ->
                Text("Alarm ${formatClock(ctx, at)}", color = Palette.TextDim, fontSize = 14.sp)
            }

            Spacer(Modifier.weight(1f))

            // Sounds
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SleepSound.entries.forEach { s ->
                    val selected = s == (playing?.sound ?: sound)
                    Column(
                        Modifier
                            .weight(1f)
                            .background(Color.White.copy(alpha = if (selected) 0.16f else 0.05f), RoundedCornerShape(22.dp))
                            .border(1.dp, if (selected) Palette.Sky else Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                            .bounceClick {
                                sound = s
                                if (isPlaying) start(s) else prefs.edit().putString("sound", s.name).apply()
                            }
                            .padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(s.emoji, fontSize = 26.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(s.title, color = if (selected) Palette.Text else Palette.TextDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Timer
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TIMERS.forEach { (m, label) ->
                    Pill(label, minutes == m, Modifier.weight(1f)) {
                        minutes = m
                        if (isPlaying) start(m = m) else prefs.edit().putInt("minutes", m).apply()
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
