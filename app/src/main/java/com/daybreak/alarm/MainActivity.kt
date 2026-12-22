package com.daybreak.alarm

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.daybreak.alarm.ads.Ads
import com.daybreak.alarm.ui.AppRoot
import com.daybreak.alarm.ui.theme.DaybreakTheme

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        // Self-heal: make sure every enabled alarm is registered with the system.
        Graph.plan.sync(Graph.alarms)
        Graph.alarms.rescheduleAll()
        androidx.core.app.NotificationManagerCompat.from(this).cancel(com.daybreak.alarm.alarm.Notifications.BACKUP_ID)
        Ads.gatherConsentAndInit(this)

        setContent {
            DaybreakTheme {
                AppRoot()
            }
        }
    }
}
