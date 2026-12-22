package com.daybreak.alarm.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.daybreak.alarm.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class SkyKey(val hour: Float, val top: Color, val bottom: Color)

/** Sky colours through a real day: night, dawn, day, golden hour, dusk. */
private val SKY = listOf(
    SkyKey(0f, Color(0xFF03040C), Color(0xFF0B1030)),
    SkyKey(4.5f, Color(0xFF05071A), Color(0xFF1A1A45)),
    SkyKey(6f, Color(0xFF2A2560), Color(0xFFFF8A65)),
    SkyKey(7.5f, Color(0xFF3B6FD0), Color(0xFFFFD3A0)),
    SkyKey(10f, Color(0xFF2E7BE8), Color(0xFF9ED4FF)),
    SkyKey(15f, Color(0xFF2C74E0), Color(0xFFA8DAFF)),
    SkyKey(17.5f, Color(0xFF3A5FC8), Color(0xFFFFC08A)),
    SkyKey(18.8f, Color(0xFF35195E), Color(0xFFFF7A7A)),
    SkyKey(20f, Color(0xFF120E36), Color(0xFF3A2A6E)),
    SkyKey(22f, Color(0xFF05071A), Color(0xFF141A3D)),
    SkyKey(24f, Color(0xFF03040C), Color(0xFF0B1030)),
)

fun skyAt(hour: Float): Pair<Color, Color> {
    val h = ((hour % 24f) + 24f) % 24f
    for (i in 0 until SKY.size - 1) {
        val a = SKY[i]
        val b = SKY[i + 1]
        if (h >= a.hour && h <= b.hour) {
            val f = if (b.hour == a.hour) 0f else (h - a.hour) / (b.hour - a.hour)
            return lerp(a.top, b.top, f) to lerp(a.bottom, b.bottom, f)
        }
    }
    return SKY[0].top to SKY[0].bottom
}

fun nightFactor(hour: Float): Float {
    val h = ((hour % 24f) + 24f) % 24f
    return when {
        h < 4.5f -> 1f
        h < 6.5f -> 1f - (h - 4.5f) / 2f
        h < 18.5f -> 0f
        h < 20.5f -> (h - 18.5f) / 2f
        else -> 1f
    }
}

fun isDaytime(hour: Float): Boolean {
    val h = ((hour % 24f) + 24f) % 24f
    return h >= 6f && h < 18.5f
}

fun hourOf(epochMs: Long): Float {
    val t = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalTime()
    return t.hour + t.minute / 60f
}

private data class Star(val x: Float, val y: Float, val r: Float, val phase: Float)

/**
 * Full-screen animated sky that matches the real time of day: gradient, twinkling stars at
 * night, drifting light blobs and two parallax hill layers that move with the phone's tilt.
 */
@Composable
fun LivingSky(
    modifier: Modifier = Modifier,
    tilt: Offset = Offset.Zero,
    dim: Float = 0f,
    hourOverride: Float? = null,
) {
    val now by rememberNow(30_000L)
    val hour = hourOverride ?: hourOf(now)
    val infinite = rememberInfiniteTransition(label = "sky")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(40_000, easing = LinearEasing)),
        label = "skyTime",
    )
    val stars = remember {
        val r = Random(7)
        List(110) { Star(r.nextFloat(), r.nextFloat() * 0.75f, 0.6f + r.nextFloat() * 1.6f, r.nextFloat()) }
    }

    Canvas(modifier) {
        val (top, bottom) = skyAt(hour)
        drawRect(Brush.verticalGradient(listOf(top, lerp(top, bottom, 0.55f), bottom)))

        val px = tilt.x * 10.dp.toPx()
        val py = tilt.y * 10.dp.toPx()
        val tau = (2.0 * PI).toFloat()

        val night = nightFactor(hour)
        if (night > 0.01f) {
            for (s in stars) {
                val twinkle = 0.5f + 0.5f * sin((t * 6f + s.phase) * tau)
                drawCircle(
                    color = Color.White.copy(alpha = (night * (0.25f + 0.75f * twinkle)).coerceIn(0f, 1f)),
                    radius = s.r.dp.toPx() * 0.6f,
                    center = Offset(s.x * size.width + px * 0.4f, s.y * size.height + py * 0.4f),
                )
            }
        }

        val blobColors = listOf(lerp(bottom, Palette.Peach, 0.35f), lerp(top, Palette.Sky, 0.3f), lerp(bottom, Palette.Rose, 0.25f))
        for (i in 0..2) {
            val angle = (t + i / 3f) * tau
            val c = Offset(
                size.width * (0.2f + 0.3f * i) + cos(angle) * 40.dp.toPx() + px * 0.8f,
                size.height * (0.22f + 0.16f * i) + sin(angle) * 30.dp.toPx() + py * 0.8f,
            )
            val r = size.width * 0.6f
            drawCircle(
                brush = Brush.radialGradient(listOf(blobColors[i].copy(alpha = 0.26f), Color.Transparent), center = c, radius = r),
                radius = r,
                center = c,
            )
        }

        drawHill(size.height * 0.86f, 22.dp.toPx(), 1.3f, 0.6f, lerp(bottom, Palette.Ink, 0.55f).copy(alpha = 0.85f), px * 1.2f)
        drawHill(size.height * 0.93f, 16.dp.toPx(), 2.1f, 2.0f, Palette.Ink.copy(alpha = 0.94f), px * 2f)

        if (dim > 0f) drawRect(Color.Black.copy(alpha = dim.coerceIn(0f, 1f)))
    }
}

private fun DrawScope.drawHill(baseY: Float, amp: Float, freq: Float, phase: Float, color: Color, shift: Float) {
    val tau = (2.0 * PI).toFloat()
    fun yAt(x: Float): Float {
        val u = (x + shift) / size.width
        return baseY + amp * sin((u * freq + phase) * tau) + amp * 0.4f * sin((u * freq * 2.7f + phase * 1.7f) * tau)
    }
    val path = Path()
    path.moveTo(0f, size.height)
    path.lineTo(0f, yAt(0f))
    var x = 0f
    while (x <= size.width) {
        path.lineTo(x, yAt(x))
        x += 6f
    }
    path.lineTo(size.width, yAt(size.width))
    path.lineTo(size.width, size.height)
    path.close()
    drawPath(path, color)
}
