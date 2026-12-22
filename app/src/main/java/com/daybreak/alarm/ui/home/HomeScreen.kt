package com.daybreak.alarm.ui.home

import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.Graph
import com.daybreak.alarm.alarm.AlarmScheduler
import com.daybreak.alarm.data.Alarm
import com.daybreak.alarm.data.Mission
import com.daybreak.alarm.data.streakOf
import com.daybreak.alarm.ui.components.GlowSwitch
import com.daybreak.alarm.ui.components.LivingSky
import com.daybreak.alarm.ui.components.OrbitHero
import com.daybreak.alarm.ui.components.Pill
import com.daybreak.alarm.ui.components.SectionLabel
import com.daybreak.alarm.ui.components.bounceClick
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.components.hourOf
import com.daybreak.alarm.ui.components.rememberNow
import com.daybreak.alarm.ui.components.rememberTilt
import com.daybreak.alarm.ui.dateLine
import com.daybreak.alarm.ui.daysLabel
import com.daybreak.alarm.ui.formatClock
import com.daybreak.alarm.ui.formatDuration
import com.daybreak.alarm.ui.greeting
import com.daybreak.alarm.ui.settings.criticalIssueCount
import com.daybreak.alarm.ui.theme.ClockStyle
import com.daybreak.alarm.ui.theme.Palette
import com.daybreak.alarm.ui.timeParts
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Composable
fun HomeScreen(onEdit: (Alarm, Boolean) -> Unit, onOpenSettings: () -> Unit) {
    val ctx = LocalContext.current
    val alarms by Graph.alarms.alarms.collectAsState()
    val settings by Graph.settings.settings.collectAsState()
    val records by Graph.stats.records.collectAsState()
    val now by rememberNow(15_000L)
    val tilt by rememberTilt(settings.motion)

    val next = remember(alarms, now, settings.pauseUntil) { AlarmScheduler.nextOverall(alarms, now) }
    val streak = remember(records, now) { streakOf(records, LocalDate.now().toEpochDay()) }
    val issues = remember(now) { criticalIssueCount(ctx) }

    fun newAlarm(hour: Int = 7, minute: Int = 0, days: Set<Int> = setOf(1, 2, 3, 4, 5)) =
        Alarm(id = Graph.alarms.newId(), hour = hour, minute = minute, days = days)

    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), tilt = tilt)

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionLabel(dateLine())
                    Spacer(Modifier.height(2.dp))
                    Text(
                        greeting(hourOf(now).toInt()),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Palette.Text,
                    )
                }
                if (streak > 0) {
                    Row(
                        Modifier
                            .glass(RoundedCornerShape(20.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🔥", fontSize = 16.sp)
                        Spacer(Modifier.width(6.dp))
                        Text("$streak", color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }

            if (issues > 0) {
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Palette.Rose.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
                        .border(1.dp, Palette.Rose.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .bounceClick(onClick = onOpenSettings)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (issues == 1) "1 setting could stop your alarm from ringing."
                        else "$issues settings could stop your alarm from ringing.",
                        color = Palette.Text,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Fix", color = Palette.Rose, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            OrbitHero(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                nowMs = now,
                alarmMinutes = alarms.filter { it.enabled }.map { it.minuteOfDay },
                nextMinute = next?.first?.minuteOfDay,
                tilt = tilt,
            )

            NextAlarmBlock(next?.second, next?.first, now, settings.pauseUntil)

            Spacer(Modifier.height(24.dp))
            SleepNowCard(now) { t -> onEdit(newAlarm(t.hour, t.minute, emptySet()), true) }

            Spacer(Modifier.height(20.dp))
            SectionLabel("Power nap")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(10, 20, 30, 45).forEach { m ->
                    Pill("$m min", selected = false) {
                        val a = Graph.alarms.createNap(m)
                        Toast.makeText(
                            ctx,
                            "Nap alarm set for ${formatClock(ctx, LocalTime.of(a.hour, a.minute))}",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Your alarms", Modifier.weight(1f))
                if (alarms.isNotEmpty()) {
                    Text("${alarms.count { it.enabled }} on", color = Palette.TextFaint, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))

            if (alarms.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glass()
                        .bounceClick { onEdit(newAlarm(), true) }
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("No alarms yet", color = Palette.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tap here to plan tomorrow's sunrise. You'll stop it by answering one quick question.",
                        color = Palette.TextDim,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                alarms.forEach { a ->
                    AlarmCard(
                        alarm = a,
                        nextMs = AlarmScheduler.nextTrigger(a, now),
                        now = now,
                        onToggle = { on -> Graph.alarms.setEnabled(a, on) },
                        onClick = { onEdit(a, false) },
                        onSkip = {
                            if (a.skipUntil > now) {
                                Graph.alarms.upsert(a.copy(skipUntil = 0L))
                            } else {
                                AlarmScheduler.nextTrigger(a.copy(skipUntil = 0L), now)?.let { t ->
                                    Graph.alarms.upsert(a.copy(skipUntil = t))
                                }
                            }
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
            Spacer(Modifier.height(170.dp))
        }

        AddOrb(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 24.dp, bottom = 100.dp),
        ) { onEdit(newAlarm(), true) }
    }
}

@Composable
private fun NextAlarmBlock(nextMs: Long?, alarm: Alarm?, now: Long, pauseUntil: Long) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (nextMs != null && alarm != null) {
            val t = Instant.ofEpochMilli(nextMs).atZone(ZoneId.systemDefault()).toLocalTime()
            val (clock, ampm) = timeParts(ctx, t.hour, t.minute)
            SectionLabel("Next alarm")
            Row(verticalAlignment = Alignment.Bottom) {
                Text(clock, style = ClockStyle.copy(fontSize = 68.sp))
                if (ampm.isNotEmpty()) {
                    Text(
                        ampm,
                        color = Palette.TextDim,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(start = 6.dp, bottom = 14.dp),
                    )
                }
            }
            Text(
                "Rings in ${formatDuration(nextMs - now)}" +
                    if (alarm.mission == Mission.QUESTION) "  ·  1 question to stop it" else "",
                color = Palette.TextDim,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        } else {
            Text("No alarm set", color = Palette.Text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("Tap + to plan tomorrow's sunrise", color = Palette.TextDim, fontSize = 14.sp)
        }
        if (pauseUntil > now) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Repeating alarms paused until ${formatClock(ctx, pauseUntil)}, ${
                    Instant.ofEpochMilli(pauseUntil).atZone(ZoneId.systemDefault()).toLocalDate().dayOfWeek.name.lowercase()
                        .replaceFirstChar { it.uppercase() }
                }",
                color = Palette.Rose,
                fontSize = 13.sp,
            )
        }
    }
}

/** Suggests wake-up times at the end of full 90-minute sleep cycles (plus ~14 min to fall asleep). */
@Composable
private fun SleepNowCard(now: Long, onPick: (LocalTime) -> Unit) {
    val ctx = LocalContext.current
    val base = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalTime().plusMinutes(14)
    Column(
        Modifier
            .fillMaxWidth()
            .glass()
            .padding(20.dp),
    ) {
        Text("Going to sleep now?", color = Palette.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Wake at the end of a sleep cycle and you'll feel less groggy. Tap a time to set it.",
            color = Palette.TextDim,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(4, 5, 6).forEach { cycles ->
                val t = base.plusMinutes(cycles * 90L)
                val hours = cycles * 1.5
                Column(
                    Modifier
                        .weight(1f)
                        .background(Color.White.copy(alpha = if (cycles == 5) 0.16f else 0.07f), RoundedCornerShape(18.dp))
                        .border(
                            1.dp,
                            if (cycles == 5) Palette.Amber.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(18.dp),
                        )
                        .bounceClick { onPick(t) }
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(formatClock(ctx, t), color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        (if (hours % 1.0 == 0.0) "${hours.toInt()}h" else "${hours}h") + if (cycles == 5) " · best" else "",
                        color = if (cycles == 5) Palette.Amber else Palette.TextFaint,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: Alarm,
    nextMs: Long?,
    now: Long,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onSkip: () -> Unit,
) {
    val ctx = LocalContext.current
    val (clock, ampm) = timeParts(ctx, alarm.hour, alarm.minute)
    Column(
        Modifier
            .fillMaxWidth()
            .glass()
            .bounceClick(haptic = false, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .alpha(if (alarm.enabled) 1f else 0.45f),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(clock, style = ClockStyle.copy(fontSize = 46.sp, fontWeight = FontWeight.Light))
                if (ampm.isNotEmpty()) {
                    Text(
                        ampm,
                        color = Palette.TextDim,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(start = 6.dp, bottom = 9.dp),
                    )
                }
            }
            GlowSwitch(alarm.enabled, onToggle)
        }
        val subtitle = buildString {
            append(daysLabel(alarm.days))
            if (alarm.label.isNotBlank()) append("  ·  ").append(alarm.label)
        }
        Text(subtitle, color = Palette.TextDim, fontSize = 14.sp, modifier = Modifier.alpha(if (alarm.enabled) 1f else 0.6f))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MissionTag(alarm.mission)
            Spacer(Modifier.weight(1f))
            if (alarm.enabled && nextMs != null) {
                Text("in ${formatDuration(nextMs - now)}", color = Palette.Amber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (alarm.isRepeating && alarm.enabled) {
            Spacer(Modifier.height(10.dp))
            val skipping = alarm.skipUntil > now
            Text(
                if (skipping) "Next one skipped · Undo" else "Skip next ring",
                color = if (skipping) Palette.Sky else Palette.TextFaint,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.bounceClick(onClick = onSkip),
            )
        }
    }
}

@Composable
private fun MissionTag(mission: Mission) {
    val text = when (mission) {
        Mission.QUESTION -> "☀  Daily question"
        Mission.MATH -> "∑  Quick math"
        Mission.NONE -> "○  No mission"
    }
    Box(
        Modifier
            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(text, color = Palette.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** Glowing sun-button to add an alarm. */
@Composable
private fun AddOrb(modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .size(66.dp)
            .shadow(24.dp, CircleShape, ambientColor = Palette.Amber, spotColor = Palette.Amber)
            .background(Brush.radialGradient(listOf(Color(0xFFFFF4D6), Palette.Amber, Palette.Peach)), CircleShape)
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(24.dp)) {
            val c = Color(0xFF1A1206)
            val w = 3.dp.toPx()
            drawLine(c, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), w, StrokeCap.Round)
            drawLine(c, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), w, StrokeCap.Round)
        }
    }
}
