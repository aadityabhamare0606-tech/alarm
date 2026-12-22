package com.daybreak.alarm.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.Graph
import com.daybreak.alarm.data.Alarm
import com.daybreak.alarm.data.Mission
import com.daybreak.alarm.data.RiserPlan
import com.daybreak.alarm.ui.components.Glyph
import com.daybreak.alarm.ui.components.IconCircle
import com.daybreak.alarm.ui.components.LivingSky
import com.daybreak.alarm.ui.components.Pill
import com.daybreak.alarm.ui.components.PrimaryButton
import com.daybreak.alarm.ui.components.SectionLabel
import com.daybreak.alarm.ui.components.bounceClick
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.edit.WheelPicker
import com.daybreak.alarm.ui.formatClock
import com.daybreak.alarm.ui.is24h
import com.daybreak.alarm.ui.theme.ClockStyle
import com.daybreak.alarm.ui.theme.Palette
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

private val WHY_CHOICES = listOf("🏋 Gym", "📚 Study", "💼 Work", "🙏 Prayer", "🧘 Me time")

@Composable
fun PlanScreen(onBack: () -> Unit) {
    val plan by Graph.plan.plan.collectAsState()
    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), hourOverride = 6.4f, dim = 0.15f)
        val p = plan
        if (p == null) PlanSetup(onBack) else PlanProgress(p, onBack)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanSetup(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var nowMin by remember { mutableIntStateOf(8 * 60) }
    var goalMin by remember { mutableIntStateOf(6 * 60 + 30) }
    val settings by Graph.settings.settings.collectAsState()
    var why by remember { mutableStateOf(settings.why) }
    val diff = nowMin - goalMin
    val valid = diff in 15..240

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        IconCircle(Glyph.BACK, onClick = onBack)
        Spacer(Modifier.height(24.dp))
        Text("🌅", fontSize = 44.sp)
        Text("Early Riser", color = Palette.Text, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
        Text("21 days. A little earlier every 3 days.", color = Palette.TextDim, fontSize = 15.sp)

        Spacer(Modifier.height(28.dp))
        SectionLabel("I wake up at")
        Spacer(Modifier.height(10.dp))
        TimeWheels(nowMin) { nowMin = it }

        Spacer(Modifier.height(20.dp))
        SectionLabel("I want to wake up at")
        Spacer(Modifier.height(10.dp))
        TimeWheels(goalMin) { goalMin = it }

        Spacer(Modifier.height(10.dp))
        Text(
            when {
                diff < 15 -> "Pick a goal that's earlier"
                diff > 240 -> "Max 4 hours earlier"
                else -> "${diff / 60}h ${diff % 60}m earlier in 21 days".replace("0h ", "")
            },
            color = if (valid) Palette.Amber else Palette.Rose,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(24.dp))
        SectionLabel("Why?")
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WHY_CHOICES.forEach { c ->
                val text = c.substringAfter(' ')
                Pill(c, why == text) { why = if (why == text) "" else text }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(18.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            if (why.isEmpty()) Text("Or write your own", color = Palette.TextFaint, fontSize = 16.sp)
            BasicTextField(
                value = why,
                onValueChange = { if (it.length <= 40) why = it },
                singleLine = true,
                textStyle = TextStyle(color = Palette.Text, fontSize = 16.sp),
                cursorBrush = SolidColor(Palette.Amber),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(28.dp))
        PrimaryButton("Start tomorrow", Modifier.fillMaxWidth(), enabled = valid) {
            val start = LocalDate.now().toEpochDay() + 1
            val draft = RiserPlan(alarmId = Graph.alarms.newId(), startMin = nowMin, goalMin = goalMin, startDay = start)
            val t = draft.targetTime(start)
            Graph.alarms.upsert(
                Alarm(
                    id = draft.alarmId,
                    hour = t.hour,
                    minute = t.minute,
                    days = (1..7).toSet(),
                    label = "Early Riser",
                    mission = Mission.QUESTION,
                ),
            )
            Graph.settings.update { it.copy(why = why.trim(), baselineMin = nowMin) }
            Graph.plan.save(draft)
            Graph.plan.sync(Graph.alarms)
            android.widget.Toast.makeText(ctx, "Day 1 · ${formatClock(ctx, t)}", android.widget.Toast.LENGTH_SHORT).show()
            onBack()
        }
        Spacer(Modifier.height(32.dp))
    }
}

/** Hour wheel + 5-minute wheel, giving minutes after midnight. */
@Composable
private fun TimeWheels(value: Int, onChange: (Int) -> Unit) {
    val ctx = LocalContext.current
    val use24 = remember { is24h(ctx) }
    var h by remember { mutableIntStateOf(value / 60) }
    var m by remember { mutableIntStateOf(value % 60 / 5) }
    Row(
        Modifier
            .fillMaxWidth()
            .glass()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WheelPicker(
            count = 24,
            initialIndex = h,
            label = { if (use24) String.format(Locale.US, "%02d", it) else "${if (it % 12 == 0) 12 else it % 12} ${if (it < 12) "AM" else "PM"}" },
            onSelected = { h = it; onChange(h * 60 + m * 5) },
            modifier = Modifier.width(if (use24) 90.dp else 130.dp),
        )
        Text(":", style = ClockStyle.copy(fontSize = 34.sp))
        WheelPicker(
            count = 12,
            initialIndex = m,
            label = { String.format(Locale.US, "%02d", it * 5) },
            onSelected = { m = it; onChange(h * 60 + m * 5) },
            modifier = Modifier.width(90.dp),
        )
    }
}

@Composable
private fun PlanProgress(p: RiserPlan, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val settings by Graph.settings.settings.collectAsState()
    val alarms by Graph.alarms.alarms.collectAsState()
    val today = LocalDate.now().toEpochDay()
    val started = today >= p.startDay
    val done = p.isDone(today)
    val day = if (started) p.dayNumber(today) else 0
    val alarm = alarms.firstOrNull { it.id == p.alarmId }
    val goal = LocalTime.of(p.goalMin / 60, p.goalMin % 60)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) { IconCircle(Glyph.BACK, onClick = onBack) }
        Spacer(Modifier.height(24.dp))

        // Progress ring
        Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
            val progress = if (done) 1f else p.progress(today)
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 16.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(Color.White.copy(alpha = 0.1f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                if (started) drawArc(
                    Brush.sweepGradient(listOf(Palette.Peach, Palette.Amber, Color(0xFFFFF0C2), Palette.Peach)),
                    -90f, 360f * progress.coerceAtLeast(0.02f), false, Offset(inset, inset), arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    done -> Text("🎉", fontSize = 48.sp)
                    started -> {
                        Text("$day", style = ClockStyle.copy(fontSize = 72.sp))
                        Text("of ${RiserPlan.DAYS}", color = Palette.TextDim, fontSize = 16.sp)
                    }
                    else -> Text("Starts\ntomorrow", color = Palette.Text, fontSize = 22.sp, textAlign = TextAlign.Center)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(if (done) "You did it!" else "Next alarm", color = Palette.TextDim, fontSize = 15.sp)
        Text(
            alarm?.let { formatClock(ctx, LocalTime.of(it.hour, it.minute)) } ?: "",
            style = ClockStyle.copy(fontSize = 48.sp),
        )
        Text("Goal ${formatClock(ctx, goal)}", color = Palette.Amber, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)

        // 21 days as dots
        Spacer(Modifier.height(28.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .glass()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            (0 until 3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    (1..7).forEach { col ->
                        val d = row * 7 + col
                        val passed = started && (d < day || done)
                        val current = started && d == day && !done
                        Box(
                            Modifier
                                .size(30.dp)
                                .background(
                                    when {
                                        passed -> Palette.Amber
                                        current -> Palette.Amber.copy(alpha = 0.35f)
                                        else -> Color.White.copy(alpha = 0.08f)
                                    },
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$d",
                                color = if (passed) Color(0xFF1A1206) else Palette.TextDim,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        if (settings.why.isNotBlank()) {
            Spacer(Modifier.height(20.dp))
            Text("“${settings.why}”", color = Palette.Glow, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }

        Spacer(Modifier.height(32.dp))
        Text(
            if (done) "Finish plan" else "Stop plan",
            color = if (done) Palette.Amber else Palette.Rose,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .bounceClick {
                    Graph.plan.save(null) // the alarm stays at its current time
                    onBack()
                }
                .padding(16.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}
