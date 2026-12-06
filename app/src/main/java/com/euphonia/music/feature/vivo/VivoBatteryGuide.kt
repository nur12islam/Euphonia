package com.euphonia.music.feature.vivo

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * vivo / iQOO (OriginOS / Funtouch OS) specific battery optimization guidance.
 *
 * vivo devices have several layers that can kill background playback:
 *  1. **System Battery Optimization** (Settings → Battery → App Launch / Background)
 *  2. **iQOO Monster Mode / Game Mode** — may restrict non-game apps
 *  3. **vivo High Power Consumption Alert** — prompts to restrict "high drain" apps
 *  4. **OriginOS "Smart Battery" / "App Quick Freeze"** — freezes apps in recents
 *
 * This object provides deep links to the exact settings pages and a step-by-step
 * guide shown in the "Keep Playback Alive" first-run screen.
 */
object VivoBatteryGuide {
    private const val TAG = "VivoBatteryGuide"

    /** vivo / iQOO manufacturer strings (case-insensitive). */
    fun isVivoOrIQOO(): Boolean {
        val m = Build.MANUFACTURER.lowercase()
        return m.contains("vivo") || m.contains("iqoo")
    }

    /** Open the vivo/iQOO app launch / background management settings. */
    fun openVivoAppLaunchSettings(context: Context): Boolean {
        // OriginOS 4+ (Android 14+): Settings → Battery → App Launch Management
        // Funtouch OS 13/14: Settings → Battery → Background App Management
        // Older: Settings → Apps → Special Access → Battery Optimization
        val intents = listOf(
            // OriginOS 4+ / Funtouch 14: App Launch Management
            Intent().apply {
                action = "com.vivo.permissionmanager.AppLaunchManagementActivity"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // Generic vivo battery settings
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // Fallback: app info screen
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in intents) {
            try {
                ContextCompat.startActivity(context, intent, null)
                Log.i(TAG, "Opened vivo battery settings via ${intent.action}")
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Failed to open ${intent.action}: ${e.message}")
            }
        }
        return false
    }

    /** Open vivo/iQOO autostart settings (required for background playback after reboot). */
    fun openVivoAutostartSettings(context: Context): Boolean {
        val intents = listOf(
            // OriginOS / Funtouch: Auto-start management
            Intent().apply {
                action = "com.vivo.permissionmanager.AutoStartManagerActivity"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // Generic autostart
            Intent().apply {
                action = "android.settings.APPLICATION_DEVELOPMENT_SETTINGS"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // App info fallback
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in intents) {
            try {
                ContextCompat.startActivity(context, intent, null)
                Log.i(TAG, "Opened vivo autostart settings via ${intent.action}")
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Failed to open autostart ${intent.action}: ${e.message}")
            }
        }
        return false
    }

    /** Open vivo/iQOO recents / quick freeze settings (prevent freeze on swipe away). */
    fun openVivoRecentsSettings(context: Context): Boolean {
        val intents = listOf(
            // OriginOS: App Quick Freeze / Recents management
            Intent().apply {
                action = "com.vivo.permissionmanager.QuickFreezeSettingsActivity"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // Funtouch: Recents / App Lock
            Intent().apply {
                action = "com.vivo.permissionmanager.RecentsSettingsActivity"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // Generic recents
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in intents) {
            try {
                ContextCompat.startActivity(context, intent, null)
                Log.i(TAG, "Opened vivo recents settings via ${intent.action}")
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Failed to open recents ${intent.action}: ${e.message}")
            }
        }
        return false
    }

    /** Open iQOO Monster Mode / Game Mode settings (may restrict background apps). */
    fun openIQOOGamingSettings(context: Context): Boolean {
        val intents = listOf(
            Intent().apply {
                action = "com.iqoo.gamemode.GAME_MODE_SETTINGS"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent().apply {
                action = "com.vivo.gamemode.GAME_MODE_SETTINGS"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in intents) {
            try {
                ContextCompat.startActivity(context, intent, null)
                Log.i(TAG, "Opened iQOO gaming settings via ${intent.action}")
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Failed to open gaming ${intent.action}: ${e.message}")
            }
        }
        return false
    }

    /** Step-by-step guide text for the "Keep Playback Alive" screen. */
    fun getKeepAliveSteps(context: Context): List<String> {
        return listOf(
            context.getString(com.euphonia.music.R.string.vivo_step_battery_title),
            context.getString(com.euphonia.music.R.string.vivo_step_autostart_title),
            context.getString(com.euphonia.music.R.string.vivo_step_recents_title),
            context.getString(com.euphonia.music.R.string.vivo_step_notifications_title),
            context.getString(com.euphonia.music.R.string.vivo_step_lockscreen_title),
        )
    }

    /** Check if all vivo-specific permissions are granted. */
    fun areVivoPermissionsGranted(context: Context): VivoPermissionStatus {
        var batteryOk = false
        var autostartOk = false
        var notificationsOk = false

        // Battery optimization check
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            batteryOk = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        } catch (_: Exception) {
            batteryOk = true // assume ok if can't check
        }

        // Notifications check (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            notificationsOk = nm?.areNotificationsEnabled() ?: true
        } else {
            notificationsOk = true
        }

        // Autostart: no reliable API, assume user handled it if they went through guide
        autostartOk = true

        return VivoPermissionStatus(batteryOk, autostartOk, notificationsOk)
    }

    data class VivoPermissionStatus(
        val batteryOptimizationDisabled: Boolean,
        val autostartEnabled: Boolean,
        val notificationsEnabled: Boolean
    ) {
        val allGranted: Boolean
            get() = batteryOptimizationDisabled && autostartEnabled && notificationsEnabled
    }
}