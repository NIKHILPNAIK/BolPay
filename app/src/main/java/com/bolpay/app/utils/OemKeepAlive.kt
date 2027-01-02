package com.bolpay.app.utils

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.util.Locale

data class KeepAliveGuide(
    val brandLabel: String,
    val steps: List<String>,
    val componentIntents: List<ComponentName>
)

/**
 * Detects the device manufacturer (Infinix/XOS, Xiaomi, Vivo, Oppo/Realme/OnePlus, Samsung, etc.)
 * and provides concise steps + safe direct intents to prevent overnight background killing.
 */
object OemKeepAlive {

    fun guideForCurrentDevice(): KeepAliveGuide {
        val mfr = Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.ROOT)
        val id = "$mfr $brand"

        return when {
            id.contains("infinix") || id.contains("tecno") || id.contains("itel") || id.contains("transsion") ->
                KeepAliveGuide(
                    brandLabel = "Infinix / Tecno (XOS / HiOS)",
                    steps = listOf(
                        "Open Phone Master → Auto-start management → enable BolPay.",
                        "Battery Lab → App Power Management → set BolPay to Unrestricted.",
                        "In Recents view, pull down or lock BolPay so Cleaner won't close it."
                    ),
                    componentIntents = listOf(
                        ComponentName("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"),
                        ComponentName("com.transsion.phonemaster", "com.transsion.phonemaster.main.MainActivity")
                    )
                )

            id.contains("xiaomi") || id.contains("redmi") || id.contains("poco") ->
                KeepAliveGuide(
                    brandLabel = "Xiaomi / Redmi / POCO",
                    steps = listOf(
                        "Enable Autostart for BolPay in Security → Permissions.",
                        "Set Battery saver to No restrictions for BolPay.",
                        "Lock BolPay in the Recent Apps switcher."
                    ),
                    componentIntents = listOf(
                        ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                        ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
                    )
                )

            id.contains("vivo") || id.contains("iqoo") ->
                KeepAliveGuide(
                    brandLabel = "Vivo / iQOO",
                    steps = listOf(
                        "Settings → Battery → Background power consumption → allow High background usage for BolPay.",
                        "Enable Autostart in iManager / App permissions.",
                        "Lock BolPay in the Recent Apps tray."
                    ),
                    componentIntents = listOf(
                        ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
                        ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")
                    )
                )

            id.contains("oppo") || id.contains("realme") || id.contains("oneplus") ->
                KeepAliveGuide(
                    brandLabel = "OPPO / Realme / OnePlus",
                    steps = listOf(
                        "App Info → Battery usage → enable Allow background activity & Auto-launch.",
                        "Disable Sleep standby optimization if payments stop at night.",
                        "Lock BolPay in Recent Apps."
                    ),
                    componentIntents = listOf(
                        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                        ComponentName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
                        ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity")
                    )
                )

            id.contains("samsung") ->
                KeepAliveGuide(
                    brandLabel = "Samsung Galaxy",
                    steps = listOf(
                        "App Info → Battery → choose Unrestricted.",
                        "Device Care → Battery → Background usage limits → add BolPay to Never sleeping apps."
                    ),
                    componentIntents = listOf(
                        ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity")
                    )
                )

            else ->
                KeepAliveGuide(
                    brandLabel = Build.MANUFACTURER.replaceFirstChar { it.uppercase(Locale.ROOT) }.ifBlank { "Android" },
                    steps = listOf(
                        "Set BolPay's Battery usage to Unrestricted in App Info.",
                        "Allow Notification Access and keep BolPay excluded from battery savers."
                    ),
                    componentIntents = emptyList()
                )
        }
    }

    /** Safely opens the first available OEM Auto-Start screen, falling back to App Info. */
    fun openKeepAliveSettings(context: Context, guide: KeepAliveGuide) {
        for (comp in guide.componentIntents) {
            val intent = Intent().apply {
                component = comp
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val started = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (started) return
        }
        // Safe universal fallback to App Info screen
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            )
        }
    }

    /** Opens Android's Notification settings so users can turn off Enhanced Notifications (Android 15/16 redaction fix). */
    fun openNotificationSettings(context: Context) {
        val candidates = listOf(
            Intent("android.settings.NOTIFICATION_ASSISTANT_SETTINGS"),
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            val ok = runCatching {
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) return
        }
    }
}
