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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.daybreak.alarm.ui.components.PrimaryButton
import com.daybreak.alarm.ui.components.Glyph
import com.daybreak.alarm.ui.components.IconCircle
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
fun SettingsScreen(onBack: () -> Unit, onSetup: () -> Unit) {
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
        runCatching { RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) }.getOrNull() ?: "Default"
    }
    val paused = settings.pauseUntil > System.currentTimeMillis()

    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), dim = 0.35f)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircle(Glyph.BACK, onClick = onBack)
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Palette.Text,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }

            // Will it ring?
            Spacer(Modifier.height(24.dp))
            if (checks.any { !it.ok }) {
                PrimaryButton("Allow all", Modifier.fillMaxWidth()) { onSetup() }
                Spacer(Modifier.height(12.dp))
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                checks.forEach { c ->
                    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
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
                        Text(
                            c.title,
                            color = Palette.Text,
                            fontSize = 16.sp,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp),
                        )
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
                brandTip()?.let { (_, slug) ->
                    Text(
                        "Phone tips →",
                        color = Palette.Sky,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .bounceClick { openUrl(ctx, "https://dontkillmyapp.com/$slug") }
                            .padding(vertical = 10.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            GhostButton("Test in 1 min", Modifier.fillMaxWidth()) {
                val a = Graph.alarms.createNap(1)
                Graph.alarms.upsert(a.copy(label = "Test", mission = com.daybreak.alarm.data.Mission.QUESTION))
                Toast.makeText(ctx, "Rings in 1 min", Toast.LENGTH_SHORT).show()
            }

            // Your reason to get up, shown on the alarm screen
            Spacer(Modifier.height(24.dp))
            SectionLabel("Your why")
            Spacer(Modifier.height(10.dp))
            var why by remember { mutableStateOf(settings.why) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                if (why.isEmpty()) Text("Gym before work, crack my exam…", color = Palette.TextFaint, fontSize = 16.sp)
                androidx.compose.foundation.text.BasicTextField(
                    value = why,
                    onValueChange = { v ->
                        if (v.length <= 40) {
                            why = v
                            Graph.settings.update { it.copy(why = v.trim()) }
                        }
                    },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = Palette.Text, fontSize = 16.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Palette.Amber),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Sound & feel
            Spacer(Modifier.height(24.dp))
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
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Sound")
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, current)
                            runCatching { soundPicker.launch(intent) }
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Sound", color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(soundName, color = Palette.TextDim, fontSize = 14.sp, maxLines = 1)
                }
                ToggleRow("Gentle start", null, settings.gentleWake) { v ->
                    Graph.settings.update { it.copy(gentleWake = v) }
                }
                ToggleRow("Bedtime reminder", null, settings.bedtimeNudge) { v ->
                    Graph.settings.update { it.copy(bedtimeNudge = v) }
                    Graph.alarms.rescheduleAll()
                }
                ToggleRow("Motion", null, settings.motion) { v ->
                    Graph.settings.update { it.copy(motion = v) }
                }
            }

            Option("Pause alarms") {
                Pill("Off", !paused) { setPause(0) }
                Pill("1 day", false) { setPause(1) }
                Pill("3 days", false) { setPause(3) }
                Pill("1 week", false) { setPause(7) }
            }

            if (settings.bedtimeNudge) {
                Option("Sleep goal") {
                    listOf(420 to "7h", 450 to "7.5h", 480 to "8h", 540 to "9h").forEach { (m, t) ->
                        Pill(t, settings.sleepGoalMin == m) {
                            Graph.settings.update { it.copy(sleepGoalMin = m) }
                            Graph.alarms.rescheduleAll()
                        }
                    }
                }
            }

            Option("Wake check after") {
                listOf(2, 3, 5).forEach { m ->
                    Pill("$m min", settings.wakeCheckMin == m) {
                        Graph.settings.update { it.copy(wakeCheckMin = m) }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("Topics")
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

            Spacer(Modifier.height(28.dp))
            if (ctx is Activity && Ads.privacyOptionsRequired(ctx)) {
                GhostButton("Ad privacy", Modifier.fillMaxWidth()) { Ads.showPrivacyOptions(ctx) }
                Spacer(Modifier.height(10.dp))
            }
            Text("Daybreak ${BuildConfig.VERSION_NAME}", color = Palette.TextFaint, fontSize = 12.sp)
            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
private fun Option(title: String, pills: @Composable () -> Unit) {
    Spacer(Modifier.height(24.dp))
    SectionLabel(title)
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { pills() }
}

private fun setPause(days: Int) {
    val until = if (days == 0) 0L else {
        LocalDate.now().plusDays(days.toLong()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    Graph.settings.update { it.copy(pauseUntil = until) }
    Graph.alarms.rescheduleAll()
}
