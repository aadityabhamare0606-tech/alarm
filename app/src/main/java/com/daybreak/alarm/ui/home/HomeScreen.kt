package com.daybreak.alarm.ui.home

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.rotate
import com.daybreak.alarm.alarm.SleepSoundService
import com.daybreak.alarm.ui.components.SectionLabel
import com.daybreak.alarm.ui.edit.newReminder
import com.daybreak.alarm.ui.formatClock
import java.time.format.DateTimeFormatter
import java.util.Locale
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
fun HomeScreen(
    onEdit: (Alarm, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStreak: () -> Unit,
    onOpenSleep: () -> Unit,
    onFix: () -> Unit,
    onOpenPlan: () -> Unit,
) {
    val ctx = LocalContext.current
    val alarms by Graph.alarms.alarms.collectAsState()
    val settings by Graph.settings.settings.collectAsState()
    val records by Graph.stats.records.collectAsState()
    val now by rememberNow(15_000L)
    val tilt by rememberTilt(settings.motion)
    val sleeping by SleepSoundService.state.collectAsState()
    val plan by Graph.plan.plan.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }

    val next = remember(alarms, now, settings.pauseUntil) { AlarmScheduler.nextWake(alarms, now) }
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
                    Chip("⚠ Fix", Palette.Rose, onClick = onFix)
                    Spacer(Modifier.width(10.dp))
                }
                IconCircle(Glyph.MOON, active = sleeping != null, onClick = onOpenSleep)
                Spacer(Modifier.width(10.dp))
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

            TodayCard(settings.why, records)
            PlanCard(plan, onOpenPlan)
            Spacer(Modifier.height(12.dp))

            alarms.filter { !it.reminder }.forEach { a ->
                AlarmRow(a, onToggle = { on -> Graph.alarms.setEnabled(a, on) }, onClick = { onEdit(a, false) })
                Spacer(Modifier.height(12.dp))
            }

            val reminders = alarms.filter { it.reminder }
                .sortedBy { AlarmScheduler.nextTrigger(it, now) ?: Long.MAX_VALUE }
            if (reminders.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SectionLabel("Reminders")
                Spacer(Modifier.height(12.dp))
                reminders.forEach { r ->
                    ReminderRow(r, now, onToggle = { on -> Graph.alarms.setEnabled(r, on) }, onClick = { onEdit(r, false) })
                    Spacer(Modifier.height(10.dp))
                }
            }
            Spacer(Modifier.height(140.dp))
        }

        // + menu: dim the screen and offer Alarm or Reminder
        AnimatedVisibility(menuOpen, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { menuOpen = false },
            )
        }
        AnimatedVisibility(
            menuOpen,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut() + slideOutVertically { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 116.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MenuButton("⏰", "Alarm") { menuOpen = false; onEdit(newAlarm(), true) }
                MenuButton("🔔", "Reminder") { menuOpen = false; onEdit(newReminder(Graph.alarms.newId()), true) }
            }
        }
        AddButton(
            open = menuOpen,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        ) { menuOpen = !menuOpen }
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
                alarm.label.ifBlank { daysLabel(alarm.days) } + if (alarm.note.isNotBlank()) "  ·  📝" else "",
                color = Palette.TextDim,
                fontSize = 14.sp,
            )
        }
        GlowSwitch(alarm.enabled, onToggle)
    }
}

@Composable
private fun ReminderRow(r: Alarm, now: Long, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val at = AlarmScheduler.nextTrigger(r, now)
    val time = formatClock(ctx, java.time.LocalTime.of(r.hour, r.minute))
    val whenText = when {
        r.isRepeating -> "${daysLabel(r.days)} · $time"
        at == null -> "Missed · $time"
        else -> {
            val d = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
            val today = LocalDate.now()
            val day = when (d) {
                today -> "Today"
                today.plusDays(1) -> "Tomorrow"
                else -> d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
            }
            "$day · $time"
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(22.dp))
            .bounceClick(haptic = false, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🔔", fontSize = 22.sp, modifier = Modifier.alpha(if (r.enabled) 1f else 0.4f))
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 14.dp)
                .alpha(if (r.enabled) 1f else 0.4f),
        ) {
            Text(r.label, color = Palette.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(whenText, color = Palette.TextDim, fontSize = 13.sp)
        }
        GlowSwitch(r.enabled, onToggle)
    }
}

