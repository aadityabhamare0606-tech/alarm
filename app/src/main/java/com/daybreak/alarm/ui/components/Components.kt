package com.daybreak.alarm.ui.components

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.ui.theme.Palette
import kotlinx.coroutines.delay

/** Frosted-glass surface: a soft top-lit gradient and a hairline highlight border. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(28.dp), strength: Float = 1f): Modifier =
    this
        .background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.13f * strength), Color.White.copy(alpha = 0.04f * strength)),
            ),
            shape,
        )
        .border(
            1.dp,
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.30f * strength), Color.White.copy(alpha = 0.04f * strength)),
            ),
            shape,
        )

/** Click with a springy press-in scale and a light haptic tick, no ripple. */
fun Modifier.bounceClick(enabled: Boolean = true, haptic: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, label = "press")
    val view = LocalView.current
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, enabled = enabled) {
            if (haptic) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .height(60.dp)
            .shadow(if (enabled) 18.dp else 0.dp, shape, ambientColor = Palette.Amber, spotColor = Palette.Peach)
            .background(
                if (enabled) Brush.horizontalGradient(listOf(Palette.Glow, Palette.Amber, Palette.Peach))
                else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.08f))),
                shape,
            )
            .bounceClick(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) Color(0xFF1A1206) else Palette.TextFaint,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = Palette.Text, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(54.dp)
            .glass(RoundedCornerShape(27.dp))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
fun Pill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Palette.Amber else Color.White.copy(alpha = 0.08f), label = "pill")
    val fg by animateColorAsState(if (selected) Color(0xFF1A1206) else Palette.Text, label = "pillText")
    Box(
        modifier = modifier
            .height(40.dp)
            .background(bg, RoundedCornerShape(20.dp))
            .border(1.dp, Color.White.copy(alpha = if (selected) 0f else 0.14f), RoundedCornerShape(20.dp))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Round day chip (M T W ...). */
@Composable
fun DayChip(letter: String, selected: Boolean, size: Dp = 42.dp, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Palette.Amber else Color.White.copy(alpha = 0.07f), label = "day")
    Box(
        modifier = Modifier
            .size(size)
            .background(bg, CircleShape)
            .border(1.dp, Color.White.copy(alpha = if (selected) 0f else 0.15f), CircleShape)
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letter,
            color = if (selected) Color(0xFF1A1206) else Palette.TextDim,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        )
    }
}

/** Switch whose thumb glows like a small sun when on. */
@Composable
fun GlowSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val x by animateDpAsState(if (checked) 24.dp else 3.dp, label = "thumb")
    val track by animateColorAsState(
        if (checked) Palette.Amber.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.12f),
        label = "track",
    )
    Box(
        modifier = modifier
            .size(width = 54.dp, height = 32.dp)
            .background(track, RoundedCornerShape(16.dp))
            .bounceClick { onCheckedChange(!checked) },
    ) {
        Box(
            Modifier
                .offset(x = x, y = 3.dp)
                .size(26.dp)
                .shadow(if (checked) 10.dp else 2.dp, CircleShape, ambientColor = Palette.Glow, spotColor = Palette.Glow)
                .background(
                    if (checked) Brush.radialGradient(listOf(Color.White, Palette.Glow))
                    else Brush.radialGradient(listOf(Color(0xFFE9E7F5), Color(0xFFB9B6CC))),
                    CircleShape,
                ),
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = Palette.TextFaint,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 2.sp,
    )
}

/** Row with title, optional subtitle and a switch. */
@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = Palette.TextDim, fontSize = 13.sp)
        }
        GlowSwitch(checked, onChange)
    }
}

/** Current time in millis, refreshed every [periodMs]. */
@Composable
fun rememberNow(periodMs: Long = 15_000L): State<Long> {
    val state = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(periodMs) {
        while (true) {
            state.longValue = System.currentTimeMillis()
            delay(periodMs)
        }
    }
    return state
}

/**
 * Phone tilt from the gravity sensor, smoothed, each axis in -1..1.
 * Drives the parallax and the 3D orbit so the screen feels physical.
 */
