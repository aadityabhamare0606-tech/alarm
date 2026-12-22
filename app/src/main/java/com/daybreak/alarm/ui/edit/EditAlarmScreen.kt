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
import com.daybreak.alarm.ui.components.GhostButton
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
    val ctx = LocalContext.current
    val use24 = remember { is24h(ctx) }

    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }
    var days by remember { mutableStateOf(initial.days) }
    var label by remember { mutableStateOf(initial.label) }
    var mission by remember { mutableStateOf(initial.mission) }
    var difficulty by remember { mutableIntStateOf(initial.difficulty) }
    var snoozeLimit by remember { mutableIntStateOf(initial.snoozeLimit) }
    var snoozeMinutes by remember { mutableIntStateOf(initial.snoozeMinutes) }
    var wakeCheck by remember { mutableStateOf(initial.wakeCheck) }
    var vibrate by remember { mutableStateOf(initial.vibrate) }
    val now by rememberNow(30_000L)

    fun build(): Alarm = initial.copy(
        hour = hour,
        minute = minute,
        days = days,
        label = label.trim(),
        mission = mission,
        difficulty = difficulty,
        snoozeLimit = snoozeLimit,
        snoozeMinutes = snoozeMinutes,
        wakeCheck = wakeCheck,
        vibrate = vibrate,
        enabled = true,
        skipUntil = 0L,
    )

    fun save(test: Boolean) {
        val a = build()
        Graph.alarms.upsert(a)
        if (test) {
            AlarmScheduler.scheduleTest(ctx, a.id, 10)
            Toast.makeText(ctx, "Test alarm in 10 seconds. Try locking your phone.", Toast.LENGTH_LONG).show()
        } else {
            val t = AlarmScheduler.nextTrigger(a)
            val msg = if (t != null) "Alarm set for ${formatDuration(t - System.currentTimeMillis())} from now" else "Alarm saved"
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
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
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Cancel",
                    color = Palette.TextDim,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .bounceClick(onClick = onClose)
                        .padding(vertical = 10.dp),
                )
                Spacer(Modifier.weight(1f))
                Text(if (isNew) "New alarm" else "Edit alarm", color = Palette.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(
                    "Save",
                    color = Palette.Amber,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .bounceClick { save(false) }
                        .padding(vertical = 10.dp),
                )
            }

            Spacer(Modifier.height(14.dp))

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
                if (preview != null) "Rings in ${formatDuration(preview - now)}" else "",
                color = Palette.Amber,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Section("Repeat") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    (1..7).forEach { d ->
                        DayChip(DAY_LETTERS[d - 1], d in days) {
                            days = if (d in days) days - d else days + d
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Once", days.isEmpty()) { days = emptySet() }
                    Pill("Weekdays", days == setOf(1, 2, 3, 4, 5)) { days = setOf(1, 2, 3, 4, 5) }
                    Pill("Daily", days.size == 7) { days = (1..7).toSet() }
                }
            }

            Section("Label") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(18.dp))
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    if (label.isEmpty()) {
                        Text("e.g. Gym, Work, School", color = Palette.TextFaint, fontSize = 16.sp)
                    }
                    BasicTextField(
                        value = label,
                        onValueChange = { if (it.length <= 40) label = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Palette.Text, fontSize = 16.sp),
                        cursorBrush = SolidColor(Palette.Amber),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Section("To stop the alarm") {
                MissionOption("☀", "Daily question", "The same fun question for everyone in the world today. Wrong? You get a new one.", mission == Mission.QUESTION) {
                    mission = Mission.QUESTION
                }
                Spacer(Modifier.height(10.dp))
                MissionOption("∑", "Quick math", "Solve one sum. Great for heavy sleepers.", mission == Mission.MATH) {
                    mission = Mission.MATH
                }
                Spacer(Modifier.height(10.dp))
                MissionOption("○", "Just stop", "No mission. Best for naps and reminders.", mission == Mission.NONE) {
                    mission = Mission.NONE
                }
            }

            if (mission != Mission.NONE) {
                Section("Difficulty") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Easy", "Normal", "Hard").forEachIndexed { i, t ->
                            Pill(t, difficulty == i) { difficulty = i }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Get two wrong and it gets a little easier — it's an alarm, not an exam.",
                        color = Palette.TextFaint,
                        fontSize = 12.sp,
                    )
                }
            }

            Section("Snooze") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 1, 2, 3).forEach { n ->
                        Pill(if (n == 0) "Off" else "$n×", snoozeLimit == n) { snoozeLimit = n }
                    }
                }
                if (snoozeLimit > 0) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 5, 10).forEach { m ->
                            Pill("$m min", snoozeMinutes == m) { snoozeMinutes = m }
                        }
                    }
                }
            }

            Section("Extras") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glass()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                ) {
                    ToggleRow(
                        "Wake check",
                        "A few minutes after you stop it, tap “I'm up” or it rings again.",
                        wakeCheck,
                    ) { wakeCheck = it }
                    ToggleRow("Vibrate", null, vibrate) { vibrate = it }
                }
            }

            Spacer(Modifier.height(26.dp))
            PrimaryButton(if (isNew) "Set alarm" else "Save changes", Modifier.fillMaxWidth()) { save(false) }
            Spacer(Modifier.height(12.dp))
            GhostButton("Save & test in 10 seconds", Modifier.fillMaxWidth()) { save(true) }
            if (!isNew) {
                Spacer(Modifier.height(18.dp))
                Text(
                    "Delete alarm",
                    color = Palette.Rose,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bounceClick {
                            Graph.alarms.delete(initial.id)
                            onClose()
                        }
                        .padding(12.dp),
                )
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(26.dp))
    SectionLabel(title)
    Spacer(Modifier.height(12.dp))
    content()
}

@Composable
private fun MissionOption(icon: String, title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = if (selected) 0.14f else 0.06f), shape)
            .border(1.dp, if (selected) Palette.Amber else Color.White.copy(alpha = 0.12f), shape)
            .bounceClick(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .background(if (selected) Palette.Amber else Color.White.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(icon, color = if (selected) Color(0xFF1A1206) else Palette.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Palette.TextDim, fontSize = 13.sp)
        }
    }
}
