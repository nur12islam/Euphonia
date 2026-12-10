package com.euphonia.music.ui.common

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.euphonia.music.R
import com.euphonia.music.playback.MusicPlayer

/**
 * Sleep-timer picker shared by the player's overflow menu and Settings, so the
 * presets and the custom-minutes flow stay identical in both entry points.
 */
@Composable
internal fun SleepTimerDialog(
    musicPlayer: MusicPlayer,
    onDismiss: () -> Unit,
) {
    var customMinutes by rememberSaveable { mutableStateOf("") }
    val customDuration = customMinutes.toIntOrNull()?.takeIf { it > 0 }
    var showCustomDialog by remember { mutableStateOf(false) }

    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text(stringResource(R.string.menu_custom_sleep_timer)) },
            text = {
                OutlinedTextField(
                    value = customMinutes,
                    onValueChange = { customMinutes = it },
                    label = { Text(stringResource(R.string.menu_minutes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = customMinutes.isNotEmpty() && customDuration == null,
                    supportingText = {
                        if (customMinutes.isNotEmpty() && customDuration == null) {
                            Text(stringResource(R.string.menu_positive_number))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = customDuration != null,
                    onClick = {
                        customDuration?.let { musicPlayer.setSleepTimerMinutes(it) }
                        showCustomDialog = false
                        onDismiss()
                    },
                ) { Text(stringResource(R.string.menu_set_timer)) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.menu_sleep_timer),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { showCustomDialog = true },
                        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    ) {
                        Icon(Icons.Rounded.Add, stringResource(R.string.menu_custom_timer))
                    }
                }
                Spacer(Modifier.height(16.dp))
                MusicPlayer.SLEEP_TIMER_MINUTES.forEach { minutes ->
                    TextButton(
                        onClick = {
                            musicPlayer.setSleepTimerMinutes(minutes)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            if (minutes == 0) stringResource(R.string.menu_timer_off)
                            else stringResource(R.string.menu_timer_minutes, minutes),
                        )
                    }
                }
            }
        }
    }
}