/** After you wake up: did you use your morning for your reason? One tap to tick it. */
@Composable
private fun TodayCard(why: String, records: List<com.daybreak.alarm.data.WakeRecord>) {
    val today = LocalDate.now().toEpochDay()
    if (why.isBlank() || records.none { it.day == today }) return
    val wins by Graph.stats.wins.collectAsState()
    val done = today in wins
    Row(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(26.dp))
            .bounceClick { Graph.stats.toggleWin(today) }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(if (done) Palette.Mint else Color.White.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Text("✓", color = Color(0xFF0B2A1C), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text("Today: $why", color = Palette.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(if (done) "Done" else "Tap when done", color = Palette.TextDim, fontSize = 13.sp)
        }
        if (wins.isNotEmpty()) Text("✓ ${wins.size}", color = Palette.Mint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(12.dp))
}

/** Early Riser: progress when running, a one-line invitation when not. */
@Composable
private fun PlanCard(plan: com.daybreak.alarm.data.RiserPlan?, onClick: () -> Unit) {
    val today = LocalDate.now().toEpochDay()
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(listOf(Palette.Amber.copy(alpha = 0.28f), Palette.Peach.copy(alpha = 0.12f))),
                RoundedCornerShape(26.dp),
            )
            .glass(RoundedCornerShape(26.dp))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (plan == null) {
            Text("🌅", fontSize = 28.sp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text("Wake up earlier", color = Palette.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("21-day plan", color = Palette.TextDim, fontSize = 13.sp)
            }
            Text("Start", color = Palette.Amber, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        } else {
            val started = today >= plan.startDay
            val progress = if (plan.isDone(today)) 1f else plan.progress(today)
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val sw = 5.dp.toPx()
                    drawArc(Color.White.copy(alpha = 0.15f), 0f, 360f, false,
                        topLeft = androidx.compose.ui.geometry.Offset(sw / 2, sw / 2),
                        size = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
                    drawArc(Palette.Amber, -90f, 360f * progress.coerceAtLeast(0.03f), false,
                        topLeft = androidx.compose.ui.geometry.Offset(sw / 2, sw / 2),
                        size = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                Text("🌅", fontSize = 18.sp)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    when {
                        plan.isDone(today) -> "Plan complete 🎉"
                        started -> "Day ${plan.dayNumber(today)} of ${com.daybreak.alarm.data.RiserPlan.DAYS}"
                        else -> "Starts tomorrow"
                    },
                    color = Palette.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                )
                val goal = java.time.LocalTime.of(plan.goalMin / 60, plan.goalMin % 60)
                Text("Goal ${formatClock(LocalContext.current, goal)}", color = Palette.TextDim, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun MenuButton(emoji: String, text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .width(200.dp)
            .height(58.dp)
            .background(Color(0xF01A1D38), RoundedCornerShape(29.dp))
            .glass(RoundedCornerShape(29.dp))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 22.sp)
        Spacer(Modifier.width(14.dp))
        Text(text, color = Palette.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Big glowing round + button; turns into × while the menu is open. */
@Composable
private fun AddButton(open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val angle by animateFloatAsState(if (open) 45f else 0f, label = "plus")
    Box(
        modifier
            .size(72.dp)
            .shadow(24.dp, CircleShape, ambientColor = Palette.Amber, spotColor = Palette.Amber)
            .background(Brush.radialGradient(listOf(Color(0xFFFFF4D6), Palette.Amber, Palette.Peach)), CircleShape)
            .bounceClick(onClick = onClick)
            .semantics { contentDescription = if (open) "Close menu" else "Add" },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(Glyph.PLUS, Modifier.size(26.dp).rotate(angle), color = Color(0xFF1A1206))
    }
}
