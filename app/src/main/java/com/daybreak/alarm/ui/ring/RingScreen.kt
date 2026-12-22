package com.daybreak.alarm.ui.ring

import android.app.Activity
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.Graph
import com.daybreak.alarm.ads.AdBanner
import com.daybreak.alarm.ads.Ads
import com.daybreak.alarm.alarm.AlarmService
import com.daybreak.alarm.alarm.Kind
import com.daybreak.alarm.data.MathMission
import com.daybreak.alarm.data.Mission
import com.daybreak.alarm.data.Question
import com.daybreak.alarm.data.WakeRecord
import com.daybreak.alarm.data.categoryLabel
import com.daybreak.alarm.data.dailyNumber
import com.daybreak.alarm.data.streakOf
import com.daybreak.alarm.data.wakeScore
import com.daybreak.alarm.share.MorningResult
import com.daybreak.alarm.share.ShareCard
import com.daybreak.alarm.ui.components.GhostButton
import com.daybreak.alarm.ui.components.LivingSky
import com.daybreak.alarm.ui.components.PrimaryButton
import com.daybreak.alarm.ui.components.SectionLabel
import com.daybreak.alarm.ui.components.bounceClick
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.components.rememberNow
import com.daybreak.alarm.ui.formatClock
import com.daybreak.alarm.ui.theme.ClockStyle
import com.daybreak.alarm.ui.theme.Palette
import com.daybreak.alarm.ui.timeParts
import com.google.android.gms.ads.rewarded.RewardedAd
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

private enum class Phase { RINGING, QUESTION, MORNING }

/**
 * The wake-up story: night sky + pulsing sun (ringing) → question (sky starts to dawn) →
 * morning card (full sunrise, streak, fact, share). The sunrise is the reward.
 */
