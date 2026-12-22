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
import com.daybreak.alarm.ui.components.Glyph
import com.daybreak.alarm.ui.components.IconCircle
import com.daybreak.alarm.ui.components.LivingSky
import com.daybreak.alarm.ui.components.SectionLabel
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.components.rememberTilt
import com.daybreak.alarm.ui.theme.Palette
import java.time.LocalDate

private data class Badge(val emoji: String, val title: String, val detail: String, val unlocked: Boolean)

@Composable
fun InsightsScreen(onBack: () -> Unit) {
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
            Spacer(Modifier.height(12.dp))
            IconCircle(Glyph.BACK, onClick = onBack)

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
                Text(if (streak == 1) "day" else "days", color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Best $best", color = Palette.TextDim, fontSize = 13.sp)
            }

            WonCard()

            Spacer(Modifier.height(14.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass()
                    .padding(20.dp),
            ) {
                SectionLabel("This week")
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

            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                badges.forEach { b ->
                    Box(
                        Modifier
                            .size(48.dp)
                            .alpha(if (b.unlocked) 1f else 0.35f)
                            .background(
                                if (b.unlocked) Palette.Amber.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.08f),
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) { Text(if (b.unlocked) b.emoji else "🔒", fontSize = 22.sp) }
                }
            }
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.height(10.dp))
            AdBanner()
            Spacer(Modifier.height(40.dp))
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


/** Time won + mornings used: the progress that matters, in your own numbers. */
@Composable
private fun WonCard() {
    val settings by com.daybreak.alarm.Graph.settings.settings.collectAsState()
    val records by com.daybreak.alarm.Graph.stats.records.collectAsState()
    val wins by com.daybreak.alarm.Graph.stats.wins.collectAsState()
    val won = com.daybreak.alarm.data.TimeWon
    val total = won.total(records, settings.baselineMin)
    if (total <= 0 && wins.isEmpty()) return
    Spacer(Modifier.height(14.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .glass()
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("⏱ ${won.format(total)}", color = Palette.Amber, fontSize = 28.sp, fontWeight = FontWeight.Light)
            Text(
                listOfNotNull("won", won.worth(total, settings.why)).joinToString(" "),
                color = Palette.TextDim,
                fontSize = 13.sp,
            )
        }
        if (wins.isNotEmpty()) {
            Column(horizontalAlignment = Alignment.End) {
                Text("✓ ${wins.size}", color = Palette.Mint, fontSize = 28.sp, fontWeight = FontWeight.Light)
                Text(settings.why.ifBlank { "mornings used" }, color = Palette.TextDim, fontSize = 13.sp)
            }
        }
    }
}
