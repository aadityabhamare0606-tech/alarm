package com.daybreak.alarm.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.daybreak.alarm.ui.components.LivingSky
import com.daybreak.alarm.ui.components.PrimaryButton
import com.daybreak.alarm.ui.components.bounceClick
import com.daybreak.alarm.ui.components.glass
import com.daybreak.alarm.ui.theme.Palette
import kotlinx.coroutines.delay

/**
 * One screen, one "Allow all" button. Android has no single dialog for everything, so the button
 * opens each missing permission in turn and moves to the next one as soon as the user comes back.
 */
@Composable
fun SetupScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val checks = remember(refresh) { reliabilityChecks(ctx) }
    val missing = checks.filter { !it.ok }

    var running by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(setOf<String>()) }

    fun notificationsGranted() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    var pausedSinceLaunch by remember { mutableStateOf(false) }
    var notifAsked by remember { mutableStateOf(false) }

    lateinit var next: () -> Unit
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refresh++
        // If a dialog was shown, the screen will resume and move on by itself.
        // If Android answered instantly (already denied), move on now.
        if (!pausedSinceLaunch) next()
    }

    next = next@{
        val todo = reliabilityChecks(ctx).filter { !it.ok && it.title !in attempted }
        val c = todo.firstOrNull()
        if (c == null) {
            running = false
            refresh++
            return@next
        }
        attempted = attempted + c.title
        if (c.title == "Notifications" && !notificationsGranted() && !notifAsked) {
            notifAsked = true
            pausedSinceLaunch = false
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            c.fix(ctx)
        }
    }

    // Coming back from a settings screen: refresh and open the next one.
    val owner = LocalLifecycleOwner.current
    var resumed by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_PAUSE) pausedSinceLaunch = true
            if (e == Lifecycle.Event.ON_RESUME) resumed++
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(resumed) {
        refresh++
        if (running) {
            delay(450) // let the system settle after returning
            next()
        }
    }

    val allSet = missing.isEmpty()

    Box(Modifier.fillMaxSize()) {
        LivingSky(Modifier.fillMaxSize(), hourOverride = 6.2f)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(64.dp))
            Text(if (allSet) "☀" else "⏰", fontSize = 56.sp)
            Spacer(Modifier.height(16.dp))
            Text(
                if (allSet) "All set" else "Make sure it rings",
                color = Palette.Text,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (allSet) "Your alarm will ring." else "Tap Allow on each screen, then go back.",
                color = Palette.TextDim,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(32.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass()
                    .animateContentSize()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                checks.forEach { c ->
                    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(26.dp)
                                .background(if (c.ok) Palette.Mint else Color.White.copy(alpha = 0.1f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (c.ok) Text("✓", color = Color(0xFF0B2A1C), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            c.title,
                            color = if (c.ok) Palette.TextDim else Palette.Text,
                            fontSize = 17.sp,
                            modifier = Modifier.padding(start = 16.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(32.dp))
            if (allSet) {
                PrimaryButton("Done", Modifier.fillMaxWidth(), onClick = onDone)
            } else {
                PrimaryButton(
                    if (running) "${checks.size - missing.size + 1} of ${checks.size}…" else "Allow all",
                    Modifier.fillMaxWidth(),
                ) {
                    running = true
                    attempted = emptySet()
                    next()
                }
                Text(
                    "Later",
                    color = Palette.TextDim,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .bounceClick(onClick = onDone)
                        .padding(16.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
