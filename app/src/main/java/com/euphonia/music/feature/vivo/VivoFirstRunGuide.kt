package com.euphonia.music.feature.vivo

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.net.Uri
import android.util.Log
import com.euphonia.music.R
import com.euphonia.music.ui.common.ExpressiveMotion
import com.euphonia.music.ui.theme.liquidGlass
import com.euphonia.music.ui.theme.rememberGlassInteraction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * "Keep Playback Alive" first-run guide for vivo / iQOO devices.
 *
 * Shown once on first launch on vivo/iQOO devices (OriginOS / Funtouch OS).
 * Guides the user through:
 *  1. Disable battery optimization for Euphonia
 *  2. Enable auto-start
 *  3. Disable recents quick-freeze / "remove from recents stops playback"
 *  4. Enable notifications (POST_NOTIFICATIONS on Android 13+)
 *  5. Lock screen / live lyrics permissions
 *
 * Each step has a direct deep link to the exact settings page.
 * Progress is persisted so the guide only shows once per device.
 */
@Composable
fun VivoFirstRunGuide(
    onDismiss: () -> Unit,
    onComplete: () -> Unit = { },
) {
    val context = LocalContext.current
    val vivoGuide = remember { VivoFirstRunGuideState(context) }
    val steps = vivoGuide.steps
    val currentStepIndex = remember { mutableStateOf(0) }
    val stepStates = remember { mutableStateOf<MutableList<StepState>>(steps.map { StepState.Pending }.toMutableList()) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            shape = RoundedCornerShape(20.dp),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Filled.BatteryChargingFull,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = context.getString(R.string.vivo_guide_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = context.getString(R.string.vivo_guide_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Steps
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            steps.forEachIndexed { index, step ->
                val state = stepStates.value[index]
                val isCurrent = index == currentStepIndex.value
                val isCompleted = state == StepState.Completed

                VivoGuideStepCard(
                    step = step,
                    state = state,
                    isCurrent = isCurrent,
                    onAction = {
                        val newList = stepStates.value.toMutableList()
                        newList[index] = StepState.InProgress
                        stepStates.value = newList
                        scope.launch(Dispatchers.IO) {
                            val success = step.action(context)
                            val resultList = stepStates.value.toMutableList()
                            resultList[index] = if (success) StepState.Completed else StepState.Failed
                            stepStates.value = resultList
                            if (success && index < steps.lastIndex) {
                                currentStepIndex.value = index + 1
                            }
                        }
                    },
                    onOpenSettings = {
                        step.openSettings(context)
                        val newList = stepStates.value.toMutableList()
                        newList[index] = StepState.Completed
                        stepStates.value = newList
                        if (index < steps.lastIndex) currentStepIndex.value = index + 1
                    }
                )
            }
        }

        // Bottom actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = {
                    vivoGuide.markDismissed()
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(context.getString(R.string.vivo_guide_skip))
            }
            Button(
                onClick = {
                    if (stepStates.value.all { it == StepState.Completed }) {
                        vivoGuide.markCompleted()
                        onComplete()
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.weight(1f),
                enabled = stepStates.value.all { it == StepState.Completed },
            ) {
                Text(context.getString(R.string.vivo_guide_done))
            }
        }
    }
}

@Composable
private fun StepIndicator(state: StepState, stepNumber: Int) {
    when (state) {
        StepState.Completed -> Icon(
            Icons.Rounded.Done,
            contentDescription = "Completed",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp)
        )
        StepState.InProgress -> androidx.compose.material3.CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            color = MaterialTheme.colorScheme.primary,
        )
        StepState.Failed -> Icon(
            Icons.Rounded.Warning,
            contentDescription = "Failed",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(28.dp)
        )
        StepState.Pending -> Text(
            text = "$stepNumber",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun VivoGuideStepCard(
    step: VivoGuideStep,
    state: StepState,
    isCurrent: Boolean,
    onAction: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .then(Modifier),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Step indicator
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center,
            ) {
                StepIndicator(state, step.number)
            }

            // Step content
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = step.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Action button
            if (state != StepState.Completed) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = "Open settings",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                Icon(
                    Icons.Rounded.Done,
                    contentDescription = "Completed",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

enum class StepState { Pending, InProgress, Completed, Failed }

data class VivoGuideStep(
    val number: Int,
    val title: String,
    val description: String,
    val action: (Context) -> Boolean,
    val openSettings: (Context) -> Unit,
)

class VivoFirstRunGuideState(private val context: Context) {
    private val prefs = context.getSharedPreferences("vivo_first_run", Context.MODE_PRIVATE)

    val hasShown: Boolean
        get() = prefs.getBoolean("has_shown", false)

    val hasCompleted: Boolean
        get() = prefs.getBoolean("has_completed", false)

    fun markDismissed() {
        prefs.edit().putBoolean("has_shown", true).apply()
    }

    fun markCompleted() {
        prefs.edit()
            .putBoolean("has_shown", true)
            .putBoolean("has_completed", true)
            .apply()
    }

    val steps: List<VivoGuideStep>
        get() = listOf(
            VivoGuideStep(
                number = 1,
                title = context.getString(R.string.vivo_step_battery_title),
                description = context.getString(R.string.vivo_step_battery_desc),
                action = { VivoBatteryGuide.openVivoAppLaunchSettings(it) },
                openSettings = { VivoBatteryGuide.openVivoAppLaunchSettings(it) }
            ),
            VivoGuideStep(
                number = 2,
                title = context.getString(R.string.vivo_step_autostart_title),
                description = context.getString(R.string.vivo_step_autostart_desc),
                action = { VivoBatteryGuide.openVivoAutostartSettings(it) },
                openSettings = { VivoBatteryGuide.openVivoAutostartSettings(it) }
            ),
            VivoGuideStep(
                number = 3,
                title = context.getString(R.string.vivo_step_recents_title),
                description = context.getString(R.string.vivo_step_recents_desc),
                action = { VivoBatteryGuide.openVivoRecentsSettings(it) },
                openSettings = { VivoBatteryGuide.openVivoRecentsSettings(it) }
            ),
            VivoGuideStep(
                number = 4,
                title = context.getString(R.string.vivo_step_notifications_title),
                description = context.getString(R.string.vivo_step_notifications_desc),
                action = { requestNotifications(it) },
                openSettings = { openNotificationSettings(it) }
            ),
            VivoGuideStep(
                number = 5,
                title = context.getString(R.string.vivo_step_lockscreen_title),
                description = context.getString(R.string.vivo_step_lockscreen_desc),
                action = { openLockscreenSettings(it) },
                openSettings = { openLockscreenSettings(it) }
            ),
        )

    private fun requestNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            openNotificationSettings(context)
            return true
        }
        return true
    }

    private fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun openLockscreenSettings(context: Context): Boolean {
        val intent = Intent().apply {
            action = "com.vivo.permissionmanager.LockScreenSettingsActivity"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
            return true
        } catch (e: Exception) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
            return true
        }
    }
}