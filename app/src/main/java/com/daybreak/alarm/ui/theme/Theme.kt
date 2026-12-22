package com.daybreak.alarm.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Palette {
    val Ink = Color(0xFF05060F)
    val Night = Color(0xFF0B1030)
    val Amber = Color(0xFFFFB347)
    val Peach = Color(0xFFFF8A65)
    val Glow = Color(0xFFFFE3A3)
    val Sky = Color(0xFF8EC5FF)
    val Mint = Color(0xFF5BE7A9)
    val Rose = Color(0xFFFF6B8B)
    val Text = Color(0xFFF7F5FF)
    val TextDim = Color(0xB3F7F5FF)
    val TextFaint = Color(0x73F7F5FF)
}

/** Big clock digits: thin weight, tabular numbers so they don't jump while ticking. */
val ClockStyle = TextStyle(
    fontWeight = FontWeight.Thin,
    letterSpacing = (-2).sp,
    fontFeatureSettings = "tnum",
    color = Palette.Text,
)

private val colors = darkColorScheme(
    primary = Palette.Amber,
    onPrimary = Color(0xFF1A1206),
    secondary = Palette.Sky,
    onSecondary = Color(0xFF06121F),
    tertiary = Palette.Mint,
    background = Palette.Ink,
    onBackground = Palette.Text,
    surface = Color(0xFF0E1226),
    onSurface = Palette.Text,
    surfaceVariant = Color(0xFF1A1F3D),
    onSurfaceVariant = Palette.TextDim,
    error = Palette.Rose,
)

private val typography = Typography(
    displayLarge = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Thin, letterSpacing = (-2).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.sp),
)

@Composable
fun DaybreakTheme(content: @Composable () -> Unit) {
    val d = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides
            androidx.compose.ui.unit.Density(d.density, d.fontScale.coerceIn(0.85f, 1.25f)),
    ) {
        MaterialTheme(colorScheme = colors, typography = typography, content = content)
    }
}
