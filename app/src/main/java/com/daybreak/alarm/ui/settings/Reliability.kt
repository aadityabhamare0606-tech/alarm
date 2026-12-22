package com.daybreak.alarm.ui.settings

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.daybreak.alarm.alarm.AlarmScheduler

/** One thing that can stop an alarm from ringing, with a one-tap fix. */
data class Check(
    val title: String,
    val detail: String,
    val ok: Boolean,
    val critical: Boolean,
    val fix: (Context) -> Unit,
)

fun reliabilityChecks(ctx: Context): List<Check> {
    val pkg = ctx.packageName
    val nm = ctx.getSystemService(NotificationManager::class.java)
    val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager

    val fullScreenOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        nm?.canUseFullScreenIntent() ?: true
    } else true

    return listOf(
        Check(
            title = "Notifications",
            detail = "Needed to show the alarm screen and wake checks.",
            ok = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
            critical = true,
        ) { c ->
            open(c, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg))
        },
        Check(
            title = "Exact alarms",
            detail = "Lets the alarm ring at the exact minute.",
            ok = AlarmScheduler.canExact(ctx),
            critical = true,
        ) { c ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                open(c, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$pkg")))
            }
        },
        Check(
            title = "Full-screen alarm",
            detail = "Shows the alarm over your lock screen.",
            ok = fullScreenOk,
            critical = true,
        ) { c ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                open(c, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$pkg")))
            }
        },
        Check(
            title = "No battery limits",
            detail = "Recommended. Some phones stop apps in the background to save battery.",
            ok = pm.isIgnoringBatteryOptimizations(pkg),
            critical = false,
        ) { c ->
            open(c, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        },
    )
}

fun criticalIssueCount(ctx: Context): Int = reliabilityChecks(ctx).count { it.critical && !it.ok }

/** Brand-specific steps for phones known to kill background apps. */
fun brandTip(): Pair<String, String>? {
    val m = Build.MANUFACTURER.lowercase()
    return when {
        m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ->
            "Xiaomi / Redmi / POCO: Settings › Apps › Manage apps › Daybreak › turn on Autostart, and set Battery saver to “No restrictions”." to "xiaomi"
        m.contains("vivo") || m.contains("iqoo") ->
            "vivo / iQOO: Settings › Battery › Background power consumption › allow Daybreak, and turn on Auto-start." to "vivo"
        m.contains("oppo") ->
            "OPPO: Settings › Apps › Daybreak › Battery usage › allow background activity and Auto launch." to "oppo"
        m.contains("realme") ->
            "realme: Settings › Apps › Daybreak › Battery usage › allow background activity and Auto launch." to "realme"
        m.contains("oneplus") ->
            "OnePlus: Settings › Apps › Daybreak › Battery usage › allow background activity." to "oneplus"
        m.contains("samsung") ->
            "Samsung: Settings › Battery › Background usage limits › add Daybreak to “Never sleeping apps”." to "samsung"
        m.contains("huawei") || m.contains("honor") ->
            "Huawei / Honor: Settings › Battery › App launch › Daybreak › Manage manually, allow all three." to "huawei"
        else -> null
    }
}

fun openUrl(ctx: Context, url: String) =
    open(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

private fun open(ctx: Context, intent: Intent) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val ok = runCatching { ctx.startActivity(intent) }.isSuccess
    if (!ok) {
        runCatching {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
