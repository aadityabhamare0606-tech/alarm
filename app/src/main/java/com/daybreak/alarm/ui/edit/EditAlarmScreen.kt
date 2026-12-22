package com.daybreak.alarm.ui.edit

import android.widget.Toast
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.Graph
import com.daybreak.alarm.alarm.AlarmScheduler
import com.daybreak.alarm.data.Alarm
import com.daybreak.alarm.data.Mission
import com.daybreak.alarm.ui.DAY_LETTERS
import com.daybreak.alarm.ui.components.DayChip
import com.daybreak.alarm.ui.components.Glyph
import com.daybreak.alarm.ui.components.IconCircle
import com.daybreak.alarm.ui.components.LivingSky
import com.daybreak.alarm.ui.components.Pill
import com.daybreak.alarm.ui.components.PrimaryButton
import com.daybreak.alarm.ui.components.SectionLabel
import com.daybreak.alarm.ui.components.ToggleRow
import com.daybreak.alarm.ui.components.bounceClick
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.components.rememberNow
import com.daybreak.alarm.ui.formatDuration
import com.daybreak.alarm.ui.is24h
import com.daybreak.alarm.ui.theme.ClockStyle
import com.daybreak.alarm.ui.theme.Palette
import java.util.Locale

@Composable
fun EditAlarmScreen(initial: Alarm, isNew: Boolean, onClose: () -> Unit) {
    if (initial.reminder) {
        ReminderEditScreen(initial, isNew, onClose)
        return
    }
    val ctx = LocalContext.current
    val use24 = remember { is24h(ctx) }

    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }
    var days by remember { mutableStateOf(initial.days) }
    var label by remember { mutableStateOf(initial.label) }
    var note by remember { mutableStateOf(initial.note) }
    var mission by remember { mutableStateOf(initial.mission) }
    var difficulty by remember { mutableIntStateOf(initial.difficulty) }
    var snoozeLimit by remember { mutableIntStateOf(initial.snoozeLimit) }
    var wakeCheck by remember { mutableStateOf(initial.wakeCheck) }
    var vibrate by remember { mutableStateOf(initial.vibrate) }
    var skipNext by remember { mutableStateOf(initial.skipUntil > System.currentTimeMillis()) }
    var more by remember { mutableStateOf(false) }
    val now by rememberNow(30_000L)

    fun build(): Alarm = initial.copy(
        hour = hour,
        minute = minute,
        days = days,
        label = label.trim(),
        note = note.trim(),
        mission = mission,
        difficulty = difficulty,
        snoozeLimit = snoozeLimit,
        wakeCheck = wakeCheck,
        vibrate = vibrate,
        enabled = true,
        skipUntil = 0L,
    )

    fun save(test: Boolean) {
        var a = build()
        if (skipNext && a.isRepeating) {
            AlarmScheduler.nextTrigger(a)?.let { a = a.copy(skipUntil = it) }
        }
        Graph.alarms.upsert(a)
        if (test) {
            AlarmScheduler.scheduleTest(ctx, a.id, 10)
            Toast.makeText(ctx, "Rings in 10 sec", Toast.LENGTH_SHORT).show()
        } else {
            AlarmScheduler.nextTrigger(a)?.let {
                Toast.makeText(ctx, "Alarm in ${formatDuration(it - System.currentTimeMillis())}", Toast.LENGTH_SHORT).show()
            }
        }
        onClose()
    }

    val preview = AlarmScheduler.nextTrigger(build(), now)

    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), dim = 0.35f)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircle(Glyph.CLOSE, onClick = onClose)
                Spacer(Modifier.weight(1f))
                if (!isNew) {
                    Text(
                        "Delete",
                        color = Palette.Rose,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .bounceClick {
                                Graph.alarms.delete(initial.id)
                                onClose()
                            }
                            .padding(12.dp),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Time
            Row(
                Modifier
                    .fillMaxWidth()
                    .glass()
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (use24) {
                    WheelPicker(
                        count = 24,
                        initialIndex = hour,
                        label = { String.format(Locale.US, "%02d", it) },
                        onSelected = { hour = it },
                        modifier = Modifier.width(96.dp),
                    )
                } else {
                    WheelPicker(
                        count = 12,
                        initialIndex = (hour % 12 + 11) % 12,
                        label = { (it + 1).toString() },
                        onSelected = { v -> hour = ((v + 1) % 12) + if (hour >= 12) 12 else 0 },
                        modifier = Modifier.width(96.dp),
                    )
                }
                Text(":", style = ClockStyle.copy(fontSize = 40.sp))
                WheelPicker(
                    count = 60,
                    initialIndex = minute,
                    label = { String.format(Locale.US, "%02d", it) },
                    onSelected = { minute = it },
                    modifier = Modifier.width(96.dp),
                )
                if (!use24) {
                    Column(Modifier.padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("AM", selected = hour < 12) { if (hour >= 12) hour -= 12 }
                        Pill("PM", selected = hour >= 12) { if (hour < 12) hour += 12 }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (preview != null) "in ${formatDuration(preview - now)}" else "",
                color = Palette.Amber,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            // Days (none selected = once)
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (1..7).forEach { d ->
                    DayChip(DAY_LETTERS[d - 1], d in days) {
                        days = if (d in days) days - d else days + d
                    }
                }
            }

            // Morning note: one line shown after you wake up
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                if (note.isEmpty()) Text("📝  Note for the morning", color = Palette.TextFaint, fontSize = 16.sp)
                BasicTextField(
                    value = note,
                    onValueChange = { if (it.length <= 60) note = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Palette.Text, fontSize = 16.sp),
                    cursorBrush = SolidColor(Palette.Amber),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // How to stop
            Section("Stop with") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MissionTile("?", "Question", mission == Mission.QUESTION, Modifier.weight(1f)) { mission = Mission.QUESTION }
                    MissionTile("+", "Math", mission == Mission.MATH, Modifier.weight(1f)) { mission = Mission.MATH }
                    MissionTile("✓", "Tap", mission == Mission.NONE, Modifier.weight(1f)) { mission = Mission.NONE }
                }
            }

            // Extra options, hidden until asked for
            Spacer(Modifier.height(20.dp))
            Text(
                if (more) "Less" else "More",
                color = Palette.TextDim,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceClick { more = !more }
                    .padding(10.dp),
            )
            AnimatedVisibility(more) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .glass(RoundedCornerShape(18.dp))
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        if (label.isEmpty()) Text("Name", color = Palette.TextFaint, fontSize = 16.sp)
                        BasicTextField(
                            value = label,
                            onValueChange = { if (it.length <= 30) label = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Palette.Text, fontSize = 16.sp),
                            cursorBrush = SolidColor(Palette.Amber),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Section("Snooze") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0, 1, 2, 3).forEach { n ->
                                Pill(if (n == 0) "Off" else "$n×", snoozeLimit == n) { snoozeLimit = n }
                            }
                        }
                    }

                    if (mission != Mission.NONE) {
                        Section("Level") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Easy", "Normal", "Hard").forEachIndexed { i, t ->
                                    Pill(t, difficulty == i) { difficulty = i }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .glass()
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                    ) {
                        ToggleRow("Wake check", null, wakeCheck) { wakeCheck = it }
                        ToggleRow("Vibrate", null, vibrate) { vibrate = it }
                        if (days.isNotEmpty() && !isNew) {
                            ToggleRow("Skip next", null, skipNext) { skipNext = it }
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            PrimaryButton("Save", Modifier.fillMaxWidth()) { save(false) }
            Text(
                "Test",
                color = Palette.TextDim,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceClick { save(true) }
                    .padding(16.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(24.dp))
    SectionLabel(title)
    Spacer(Modifier.height(12.dp))
    content()
}

@Composable
private fun MissionTile(icon: String, title: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .background(Color.White.copy(alpha = if (selected) 0.14f else 0.05f), shape)
            .border(1.dp, if (selected) Palette.Amber else Color.White.copy(alpha = 0.12f), shape)
            .bounceClick(onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .background(if (selected) Palette.Amber else Color.White.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(icon, color = if (selected) Color(0xFF1A1206) else Palette.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Text(title, color = if (selected) Palette.Text else Palette.TextDim, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
