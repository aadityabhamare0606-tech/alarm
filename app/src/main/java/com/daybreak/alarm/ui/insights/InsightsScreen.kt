package com.daybreak.alarm.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.Graph
import com.daybreak.alarm.ads.AdBanner
import com.daybreak.alarm.data.WakeRecord
import com.daybreak.alarm.data.bestStreakOf
import com.daybreak.alarm.data.streakOf
import com.daybreak.alarm.ui.DAY_LETTERS
import com.daybreak.alarm.ui.components.LivingSky
import com.daybreak.alarm.ui.components.SectionLabel
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.components.rememberTilt
import com.daybreak.alarm.ui.theme.Palette
import java.time.LocalDate

private data class Badge(val emoji: String, val title: String, val detail: String, val unlocked: Boolean)

@Composable
fun InsightsScreen() {
    val records by Graph.stats.records.collectAsState()
    val settings by Graph.settings.settings.collectAsState()
    val tilt by rememberTilt(settings.motion)
    val today = LocalDate.now().toEpochDay()

    val streak = remember(records) { streakOf(records, today) }
    val best = remember(records) { bestStreakOf(records) }
    val week = remember(records) {
        (6 downTo 0).map { back ->
            val d = today - back
            d to (records.filter { it.day == d }.maxOfOrNull { it.score } ?: 0)
        }
    }
    val last30 = records.filter { it.day > today - 30 }
    val avgSeconds = if (last30.isEmpty()) 0 else last30.sumOf { it.seconds } / last30.size
    val firstTry = if (last30.isEmpty()) 0 else last30.count { it.tries == 1 } * 100 / last30.size
    val snoozesWeek = records.filter { it.day > today - 7 }.sumOf { it.snoozes }
    val badges = remember(records) { badgesFor(records, best) }

    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), tilt = tilt, dim = 0.25f)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            SectionLabel("Mornings")
            Text("How you wake up", style = MaterialTheme.typography.headlineMedium, color = Palette.Text)

            Spacer(Modifier.height(20.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("🔥", fontSize = 40.sp)
                Text(
                    "$streak",
                    fontSize = 84.sp,
                    fontWeight = FontWeight.Thin,
                    color = Palette.Glow,
                )
                Text(if (streak == 1) "day in a row" else "days in a row", color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Best ever: $best days", color = Palette.TextDim, fontSize = 13.sp)
            }

            Spacer(Modifier.height(14.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass()
                    .padding(20.dp),
            ) {
                SectionLabel("Wake score · last 7 days")
                Spacer(Modifier.height(16.dp))
                WeekBars(week.map { it.second })
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { (day, _) ->
                        val dow = LocalDate.ofEpochDay(day).dayOfWeek.value
                        Text(
                            DAY_LETTERS[dow - 1],
                            color = if (day == today) Palette.Amber else Palette.TextFaint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile("${avgSeconds}s", "avg. time to answer", Modifier.weight(1f))
                Tile("$firstTry%", "first-try answers", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile("${records.size}", "mornings logged", Modifier.weight(1f))
                Tile("$snoozesWeek", "snoozes this week", Modifier.weight(1f))
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("Badges")
            Spacer(Modifier.height(12.dp))
            badges.forEach { b ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(22.dp))
                        .alpha(if (b.unlocked) 1f else 0.5f)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .background(
                                if (b.unlocked) Palette.Amber.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.08f),
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) { Text(if (b.unlocked) b.emoji else "🔒", fontSize = 22.sp) }
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(b.title, color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(b.detail, color = Palette.TextDim, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.height(10.dp))
            AdBanner()
            Spacer(Modifier.height(130.dp))
        }
    }
}

private fun badgesFor(records: List<WakeRecord>, best: Int): List<Badge> {
    val firstTries = records.count { it.tries == 1 }
    val dailies = records.count { it.daily }
    val fast = records.any { it.seconds <= 5 }
    return listOf(
        Badge("🌅", "First sunrise", "Wake up with Daybreak once", records.isNotEmpty()),
        Badge("🐦", "Early bird", "Reach a 7-day streak", best >= 7),
        Badge("⚡", "Lightning brain", "Answer in 5 seconds or less", fast),
        Badge("🎯", "Sharp mind", "10 first-try answers ($firstTries/10)", firstTries >= 10),
        Badge("🌍", "World citizen", "Answer 30 daily questions ($dailies/30)", dailies >= 30),
        Badge("👑", "Sunrise royalty", "Reach a 30-day streak", best >= 30),
    )
}

@Composable
private fun WeekBars(scores: List<Int>) {
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(120.dp),
    ) {
        val n = scores.size
        val slot = size.width / n
        val barW = slot * 0.46f
        val radius = CornerRadius(barW / 2f, barW / 2f)
        scores.forEachIndexed { i, s ->
            val x = slot * i + (slot - barW) / 2f
            if (s <= 0) {
                drawRoundRect(
                    Color.White.copy(alpha = 0.12f),
                    topLeft = Offset(x, size.height - barW),
                    size = Size(barW, barW),
                    cornerRadius = radius,
                )
            } else {
                val h = (size.height * s / 100f).coerceAtLeast(barW)
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Palette.Glow, Palette.Amber, Palette.Peach), startY = size.height - h, endY = size.height),
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = radius,
                )
            }
        }
    }
}

@Composable
private fun Tile(value: String, caption: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .glass(RoundedCornerShape(22.dp))
            .padding(18.dp),
    ) {
        Text(value, color = Palette.Text, fontSize = 26.sp, fontWeight = FontWeight.Light)
        Text(caption, color = Palette.TextDim, fontSize = 13.sp)
    }
}
