package com.daybreak.alarm.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.Graph
import com.daybreak.alarm.alarm.AlarmScheduler
import com.daybreak.alarm.data.Alarm
import com.daybreak.alarm.data.streakOf
import com.daybreak.alarm.ui.components.Glyph
import com.daybreak.alarm.ui.components.GlyphIcon
import com.daybreak.alarm.ui.components.GlowSwitch
import com.daybreak.alarm.ui.components.IconCircle
import com.daybreak.alarm.ui.components.LivingSky
import com.daybreak.alarm.ui.components.bounceClick
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.components.rememberNow
import com.daybreak.alarm.ui.components.rememberTilt
import com.daybreak.alarm.ui.daysLabel
import com.daybreak.alarm.ui.formatDuration
import com.daybreak.alarm.ui.settings.criticalIssueCount
import com.daybreak.alarm.ui.theme.ClockStyle
import com.daybreak.alarm.ui.theme.Palette
import com.daybreak.alarm.ui.timeParts
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HomeScreen(onEdit: (Alarm, Boolean) -> Unit, onOpenSettings: () -> Unit, onOpenStreak: () -> Unit) {
    val ctx = LocalContext.current
    val alarms by Graph.alarms.alarms.collectAsState()
    val settings by Graph.settings.settings.collectAsState()
    val records by Graph.stats.records.collectAsState()
    val now by rememberNow(15_000L)
    val tilt by rememberTilt(settings.motion)

    val next = remember(alarms, now, settings.pauseUntil) { AlarmScheduler.nextOverall(alarms, now) }
    val streak = remember(records, now) { streakOf(records, LocalDate.now().toEpochDay()) }
    val issues = remember(now) { criticalIssueCount(ctx) }
    val paused = settings.pauseUntil > now

    fun newAlarm() = Alarm(id = Graph.alarms.newId(), hour = 7, minute = 0, days = setOf(1, 2, 3, 4, 5))

    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), tilt = tilt)

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            // Top bar: streak · warning · settings
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (streak > 0) {
                    Chip("🔥 $streak", Palette.Text, onClick = onOpenStreak)
                }
                Spacer(Modifier.weight(1f))
                if (issues > 0) {
                    Chip("⚠ Fix", Palette.Rose, onClick = onOpenSettings)
                    Spacer(Modifier.width(10.dp))
                }
                IconCircle(Glyph.SETTINGS, onClick = onOpenSettings)
            }

            // Big next alarm
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 56.dp, bottom = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (next != null) {
                    val t = Instant.ofEpochMilli(next.second).atZone(ZoneId.systemDefault()).toLocalTime()
                    val (clock, ampm) = timeParts(ctx, t.hour, t.minute)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(clock, style = ClockStyle.copy(fontSize = 88.sp))
                        if (ampm.isNotEmpty()) {
                            Text(ampm, color = Palette.TextDim, fontSize = 20.sp, modifier = Modifier.padding(start = 6.dp, bottom = 20.dp))
                        }
                    }
                    Text("in ${formatDuration(next.second - now)}", color = Palette.TextDim, fontSize = 16.sp)
                } else {
                    Text("No alarm", color = Palette.Text, fontSize = 34.sp, fontWeight = FontWeight.Light)
                }
                if (paused) {
                    Spacer(Modifier.height(8.dp))
                    Text("Paused", color = Palette.Rose, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            alarms.forEach { a ->
                AlarmRow(a, onToggle = { on -> Graph.alarms.setEnabled(a, on) }, onClick = { onEdit(a, false) })
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(140.dp))
        }

        AddButton(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        ) { onEdit(newAlarm(), true) }
    }
}

@Composable
private fun Chip(text: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .height(46.dp)
            .glass(RoundedCornerShape(23.dp))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AlarmRow(alarm: Alarm, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val (clock, ampm) = timeParts(ctx, alarm.hour, alarm.minute)
    Row(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(26.dp))
            .bounceClick(haptic = false, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).alpha(if (alarm.enabled) 1f else 0.4f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(clock, style = ClockStyle.copy(fontSize = 40.sp, fontWeight = FontWeight.Light))
                if (ampm.isNotEmpty()) {
                    Text(ampm, color = Palette.TextDim, fontSize = 14.sp, modifier = Modifier.padding(start = 5.dp, bottom = 8.dp))
                }
            }
            Text(
                alarm.label.ifBlank { daysLabel(alarm.days) },
                color = Palette.TextDim,
                fontSize = 14.sp,
            )
        }
        GlowSwitch(alarm.enabled, onToggle)
    }
}

/** Big glowing round + button. */
@Composable
private fun AddButton(modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .size(72.dp)
            .shadow(24.dp, CircleShape, ambientColor = Palette.Amber, spotColor = Palette.Amber)
            .background(Brush.radialGradient(listOf(Color(0xFFFFF4D6), Palette.Amber, Palette.Peach)), CircleShape)
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(Glyph.PLUS, Modifier.size(26.dp), color = Color(0xFF1A1206))
    }
}
