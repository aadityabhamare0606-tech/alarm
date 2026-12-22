package com.daybreak.alarm.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class P3(val x: Float, val y: Float, val z: Float, val f: Float) {
    val offset: Offset get() = Offset(x, y)
}

/**
 * "Orbit of your day": a 24-hour ring drawn in real 3D perspective around a glowing sun (or
 * moon at night). NOW always sits at the front; your alarms are beads on the ring and the
 * stretch until the next alarm glows amber. Tilt the phone or drag sideways to spin it.
 */
@Composable
fun OrbitHero(
    modifier: Modifier,
    nowMs: Long,
    alarmMinutes: List<Int>,
    nextMinute: Int?,
    tilt: Offset,
) {
    val time = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalTime()
    val nowMin = time.hour * 60f + time.minute + time.second / 60f
    val day = isDaytime(nowMin / 60f)

    val measurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    val spin = remember { Animatable(0f) }
    val infinite = rememberInfiniteTransition(label = "orbit")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulse",
    )
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16_000, easing = LinearEasing)),
        label = "drift",
    )
    val labelStyle = TextStyle(fontSize = 10.sp, color = Palette.TextDim, letterSpacing = 1.sp, fontWeight = FontWeight.Medium)

    Canvas(
        modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = { scope.launch { spin.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 40f)) } },
                onDragCancel = { scope.launch { spin.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 40f)) } },
            ) { change, dragAmount ->
                change.consume()
                scope.launch { spin.snapTo(spin.value + dragAmount / 220f) }
            }
        },
    ) {
        val tau = (2.0 * PI).toFloat()
        val cx = size.width / 2f
        val cy = size.height * 0.5f
        val r = min(size.width, size.height) * 0.44f
        val pitch = ((62f + tilt.y * 14f) * PI / 180.0).toFloat()
        val yaw = spin.value + tilt.x * 0.45f + sin(drift * tau) * 0.06f
        val cam = r * 4f

        fun proj(minute: Float, radius: Float = r): P3 {
            val theta = ((minute - nowMin) / 1440f) * tau + yaw
            val x = radius * sin(theta)
            val z0 = -radius * cos(theta)
            val y = -z0 * sin(pitch)
            val z = z0 * cos(pitch)
            val f = cam / (cam + z)
            return P3(cx + x * f, cy + y * f, z, f)
        }

        fun depthAlpha(z: Float): Float = (0.6f - z / (r * 2f)).coerceIn(0.1f, 1f)

        fun forward(m: Float): Float = (((m - nowMin) % 1440f) + 1440f) % 1440f
        val nextForward = nextMinute?.let { forward(it.toFloat()) }
        fun inSleepWindow(m: Float): Boolean = nextForward != null && forward(m) <= nextForward

        fun ringColor(m: Float): Color {
            val hod = ((((m % 1440f) + 1440f) % 1440f) / 60f)
            return if (hod >= 6f && hod < 18.5f) Palette.Glow else Palette.Sky
        }

        val n = 180
        fun drawRing(front: Boolean) {
            for (i in 0 until n) {
                val m0 = nowMin + i * 1440f / n
                val m1 = m0 + 1440f / n
                val p0 = proj(m0)
                val p1 = proj(m1)
                val zMid = (p0.z + p1.z) / 2f
                if ((zMid < 0f) != front) continue
                val a = depthAlpha(zMid)
                val hot = inSleepWindow(m0)
                val color = if (hot) Palette.Amber else ringColor(m0)
                if (hot) {
                    drawLine(
                        color.copy(alpha = a * 0.22f), p0.offset, p1.offset,
                        strokeWidth = 14.dp.toPx() * p0.f, cap = StrokeCap.Round,
                    )
                }
                drawLine(
                    color.copy(alpha = a * (if (hot) 1f else 0.5f)), p0.offset, p1.offset,
                    strokeWidth = (if (hot) 4.5.dp else 2.dp).toPx() * p0.f, cap = StrokeCap.Round,
                )
            }
            for (h in 0 until 24) {
                val p = proj(h * 60f)
                if ((p.z < 0f) != front) continue
                val major = h % 6 == 0
                drawCircle(
                    Color.White.copy(alpha = depthAlpha(p.z) * (if (major) 0.9f else 0.45f)),
                    radius = (if (major) 3.dp else 1.6.dp).toPx() * p.f,
                    center = p.offset,
                )
            }
        }

        // Back half of the ring, then the orb, then the front half (correct occlusion).
        drawRing(front = false)

        val orbR = r * 0.36f
        val oc = Offset(cx - tilt.x * 8.dp.toPx(), cy - r * 0.06f - tilt.y * 6.dp.toPx())
        val glowColor = if (day) Palette.Amber else Palette.Sky
        drawCircle(
            brush = Brush.radialGradient(listOf(glowColor.copy(alpha = 0.45f), Color.Transparent), center = oc, radius = orbR * 2.6f),
            radius = orbR * 2.6f,
            center = oc,
        )
        val body = if (day) {
            listOf(Color(0xFFFFF8E1), Color(0xFFFFD27A), Color(0xFFFF9A4D))
        } else {
            listOf(Color(0xFFFFFFFF), Color(0xFFD6DDFF), Color(0xFF8790CF))
        }
        drawCircle(
            brush = Brush.radialGradient(body, center = oc + Offset(-orbR * 0.35f, -orbR * 0.35f), radius = orbR * 1.5f),
            radius = orbR,
            center = oc,
        )
        if (!day) {
            val crater = Color(0xFF6E76B5).copy(alpha = 0.22f)
            drawCircle(crater, orbR * 0.18f, oc + Offset(orbR * 0.25f, -orbR * 0.1f))
            drawCircle(crater, orbR * 0.11f, oc + Offset(-orbR * 0.3f, orbR * 0.32f))
            drawCircle(crater, orbR * 0.08f, oc + Offset(orbR * 0.05f, orbR * 0.45f))
        }
        drawCircle(Color.White.copy(alpha = 0.25f), orbR, oc, style = Stroke(1.dp.toPx()))

        drawRing(front = true)

        // Alarm beads, far ones first.
        val beads = alarmMinutes.map { it to proj(it.toFloat()) }.sortedByDescending { it.second.z }
        for ((minute, p) in beads) {
            val a = depthAlpha(p.z)
            val isNext = minute == nextMinute
            val s = (if (isNext) 7.dp else 5.dp).toPx() * p.f
            drawCircle(
                brush = Brush.radialGradient(listOf(Palette.Amber.copy(alpha = 0.7f * a), Color.Transparent), center = p.offset, radius = s * 3.2f),
                radius = s * 3.2f,
                center = p.offset,
            )
            drawCircle(Palette.Glow.copy(alpha = a), s, p.offset)
            if (isNext) {
                drawCircle(
                    Palette.Amber.copy(alpha = (1f - pulse) * 0.85f * a),
                    radius = s * (1f + pulse * 2.4f),
                    center = p.offset,
                    style = Stroke(2.dp.toPx()),
                )
            }
        }

        // NOW marker at the front.
        val nowP = proj(nowMin)
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.8f), Color.Transparent), center = nowP.offset, radius = 22.dp.toPx()),
            radius = 22.dp.toPx(),
            center = nowP.offset,
        )
        drawCircle(Color.White, 6.dp.toPx(), nowP.offset)
        val nowLayout = measurer.measure("NOW", labelStyle.copy(color = Palette.Text))
        drawText(nowLayout, topLeft = Offset(nowP.x - nowLayout.size.width / 2f, nowP.y + 12.dp.toPx()))

        // Hour labels just outside the ring.
        val labels = mapOf(0 to "12 AM", 6 to "6 AM", 12 to "12 PM", 18 to "6 PM")
        for ((h, text) in labels) {
            val p = proj(h * 60f, r * 1.17f)
            val layout = measurer.measure(text, labelStyle)
            drawText(
                layout,
                topLeft = Offset(p.x - layout.size.width / 2f, p.y - layout.size.height / 2f),
                alpha = depthAlpha(p.z),
            )
        }
    }
}