@Composable
fun RingRoute(activity: Activity, alarmId: Int, onFinish: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val ring by AlarmService.ringing.collectAsState()

    val alarm = remember(alarmId) { Graph.alarms.get(alarmId) }
    // Remember why it rang: the service clears its state once the alarm stops.
    val startKind = remember { AlarmService.ringing.value?.kind ?: Kind.ALARM }
    val settings = remember { Graph.settings.settings.value }
    val today = remember { LocalDate.now().toEpochDay() }
    val dailyAvailable = alarm?.mission == Mission.QUESTION && settings.dailyDoneDay != today
    val note = remember { alarm?.note.orEmpty() }

    var phase by remember { mutableStateOf(Phase.RINGING) }
    var level by remember { mutableIntStateOf(alarm?.difficulty ?: 1) }
    val asked = remember { mutableStateListOf<Int>() }
    var question by remember { mutableStateOf<Question?>(null) }
    var isDailyQuestion by remember { mutableStateOf(false) }
    var tries by remember { mutableIntStateOf(0) }
    var wrongIndex by remember { mutableStateOf<Int?>(null) }
    var correctIndex by remember { mutableStateOf<Int?>(null) }
    var questionStart by remember { mutableLongStateOf(0L) }
    var result by remember { mutableStateOf<MorningResult?>(null) }
    var fact by remember { mutableStateOf("") }
    var score by remember { mutableIntStateOf(0) }
    var rewarded by remember { mutableStateOf<RewardedAd?>(null) }

    val snoozesUsed = ring?.snoozesUsed ?: 0
    val snoozeLimit = alarm?.snoozeLimit ?: 0
    val snoozesLeft = snoozeLimit - snoozesUsed

    // Alarm stopped elsewhere (timeout, another alarm took over) → close.
    LaunchedEffect(ring, phase, correctIndex) {
        if (ring == null && phase != Phase.MORNING && correctIndex == null) onFinish()
    }
    LaunchedEffect(snoozesLeft) {
        if (snoozeLimit > 0 && snoozesLeft <= 0) Ads.loadRewarded(ctx) { rewarded = it }
    }

    fun pickQuestion(first: Boolean) {
        var daily = false
        val q: Question = if (alarm?.mission == Mission.MATH) {
            MathMission.make(level)
        } else {
            val d = if (first && dailyAvailable) Graph.questions.daily(today) else null
            if (d != null) {
                daily = true
                d
            } else {
                Graph.questions.random(settings.categories, level, asked.toSet()) ?: MathMission.make(level)
            }
        }
        asked.add(q.id)
        isDailyQuestion = daily
        question = q
        wrongIndex = null
        correctIndex = null
        if (questionStart == 0L) questionStart = System.currentTimeMillis()
        AlarmService.send(ctx, AlarmService.ACTION_QUIET)
    }

    fun onAnswer(i: Int) {
        val q = question ?: return
        if (correctIndex != null) return
        AlarmService.send(ctx, AlarmService.ACTION_QUIET)
        tries += 1
        if (i == q.answer) {
            correctIndex = i
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            val nowMs = System.currentTimeMillis()
            val seconds = ((nowMs - questionStart) / 1000L).toInt()
            val s = wakeScore(seconds, tries, snoozesUsed)
            if (startKind != Kind.TEST) {
                Graph.stats.add(
                    WakeRecord(today, alarm?.minuteOfDay ?: 0, nowMs, seconds, tries, snoozesUsed, isDailyQuestion, s),
                )
                if (isDailyQuestion) Graph.settings.update { it.copy(dailyDoneDay = today) }
            }
            result = MorningResult(
                dayNumber = dailyNumber(today),
                timeText = formatClock(ctx, nowMs),
                tries = tries,
                seconds = seconds,
                streak = streakOf(Graph.stats.records.value, today),
                questionText = q.text,
                daily = isDailyQuestion,
            )
            fact = q.fact
            score = s
            AlarmService.send(ctx, AlarmService.ACTION_STOP)
            scope.launch {
                delay(700)
                phase = Phase.MORNING
            }
        } else {
            wrongIndex = i
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            if (tries >= 2 && level > 0) level -= 1
            scope.launch {
                delay(750)
                pickQuestion(first = false)
            }
        }
    }

    LaunchedEffect(phase) {
        if (phase == Phase.MORNING && note.isNotBlank() && startKind != Kind.TEST) {
            Graph.alarms.get(alarmId)?.let { Graph.alarms.saveOnly(it.copy(note = "")) }
        }
    }

    val skyHour by animateFloatAsState(
        targetValue = when (phase) {
            Phase.RINGING -> 5.2f
            Phase.QUESTION -> 6.1f
            Phase.MORNING -> 8.4f
        },
        animationSpec = tween(2600, easing = FastOutSlowInEasing),
        label = "dawn",
    )

    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), hourOverride = skyHour)
        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                (fadeIn(tween(400)) + slideInVertically(tween(400)) { it / 8 }) togetherWith fadeOut(tween(250))
            },
            label = "phase",
        ) { p ->
            when (p) {
                Phase.RINGING -> if (alarm?.reminder == true) ReminderContent(
                    label = alarm.label,
                    onDone = {
                        AlarmService.send(ctx, AlarmService.ACTION_STOP)
                        onFinish()
                    },
                    onLater = {
                        AlarmService.send(ctx, AlarmService.ACTION_SNOOZE)
                        onFinish()
                    },
                ) else RingingContent(
                    label = alarm?.label.orEmpty(),
                    mission = alarm?.mission ?: Mission.QUESTION,
                    dailyAvailable = dailyAvailable,
                    recheck = ring?.kind == Kind.RECHECK,
                    snoozeMinutes = alarm?.snoozeMinutes ?: 5,
                    snoozesLeft = snoozesLeft,
                    canWatchAd = rewarded != null && snoozeLimit > 0 && snoozesLeft <= 0,
                    onPrimary = {
                        if (alarm?.mission == Mission.NONE) {
                            AlarmService.send(ctx, AlarmService.ACTION_STOP)
                            if (note.isNotBlank()) phase = Phase.MORNING else onFinish()
                        } else {
                            pickQuestion(first = true)
                            phase = Phase.QUESTION
                        }
                    },
                    onSnooze = {
                        AlarmService.send(ctx, AlarmService.ACTION_SNOOZE)
                        onFinish()
                    },
                    onWatchAd = {
                        rewarded?.let { ad ->
                            Ads.showRewarded(activity, ad) {
                                AlarmService.send(ctx, AlarmService.ACTION_SNOOZE)
                                onFinish()
                            }
                        }
                    },
                )

                Phase.QUESTION -> QuestionContent(
                    question = question,
                    isDaily = isDailyQuestion,
                    dayNumber = dailyNumber(today),
                    wrongIndex = wrongIndex,
                    correctIndex = correctIndex,
                    startedAt = questionStart,
                    snoozeText = if (snoozesLeft > 0) "Snooze" else null,
                    onAnswer = { onAnswer(it) },
                    onSnooze = {
                        AlarmService.send(ctx, AlarmService.ACTION_SNOOZE)
                        onFinish()
                    },
                )

                Phase.MORNING -> MorningContent(
                    note = note,
                    planText = remember {
                        val p = Graph.plan.plan.value
                        val today = java.time.LocalDate.now().toEpochDay()
                        if (p != null && p.alarmId == alarmId) {
                            if (p.isDone(today)) "🌅 Plan complete!" else "🌅 Day ${p.dayNumber(today)} of ${com.daybreak.alarm.data.RiserPlan.DAYS} done"
                        } else null
                    },
                    wakeCheckNote = when {
                        alarm == null || !alarm.wakeCheck || alarm.oneShot || startKind == Kind.RECHECK -> null
                        startKind == Kind.TEST -> "Wake check in 30 sec"
                        else -> "Wake check in ${settings.wakeCheckMin} min"
                    },
                    result = result,
                    fact = fact,
                    score = score,
                    onShare = { result?.let { ShareCard.share(ctx, it) } },
                    onDone = onFinish,
                )
            }
        }
    }
}

