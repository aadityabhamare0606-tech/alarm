package com.daybreak.alarm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.data.Alarm
import com.daybreak.alarm.ui.components.bounceClick
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.edit.EditAlarmScreen
import com.daybreak.alarm.ui.home.HomeScreen
import com.daybreak.alarm.ui.insights.InsightsScreen
import com.daybreak.alarm.ui.settings.SettingsScreen
import com.daybreak.alarm.ui.theme.Palette

private data class Screen(val tab: Int, val edit: Alarm? = null, val isNew: Boolean = false)

@Composable
fun AppRoot() {
    var screen by remember { mutableStateOf(Screen(0)) }

    BackHandler(enabled = screen.edit != null) { screen = screen.copy(edit = null) }
    BackHandler(enabled = screen.edit == null && screen.tab != 0) { screen = Screen(0) }

    Box(Modifier.fillMaxSize().background(Palette.Ink)) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                (fadeIn(tween(280)) + scaleIn(tween(280), initialScale = 0.97f)) togetherWith fadeOut(tween(180))
            },
            label = "screen",
        ) { s ->
            when {
                s.edit != null -> EditAlarmScreen(
                    initial = s.edit,
                    isNew = s.isNew,
                    onClose = { screen = screen.copy(edit = null) },
                )
                s.tab == 0 -> HomeScreen(
                    onEdit = { alarm, isNew -> screen = screen.copy(edit = alarm, isNew = isNew) },
                    onOpenSettings = { screen = Screen(2) },
                )
                s.tab == 1 -> InsightsScreen()
                else -> SettingsScreen()
            }
        }

        if (screen.edit == null) {
            BottomBar(
                selected = screen.tab,
                onSelect = { screen = Screen(it) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val items = listOf("Alarms", "Mornings", "Settings")
    Row(
        modifier
            .navigationBarsPadding()
            .padding(horizontal = 40.dp, vertical = 14.dp)
            .fillMaxWidth()
            .height(64.dp)
            .background(Color(0xCC0B0E22), RoundedCornerShape(32.dp))
            .glass(RoundedCornerShape(32.dp), strength = 0.8f)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { i, label ->
            val active = i == selected
            Column(
                Modifier
                    .weight(1f)
                    .bounceClick { onSelect(i) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    label,
                    color = if (active) Palette.Text else Palette.TextFaint,
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier
                        .size(if (active) 6.dp else 0.dp)
                        .background(Palette.Amber, CircleShape),
                )
            }
        }
    }
}
