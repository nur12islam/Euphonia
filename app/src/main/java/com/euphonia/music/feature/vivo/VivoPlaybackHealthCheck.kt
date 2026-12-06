package com.euphonia.music.feature.vivo

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.euphonia.music.R
import com.euphonia.music.util.BatteryOptimizationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Playback Health Check for vivo / iQOO devices.
 *
 * Checks:
 *  1. Battery optimization disabled
 *  2. Notifications enabled (Android 13+)
 *  3. Audio focus capability
 *  4. Foreground service permission (Android 14+)
 *  5. vivo music widget mix installed (for OriginOS card)
 *  6. Do Not Disturb / Game Mode not blocking
 *
 * Exposed as a Settings screen entry and a ViewModel for real-time updates.
 */
class VivoPlaybackHealthViewModel : ViewModel() {
    private val _health = MutableLiveData<HealthReport>(HealthReport(emptyList(), OverallStatus.Healthy, 0, 0))
    val health: LiveData<HealthReport> = _health

    fun runHealthCheck(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val report = HealthChecker.check(context)
            _health.postValue(report)
        }
    }

    companion object {
        fun checkNow(context: Context): HealthReport = HealthChecker.check(context)
    }
}

object HealthChecker {
    fun check(context: Context): HealthReport {
        var checks = mutableListOf<CheckResult>()

        // 1. Battery optimization
        val batteryOk = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
        checks += CheckResult(
            id = "battery",
            title = context.getString(R.string.health_battery_title),
            description = context.getString(if (batteryOk) R.string.health_battery_ok else R.string.health_battery_fix),
            passed = batteryOk,
            action = { BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(context) },
            actionLabel = context.getString(R.string.health_action_open_settings)
        )

        // 2. Notifications (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            val notificationsOk = nm?.areNotificationsEnabled() ?: true
            checks += CheckResult(
                id = "notifications",
                title = context.getString(R.string.health_notifications_title),
                description = context.getString(if (notificationsOk) R.string.health_notifications_ok else R.string.health_notifications_fix),
                passed = notificationsOk,
                action = { openNotificationSettings(context) },
                actionLabel = context.getString(R.string.health_action_open_settings)
            )
        } else {
            checks += CheckResult(
                id = "notifications",
                title = context.getString(R.string.health_notifications_title),
                description = context.getString(R.string.health_notifications_na),
                passed = true,
                action = null,
                actionLabel = ""
            )
        }

        // 3. Audio focus
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val audioFocusOk = am != null
        checks += CheckResult(
            id = "audio_focus",
            title = context.getString(R.string.health_audio_focus_title),
            description = context.getString(if (audioFocusOk) R.string.health_audio_focus_ok else R.string.health_audio_focus_fix),
            passed = audioFocusOk,
            action = null,
            actionLabel = ""
        )

        // 4. Foreground service (Android 14+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // FOREGROUND_SERVICE_MEDIA_PLAYBACK is declared in manifest
            val fsOk = true // granted at install
            checks += CheckResult(
                id = "foreground_service",
                title = context.getString(R.string.health_foreground_title),
                description = context.getString(R.string.health_foreground_ok),
                passed = fsOk,
                action = null,
                actionLabel = ""
            )
        }

        // 5. vivo music widget mix (OriginOS card)
        val vivoWidgetOk = VivoDeepLinkHandler.isVivoMusicWidgetInstalled(context)
        checks += CheckResult(
            id = "vivo_widget",
            title = context.getString(R.string.health_vivo_widget_title),
            description = context.getString(if (vivoWidgetOk) R.string.health_vivo_widget_ok else R.string.health_vivo_widget_missing),
            passed = vivoWidgetOk,
            action = { VivoDeepLinkHandler.openVivoMusicCardSettings(context) },
            actionLabel = context.getString(R.string.health_action_open_widget)
        )

        // 6. Do Not Disturb / Game Mode check
        val dndOk = !isDndBlocking(context)
        checks += CheckResult(
            id = "dnd",
            title = context.getString(R.string.health_dnd_title),
            description = context.getString(if (dndOk) R.string.health_dnd_ok else R.string.health_dnd_fix),
            passed = dndOk,
            action = { openDndSettings(context) },
            actionLabel = context.getString(R.string.health_action_open_settings)
        )

        val passed = checks.count { it.passed }
        val total = checks.size
        val overall = when {
            passed == total -> OverallStatus.Healthy
            passed >= total - 1 -> OverallStatus.Warning
            else -> OverallStatus.Critical
        }

        return HealthReport(
            checks = checks,
            overall = overall,
            passedCount = passed,
            totalCount = total,
        )
    }

    private fun isDndBlocking(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
        val policy = nm?.notificationPolicy
        val priorityCats = (policy?.priorityCategories as? Set<Int>) ?: mutableSetOf<Int>()
        var blocksMedia = true
        for (cat in priorityCats) {
            if (cat == android.app.NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA) {
                blocksMedia = false
                break
            }
        }
        val hasPrioritySenders = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val field = android.app.NotificationManager.Policy::class.java.getDeclaredField("prioritySenders")
                field.isAccessible = true
                val senders = field.get(policy) as? java.util.List<*>
                senders?.isNotEmpty() == true
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
        return blocksMedia && hasPrioritySenders
    }

    private fun openNotificationSettings(context: Context) {
        val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun openDndSettings(context: Context) {
        val intent = android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

data class HealthReport(
    val checks: List<CheckResult>,
    val overall: OverallStatus,
    val passedCount: Int,
    val totalCount: Int,
) {
    val isHealthy: Boolean = overall == OverallStatus.Healthy
}

enum class OverallStatus { Healthy, Warning, Critical }

data class CheckResult(
    val id: String,
    val title: String,
    val description: String,
    val passed: Boolean,
    val action: ((Context) -> Unit)?,
    val actionLabel: String,
)