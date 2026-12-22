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

    val prefs = ctx.createDeviceProtectedStorageContext().getSharedPreferences("setup", Context.MODE_PRIVATE)
    val brand = brandKey()
    val extra = mutableListOf<Check>()
    if (brand in AUTOSTART.keys) {
        extra += Check(
            title = "Auto-start",
            detail = "Lets alarms come back after a restart.",
            ok = prefs.getBoolean("autostart", false),
            critical = true,
        ) { c ->
            prefs.edit().putBoolean("autostart", true).apply()
            openFirst(c, AUTOSTART.getValue(brand).map { (p, a) -> Intent().setClassName(p, a) })
        }
    }
    if (brand == "xiaomi") {
        // MIUI / HyperOS hide two key switches under "Other permissions".
        extra += Check(
            title = "Pop-ups & lock screen",
            detail = "Shows the alarm screen while the phone is locked.",
            ok = prefs.getBoolean("miui_popup", false),
            critical = true,
        ) { c ->
            prefs.edit().putBoolean("miui_popup", true).apply()
            openFirst(
                c,
                listOf(
                    Intent("miui.intent.action.APP_PERM_EDITOR")
                        .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                        .putExtra("extra_pkgname", pkg),
                    Intent("miui.intent.action.APP_PERM_EDITOR")
                        .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.AppPermissionsEditorActivity")
                        .putExtra("extra_pkgname", pkg),
                ),
            )
        }
    }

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
            title = "Exact time",
            detail = "Lets the alarm ring at the exact minute.",
            ok = AlarmScheduler.canExact(ctx),
            critical = true,
        ) { c ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                open(c, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$pkg")))
            }
        },
        Check(
            title = "Lock screen",
            detail = "Shows the alarm over your lock screen.",
            ok = fullScreenOk,
            critical = true,
        ) { c ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                open(c, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$pkg")))
            }
        },
        Check(
            title = "Battery",
            detail = "Recommended. Some phones stop apps in the background to save battery.",
            ok = pm.isIgnoringBatteryOptimizations(pkg),
            critical = false,
        ) { c ->
            // One-tap "Allow" dialog; falls back to the full list if a phone doesn't support it.
            val ok = runCatching {
                c.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$pkg"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.isSuccess
            if (!ok) open(c, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        },
    ) + extra
}

/** Phone makers that block apps from starting in the background unless the user allows it. */
private val AUTOSTART: Map<String, List<Pair<String, String>>> = mapOf(
    "xiaomi" to listOf(
        "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
    ),
    "oppo" to listOf(
        "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
        "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
        "com.coloros.safecenter" to "com.coloros.privacypermissionsentry.PermissionTopActivity",
    ),
    "vivo" to listOf(
        "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
        "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
    ),
    "huawei" to listOf(
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
        "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
    ),
    "oneplus" to listOf(
        "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
    ),
    "asus" to listOf(
        "com.asus.mobilemanager" to "com.asus.mobilemanager.autostart.AutoStartActivity",
    ),
)

private fun brandKey(): String {
    val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
    return when {
        "xiaomi" in m || "redmi" in m || "poco" in m -> "xiaomi"
        "oppo" in m || "realme" in m -> "oppo"
        "vivo" in m || "iqoo" in m -> "vivo"
        "huawei" in m || "honor" in m -> "huawei"
        "oneplus" in m -> "oneplus"
        "asus" in m -> "asus"
        else -> ""
    }
}

/** Try each brand screen in turn; fall back to the app's own settings page. */
private fun openFirst(ctx: Context, intents: List<Intent>) {
    for (i in intents) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { ctx.startActivity(i) }.isSuccess) return
    }
    open(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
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