@Composable
fun rememberTilt(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(enabled) {
        if (!enabled) {
            state.value = Offset.Zero
            return@DisposableEffect onDispose { }
        }
        val sm = context.getSystemService(SensorManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var fx = 0f
        var fy = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = (-event.values[0] / 9.81f).coerceIn(-1f, 1f)
                val y = ((event.values[1] / 9.81f) - 0.75f).coerceIn(-1f, 1f)
                fx += (x - fx) * 0.08f
                fy += (y - fy) * 0.08f
                state.value = Offset(fx, fy)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sm != null && sensor != null) {
            sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose { sm?.unregisterListener(listener) }
    }
    return state
}

enum class Glyph { BACK, CLOSE, SETTINGS, PLUS, SHARE, MOON, PLAY, STOP }

/** Small hand-drawn line icon. */
@Composable
fun GlyphIcon(glyph: Glyph, modifier: Modifier = Modifier, color: Color = Palette.Text) {
    androidx.compose.foundation.Canvas(modifier.size(22.dp)) {
        val w = 2.2.dp.toPx()
        val s = size.width
        val cap = androidx.compose.ui.graphics.StrokeCap.Round
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, Offset(x1 * s, y1 * s), Offset(x2 * s, y2 * s), w, cap)
        when (glyph) {
            Glyph.BACK -> { line(0.15f, 0.5f, 0.85f, 0.5f); line(0.15f, 0.5f, 0.45f, 0.2f); line(0.15f, 0.5f, 0.45f, 0.8f) }
            Glyph.CLOSE -> { line(0.2f, 0.2f, 0.8f, 0.8f); line(0.8f, 0.2f, 0.2f, 0.8f) }
            Glyph.PLUS -> { line(0.5f, 0.12f, 0.5f, 0.88f); line(0.12f, 0.5f, 0.88f, 0.5f) }
            Glyph.SETTINGS -> {
                // three slider lines with knobs
                listOf(0.22f to 0.65f, 0.5f to 0.3f, 0.78f to 0.55f).forEach { (y, k) ->
                    line(0.1f, y, 0.9f, y)
                    drawCircle(color, radius = 3.2.dp.toPx(), center = Offset(k * s, y * s))
                }
            }
            Glyph.MOON -> {
                val moon = androidx.compose.ui.graphics.Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(Offset(s * 0.5f, s * 0.5f), s * 0.4f))
                }
                val bite = androidx.compose.ui.graphics.Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(Offset(s * 0.68f, s * 0.36f), s * 0.34f))
                }
                val crescent = androidx.compose.ui.graphics.Path().apply {
                    op(moon, bite, androidx.compose.ui.graphics.PathOperation.Difference)
                }
                drawPath(crescent, color)
            }
            Glyph.PLAY -> {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(s * 0.28f, s * 0.15f); lineTo(s * 0.88f, s * 0.5f); lineTo(s * 0.28f, s * 0.85f); close()
                }
                drawPath(p, color)
            }
            Glyph.STOP -> drawRoundRect(
                color,
                topLeft = Offset(s * 0.2f, s * 0.2f),
                size = androidx.compose.ui.geometry.Size(s * 0.6f, s * 0.6f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.1f),
            )
            Glyph.SHARE -> { line(0.5f, 0.12f, 0.5f, 0.62f); line(0.5f, 0.12f, 0.3f, 0.32f); line(0.5f, 0.12f, 0.7f, 0.32f)
                line(0.18f, 0.5f, 0.18f, 0.88f); line(0.18f, 0.88f, 0.82f, 0.88f); line(0.82f, 0.88f, 0.82f, 0.5f) }
        }
    }
}

/** Round glass button holding one icon. */
@Composable
fun IconCircle(glyph: Glyph, modifier: Modifier = Modifier, active: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier
            .size(46.dp)
            .then(if (active) Modifier.background(Palette.Amber, CircleShape) else Modifier.glass(CircleShape))
            .bounceClick(onClick = onClick)
            .semantics {
                contentDescription = when (glyph) {
                    Glyph.BACK -> "Back"
                    Glyph.CLOSE -> "Close"
                    Glyph.SETTINGS -> "Settings"
                    Glyph.MOON -> "Sleep"
                    Glyph.PLUS -> "Add"
                    Glyph.SHARE -> "Share"
                    Glyph.PLAY -> "Play"
                    Glyph.STOP -> "Stop"
                }
                role = androidx.compose.ui.semantics.Role.Button
            },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, color = if (active) Color(0xFF1A1206) else Palette.Text) }
}
