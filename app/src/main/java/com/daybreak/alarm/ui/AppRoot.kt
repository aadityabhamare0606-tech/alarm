package com.daybreak.alarm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.daybreak.alarm.data.Alarm
import com.daybreak.alarm.ui.edit.EditAlarmScreen
import com.daybreak.alarm.ui.home.HomeScreen
import com.daybreak.alarm.ui.insights.InsightsScreen
import com.daybreak.alarm.ui.settings.SettingsScreen
import com.daybreak.alarm.ui.settings.SetupScreen
import com.daybreak.alarm.ui.settings.criticalIssueCount
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import com.daybreak.alarm.ui.sleep.SleepScreen
import com.daybreak.alarm.ui.plan.PlanScreen
import com.daybreak.alarm.ui.theme.Palette

/** 0 = home, 1 = streak, 2 = settings, 3 = sleep, 4 = setup, 5 = early riser. Edit sits on top of home. */
private data class Screen(val page: Int, val edit: Alarm? = null, val isNew: Boolean = false)

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.createDeviceProtectedStorageContext().getSharedPreferences("setup", Context.MODE_PRIVATE) }
    // First launch, or something important is off: start on the one-screen setup.
    var screen by remember {
        mutableStateOf(Screen(if (!prefs.getBoolean("seen", false) && criticalIssueCount(ctx) > 0) 4 else 0))
    }
    val home = {
        prefs.edit().putBoolean("seen", true).apply()
        screen = Screen(0)
    }

    BackHandler(enabled = screen.edit != null || screen.page != 0) { home() }

    Box(Modifier.fillMaxSize().background(Palette.Ink)) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.97f)) togetherWith fadeOut(tween(160))
            },
            label = "screen",
        ) { s ->
            when {
                s.edit != null -> EditAlarmScreen(initial = s.edit, isNew = s.isNew, onClose = home)
                s.page == 1 -> InsightsScreen(onBack = home)
                s.page == 2 -> SettingsScreen(onBack = home, onSetup = { screen = Screen(4) })
                s.page == 3 -> SleepScreen(onBack = home)
                s.page == 4 -> SetupScreen(onDone = home)
                s.page == 5 -> PlanScreen(onBack = home)
                else -> HomeScreen(
                    onEdit = { alarm, isNew -> screen = Screen(0, alarm, isNew) },
                    onOpenSettings = { screen = Screen(2) },
                    onFix = { screen = Screen(4) },
                    onOpenPlan = { screen = Screen(5) },
                    onOpenStreak = { screen = Screen(1) },
                    onOpenSleep = { screen = Screen(3) },
                )
            }
        }
    }
}