@Composable
private fun RingingContent(
    label: String,
    mission: Mission,
    dailyAvailable: Boolean,
    recheck: Boolean,
    snoozeMinutes: Int,
    snoozesLeft: Int,
    canWatchAd: Boolean,
    onPrimary: () -> Unit,
    onSnooze: () -> Unit,
    onWatchAd: () -> Unit,
) {
    val ctx = LocalContext.current
    val now by rememberNow(1_000L)
    val t = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalTime()
    val (clock, ampm) = timeParts(ctx, t.hour, t.minute)
    val pulse = rememberInfiniteTransition(label = "sun")
    val s by pulse.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sunScale",
    )

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(56.dp))
        if (recheck) {
            Text("Still asleep?", color = Palette.Rose, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(clock, style = ClockStyle.copy(fontSize = 96.sp))
            if (ampm.isNotEmpty()) {
                Text(ampm, color = Palette.TextDim, fontSize = 22.sp, modifier = Modifier.padding(start = 6.dp, bottom = 22.dp))
            }
        }
        if (label.isNotBlank()) {
            Text(label, color = Palette.TextDim, fontSize = 20.sp)
        }
        val why = remember { com.daybreak.alarm.Graph.settings.settings.value.why }
        val personal = remember { personalLine() }
        if (why.isNotBlank()) {
            Spacer(Modifier.height(20.dp))
            Text(
                "“$why”",
                color = Palette.Glow,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                lineHeight = 30.sp,
            )
        }
        if (personal != null) {
            Spacer(Modifier.height(10.dp))
            Text(personal, color = Palette.TextDim, fontSize = 15.sp, textAlign = TextAlign.Center)
        }

        Spacer(Modifier.weight(1f))
        Canvas(Modifier.size(200.dp)) {
            val r = size.minDimension / 2f * 0.55f * s
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                Brush.radialGradient(listOf(Palette.Amber.copy(alpha = 0.55f), Color.Transparent), c, size.minDimension / 2f),
                radius = size.minDimension / 2f,
                center = c,
            )
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFFFF8E1), Color(0xFFFFD27A), Color(0xFFFF9A4D)),
                    c + Offset(-r * 0.35f, -r * 0.35f),
                    r * 1.5f,
                ),
                radius = r,
                center = c,
            )
        }
        Spacer(Modifier.weight(1f))

        PrimaryButton(
            text = if (mission == Mission.NONE) "Stop" else "I'm up",
            modifier = Modifier.fillMaxWidth(),
            onClick = onPrimary,
        )
        Spacer(Modifier.height(12.dp))
        when {
            snoozesLeft > 0 -> GhostButton("Snooze $snoozeMinutes min", Modifier.fillMaxWidth(), onClick = onSnooze)
            canWatchAd -> GhostButton("Snooze · ad", Modifier.fillMaxWidth(), color = Palette.TextDim, onClick = onWatchAd)
            else -> Spacer(Modifier.height(54.dp))
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun ReminderContent(label: String, onDone: () -> Unit, onLater: () -> Unit) {
    val ctx = LocalContext.current
    val now by rememberNow(1_000L)
    val pulse = rememberInfiniteTransition(label = "bell")
    val tilt by pulse.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(tween(220), RepeatMode.Reverse),
        label = "bellTilt",
    )
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Text("🔔", fontSize = 72.sp, modifier = Modifier.rotate(tilt))
        Spacer(Modifier.height(28.dp))
        Text(
            label.ifBlank { "Reminder" },
            color = Palette.Text,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(formatClock(ctx, now), color = Palette.TextDim, fontSize = 18.sp)
        Spacer(Modifier.weight(1.3f))
        PrimaryButton("Done", Modifier.fillMaxWidth(), onClick = onDone)
        Spacer(Modifier.height(12.dp))
        GhostButton("Later · 10 min", Modifier.fillMaxWidth(), onClick = onLater)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun QuestionContent(
    question: Question?,
    isDaily: Boolean,
    dayNumber: Long,
    wrongIndex: Int?,
    correctIndex: Int?,
    startedAt: Long,
    snoozeText: String?,
    onAnswer: (Int) -> Unit,
    onSnooze: () -> Unit,
) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(wrongIndex) {
        if (wrongIndex != null) {
            repeat(3) {
                shake.animateTo(14f, tween(45))
                shake.animateTo(-14f, tween(45))
            }
            shake.animateTo(0f, tween(45))
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(64.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(shake.value.roundToInt(), 0) }
                .glass()
                .padding(24.dp),
        ) {
            Text(
                question?.text.orEmpty(),
                color = Palette.Text,
                fontSize = 25.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(20.dp))
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            question?.options?.forEachIndexed { i, text ->
                OptionButton(
                    text = text,
                    state = when {
                        i == correctIndex -> OptionState.CORRECT
                        i == wrongIndex -> OptionState.WRONG
                        else -> OptionState.NORMAL
                    },
                    onClick = { onAnswer(i) },
                )
            }
        }

        Spacer(Modifier.weight(1f))
        Text(
            if (wrongIndex != null) "Try another" else "",
            color = if (wrongIndex != null) Palette.Rose else Palette.TextFaint,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (snoozeText != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                snoozeText,
                color = Palette.TextDim,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceClick(onClick = onSnooze)
                    .padding(10.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

private enum class OptionState { NORMAL, WRONG, CORRECT }

@Composable
private fun OptionButton(text: String, state: OptionState, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val bg by animateColorAsState(
        when (state) {
            OptionState.NORMAL -> Color.White.copy(alpha = 0.09f)
            OptionState.WRONG -> Palette.Rose.copy(alpha = 0.35f)
            OptionState.CORRECT -> Palette.Mint.copy(alpha = 0.40f)
        },
        label = "option",
    )
    val border = when (state) {
        OptionState.NORMAL -> Color.White.copy(alpha = 0.16f)
        OptionState.WRONG -> Palette.Rose
        OptionState.CORRECT -> Palette.Mint
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(62.dp)
            .background(bg, shape)
            .border(1.dp, border, shape)
            .bounceClick(onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, color = Palette.Text, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun MorningContent(
    note: String,
    planText: String?,
    wakeCheckNote: String?,
    result: MorningResult?,
    fact: String,
    score: Int,
    onShare: () -> Unit,
    onDone: () -> Unit,
) {
    val streakTarget = result?.streak ?: 0
    var shown by remember { mutableIntStateOf((streakTarget - 1).coerceAtLeast(0)) }
    LaunchedEffect(streakTarget) {
        delay(900)
        shown = streakTarget
    }
    val streak by animateIntAsState(shown, tween(900), label = "streak")

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(64.dp))
        Text("Good morning", color = Palette.Text, fontSize = 36.sp, fontWeight = FontWeight.SemiBold)

        if (note.isNotBlank()) {
            Spacer(Modifier.height(24.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(listOf(Palette.Amber.copy(alpha = 0.32f), Palette.Peach.copy(alpha = 0.18f))),
                        RoundedCornerShape(24.dp),
                    )
                    .border(1.dp, Palette.Amber.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("📝", fontSize = 26.sp)
                Text(
                    note,
                    color = Palette.Text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 14.dp),
                )
            }
        }

        if (planText != null) {
            Spacer(Modifier.height(16.dp))
            Text(
                planText,
                color = Palette.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .background(Palette.Amber.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        if (result != null) {
            Spacer(Modifier.height(24.dp))
            TimeWonBlock()
        }

        if (result != null && streakTarget > 0) {
            Spacer(Modifier.height(28.dp))
            Text("🔥", fontSize = 48.sp)
            Text("$streak", fontSize = 80.sp, fontWeight = FontWeight.Thin, color = Palette.Glow)
            Text(if (streakTarget == 1) "day" else "days", color = Palette.TextDim, fontSize = 16.sp)
        }

        if (fact.isNotBlank()) {
            Spacer(Modifier.height(28.dp))
            Text(
                fact,
                color = Palette.Text,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .glass()
                    .padding(20.dp),
            )
        }

        if (wakeCheckNote != null) {
            Spacer(Modifier.height(16.dp))
            Text("⏰ $wakeCheckNote", color = Palette.Glow, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }

        Spacer(Modifier.height(32.dp))
        PrimaryButton("Done", Modifier.fillMaxWidth(), onClick = onDone)
        if (result != null && com.daybreak.alarm.Graph.isUnlocked(LocalContext.current)) Text(
            "Share",
            color = Palette.TextDim,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .bounceClick(onClick = onShare)
                .padding(16.dp),
        )
        Spacer(Modifier.height(8.dp))
        AdBanner()
        Spacer(Modifier.height(24.dp))
    }
}


/** A fact from your own mornings, not a quote. Null when there is nothing true to say yet. */
private fun personalLine(): String? {
    val today = java.time.LocalDate.now().toEpochDay()
    val s = Graph.settings.settings.value
    val records = Graph.stats.records.value
    val wins = Graph.stats.wins.value
    val streak = streakOf(records, today)
    val month = com.daybreak.alarm.data.TimeWon.thisMonth(records, s.baselineMin)
    return when {
        s.why.isNotBlank() && (today - 1) in wins -> "Yesterday you did it. Again today?"
        streak >= 2 -> "🔥 $streak days in a row. Don't break it."
        month >= 60 -> "${com.daybreak.alarm.data.TimeWon.format(month)} won this month"
        else -> null
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TimeWonBlock() {
    val settings by Graph.settings.settings.collectAsState()
    val records by Graph.stats.records.collectAsState()
    val ctx = LocalContext.current
    if (settings.baselineMin < 0) {
        // One tap, asked once: lets us show real time won from tomorrow.
        Text("Before Daybreak, you woke up at…", color = Palette.TextDim, fontSize = 15.sp)
        Spacer(Modifier.height(10.dp))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            listOf(7 * 60, 7 * 60 + 30, 8 * 60, 8 * 60 + 30, 9 * 60, 10 * 60).forEach { m ->
                com.daybreak.alarm.ui.components.Pill(formatClock(ctx, java.time.LocalTime.of(m / 60, m % 60)), false) {
                    Graph.settings.update { it.copy(baselineMin = m) }
                }
            }
        }
        return
    }
    val won = com.daybreak.alarm.data.TimeWon
    val todayMin = won.gained(won.wokeMinute(System.currentTimeMillis()), settings.baselineMin)
    val month = won.thisMonth(records, settings.baselineMin)
    if (todayMin > 0) {
        Text("+${won.format(todayMin)}", fontSize = 52.sp, fontWeight = FontWeight.Thin, color = Palette.Amber)
        Text("won today", color = Palette.TextDim, fontSize = 15.sp)
    }
    if (month > 0) {
        Spacer(Modifier.height(6.dp))
        Text(
            listOfNotNull("${won.format(month)} this month", won.worth(month, settings.why)).joinToString("  "),
            color = Palette.Text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
