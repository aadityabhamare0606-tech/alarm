package com.daybreak.alarm.ui.settings

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import com.daybreak.alarm.BuildConfig
import com.daybreak.alarm.Graph
import com.daybreak.alarm.ads.Ads
import com.daybreak.alarm.data.ALL_CATEGORIES
import com.daybreak.alarm.data.categoryLabel
import com.daybreak.alarm.ui.components.GhostButton
import com.daybreak.alarm.ui.components.LivingSky
import com.daybreak.alarm.ui.components.Pill
import com.daybreak.alarm.ui.components.SectionLabel
import com.daybreak.alarm.ui.components.ToggleRow
import com.daybreak.alarm.ui.components.bounceClick
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.formatClock
import com.daybreak.alarm.ui.theme.Palette
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val settings by Graph.settings.settings.collectAsState()

    // Re-check permissions every couple of seconds so fixes show up when the user comes back.
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000L)
            refresh++
        }
    }
    val checks = remember(refresh) { reliabilityChecks(ctx) }

    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri = res.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            Graph.settings.update { it.copy(soundUri = uri?.toString()) }
        }
    }
    val soundName = remember(settings.soundUri) {
        val uri = settings.soundUri?.let { Uri.parse(it) }
            ?: RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_ALARM)
        runCatching { RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) }.getOrNull() ?: "Default alarm"
    }

    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), dim = 0.35f)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            SectionLabel("Settings")
            Text("Make sure it rings", style = MaterialTheme.typography.headlineMedium, color = Palette.Text)

            // Reliability doctor
            Spacer(Modifier.height(18.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass()
                    .padding(18.dp),
            ) {
                SectionLabel("Reliability check")
                Spacer(Modifier.height(8.dp))
                checks.forEach { c ->
                    Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(
                                    when {
                                        c.ok -> Palette.Mint
                                        c.critical -> Palette.Rose
                                        else -> Palette.Amber
                                    },
                                    CircleShape,
                                ),
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(c.title, color = Palette.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(c.detail, color = Palette.TextDim, fontSize = 12.sp)
                        }
                        if (!c.ok) {
                            Text(
                                "Fix",
                                color = Palette.Amber,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                modifier = Modifier
                                    .bounceClick { c.fix(ctx) }
                                    .padding(8.dp),
                            )
                        } else {
                            Text("✓", color = Palette.Mint, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
                brandTip()?.let { (tip, slug) ->
                    Spacer(Modifier.height(8.dp))
                    Text(tip, color = Palette.TextDim, fontSize = 13.sp)
                    Text(
                        "See the full guide for your phone →",
                        color = Palette.Sky,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .bounceClick { openUrl(ctx, "https://dontkillmyapp.com/$slug") }
                            .padding(vertical = 8.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                GhostButton("Ring a test alarm in 1 minute", Modifier.fillMaxWidth()) {
                    val a = Graph.alarms.createNap(1)
                    Graph.alarms.upsert(a.copy(label = "Test alarm", mission = com.daybreak.alarm.data.Mission.QUESTION))
                    Toast.makeText(ctx, "Test alarm set. Lock your phone and wait.", Toast.LENGTH_LONG).show()
                }
            }

            // Vacation mode
            Spacer(Modifier.height(24.dp))
            SectionLabel("Vacation mode")
            Spacer(Modifier.height(10.dp))
            Text(
                if (settings.pauseUntil > System.currentTimeMillis()) {
                    val d = java.time.Instant.ofEpochMilli(settings.pauseUntil).atZone(ZoneId.systemDefault()).toLocalDate()
                    "Repeating alarms paused until ${d.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}, ${formatClock(ctx, settings.pauseUntil)}"
                } else {
                    "Pause repeating alarms for holidays without turning each one off."
                },
                color = Palette.TextDim,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val paused = settings.pauseUntil > System.currentTimeMillis()
                Pill("Off", !paused) { setPause(0) }
                Pill("1 day", false) { setPause(1) }
                Pill("3 days", false) { setPause(3) }
                Pill("1 week", false) { setPause(7) }
            }

            // Questions
            Spacer(Modifier.height(24.dp))
            SectionLabel("Question topics")
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ALL_CATEGORIES.forEach { c ->
                    val on = c in settings.categories
                    Pill(categoryLabel(c), on) {
                        Graph.settings.update { s ->
                            val next = if (on) s.categories - c else s.categories + c
                            s.copy(categories = next.ifEmpty { setOf(c) })
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "The shared Daily Question uses all topics, so everyone gets the same one.",
                color = Palette.TextFaint,
                fontSize = 12.sp,
            )

            // Sound & feel
            Spacer(Modifier.height(24.dp))
            SectionLabel("Sound & feel")
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .bounceClick {
                            val current = settings.soundUri?.let { Uri.parse(it) }
                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Alarm sound")
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, current)
                            runCatching { soundPicker.launch(intent) }
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Alarm sound", color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(soundName, color = Palette.TextDim, fontSize = 13.sp)
                    }
                    Text("Change", color = Palette.Amber, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                ToggleRow("Gentle wake", "Volume rises slowly over 45 seconds", settings.gentleWake) { v ->
                    Graph.settings.update { it.copy(gentleWake = v) }
                }
                ToggleRow("Bedtime nudge", "A reminder 30 minutes before you should sleep", settings.bedtimeNudge) { v ->
                    Graph.settings.update { it.copy(bedtimeNudge = v) }
                    Graph.alarms.rescheduleAll()
                }
                ToggleRow("Motion effects", "Sky and orbit react when you tilt your phone", settings.motion) { v ->
                    Graph.settings.update { it.copy(motion = v) }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("Sleep goal")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(420 to "7h", 450 to "7.5h", 480 to "8h", 540 to "9h").forEach { (m, t) ->
                    Pill(t, settings.sleepGoalMin == m) {
                        Graph.settings.update { it.copy(sleepGoalMin = m) }
                        Graph.alarms.rescheduleAll()
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("Wake check delay")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 5).forEach { m ->
                    Pill("$m min", settings.wakeCheckMin == m) {
                        Graph.settings.update { it.copy(wakeCheckMin = m) }
                    }
                }
            }

            // Privacy & about
            Spacer(Modifier.height(24.dp))
            if (ctx is Activity && Ads.privacyOptionsRequired(ctx)) {
                GhostButton("Ad privacy choices", Modifier.fillMaxWidth()) { Ads.showPrivacyOptions(ctx) }
                Spacer(Modifier.height(10.dp))
            }
            Text(
                "Daybreak ${BuildConfig.VERSION_NAME} · Today is day #${com.daybreak.alarm.data.dailyNumber(LocalDate.now().toEpochDay())} of the Daily Question",
                color = Palette.TextFaint,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(130.dp))
        }
    }
}

private fun setPause(days: Int) {
    val until = if (days == 0) 0L else {
        LocalDate.now().plusDays(days.toLong()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    Graph.settings.update { it.copy(pauseUntil = until) }
    Graph.alarms.rescheduleAll()
}
