package com.daybreak.alarm.ui.edit

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import com.daybreak.alarm.ui.components.bounceClick
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.components.rememberNow
import com.daybreak.alarm.ui.formatDuration
import com.daybreak.alarm.ui.is24h
import com.daybreak.alarm.ui.theme.ClockStyle
import com.daybreak.alarm.ui.theme.Palette
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A fresh reminder: one hour from now, rounded to 5 minutes. */
fun newReminder(id: Int): Alarm {
    val t = LocalDateTime.now().plusMinutes(60).let { it.withMinute((it.minute / 5) * 5) }
    return Alarm(
        id = id,
        hour = t.hour,
        minute = t.minute,
        reminder = true,
        mission = Mission.NONE,
        snoozeLimit = 99,
        snoozeMinutes = 10,
        wakeCheck = false,
        date = t.toLocalDate().toEpochDay(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderEditScreen(initial: Alarm, isNew: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val use24 = remember { is24h(ctx) }
    val today = LocalDate.now()

    var label by remember { mutableStateOf(initial.label) }
    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }
    var days by remember { mutableStateOf(initial.days) }
    var date by remember {
        mutableStateOf<LocalDate>(if (initial.date > 0) LocalDate.ofEpochDay(maxOf(initial.date, today.toEpochDay())) else today)
    }
    var picking by remember { mutableStateOf(false) }
    val now by rememberNow(30_000L)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (isNew) runCatching { focus.requestFocus() } }

    fun build() = initial.copy(
        label = label.trim(),
        hour = hour,
        minute = minute,
        days = days,
        date = if (days.isEmpty()) date.toEpochDay() else 0L,
        enabled = true,
        skipUntil = 0L,
    )

    val preview = AlarmScheduler.nextTrigger(build(), now)
    val canSave = label.isNotBlank() && preview != null

    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), dim = 0.35f)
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

            // What
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(22.dp))
                    .padding(horizontal = 20.dp, vertical = 20.dp),
            ) {
                if (label.isEmpty()) Text("Remind me to…", color = Palette.TextFaint, fontSize = 22.sp)
                BasicTextField(
                    value = label,
                    onValueChange = { if (it.length <= 40) label = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Palette.Text, fontSize = 22.sp, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(Palette.Amber),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus),
                )
            }

            // When
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .glass()
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (use24) {
                    WheelPicker(24, hour, { String.format(Locale.US, "%02d", it) }, { hour = it }, Modifier.width(96.dp))
                } else {
                    WheelPicker(
                        12, (hour % 12 + 11) % 12, { (it + 1).toString() },
                        { v -> hour = ((v + 1) % 12) + if (hour >= 12) 12 else 0 }, Modifier.width(96.dp),
                    )
                }
                Text(":", style = ClockStyle.copy(fontSize = 40.sp))
                WheelPicker(60, minute, { String.format(Locale.US, "%02d", it) }, { minute = it }, Modifier.width(96.dp))
                if (!use24) {
                    Column(Modifier.padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("AM", selected = hour < 12) { if (hour >= 12) hour -= 12 }
                        Pill("PM", selected = hour >= 12) { if (hour < 12) hour += 12 }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (preview != null) "in ${formatDuration(preview - now)}" else "Time has passed",
                color = if (preview != null) Palette.Amber else Palette.Rose,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            // Day
            Spacer(Modifier.height(22.dp))
            val once = days.isEmpty()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Today", once && date == today) { days = emptySet(); date = today }
                Pill("Tomorrow", once && date == today.plusDays(1)) { days = emptySet(); date = today.plusDays(1) }
                val custom = once && date != today && date != today.plusDays(1)
                Pill(if (custom) date.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())) else "Date", custom) {
                    picking = true
                }
            }

            Spacer(Modifier.height(22.dp))
            SectionLabel("Repeat")
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (1..7).forEach { d ->
                    DayChip(DAY_LETTERS[d - 1], d in days) { days = if (d in days) days - d else days + d }
                }
            }

            Spacer(Modifier.height(30.dp))
            PrimaryButton("Save", Modifier.fillMaxWidth(), enabled = canSave) {
                val a = build()
                Graph.alarms.upsert(a)
                AlarmScheduler.nextTrigger(a)?.let {
                    Toast.makeText(ctx, "Reminder in ${formatDuration(it - System.currentTimeMillis())}", Toast.LENGTH_SHORT).show()
                }
                onClose()
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (picking) {
        val todayUtc = today.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        days = emptySet()
                    }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(state = state, title = null, headline = null, showModeToggle = false) }
    }
}
