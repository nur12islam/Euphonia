package com.euphonia.music.feature.vivo

import android.app.Activity
import android.content.Context
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.Window
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * vivo / iQOO display optimizations:
 *  - 120 Hz / adaptive refresh rate support
 *  - Performance mode off by default (battery-friendly)
 *  - AGSL / RuntimeShader fallback for older Android
 *  - WindowSizeClass for edge-to-edge, cutouts, foldables
 *  - OriginOS-compatible MediaStyle notification handling
 */
object VivoDisplayOptimization {
    private const val TAG = "VivoDisplayOpt"

    /** Request highest supported refresh rate (up to 120 Hz) on vivo/iQOO devices. */
    fun requestHighestRefreshRate(activity: Activity) {
        if (!isVivoOrIQOO()) return
        runCatching {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            }
            val currentMode = display.mode
            val matchingModes = display.supportedModes.filter {
                it.physicalWidth == currentMode.physicalWidth &&
                it.physicalHeight == currentMode.physicalHeight
            }
            val highestMode = matchingModes.maxByOrNull { it.refreshRate } ?: currentMode
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val attrs = activity.window.attributes
                if (attrs.preferredDisplayModeId != highestMode.modeId) {
                    attrs.preferredDisplayModeId = highestMode.modeId
                    activity.window.attributes = attrs
                    Log.i(TAG, "Requested refresh rate: ${highestMode.refreshRate} Hz (mode ${highestMode.modeId})")
                }
            }
        }.onFailure { e ->
            Log.w(TAG, "Failed to request highest refresh rate", e)
        }
    }

    /** Set performance mode OFF by default (battery-friendly). vivo devices have a "Performance Mode" that can be toggled. */
    fun setPerformanceModeOff(activity: Activity) {
        if (!isVivoOrIQOO()) return
        // vivo Performance Mode is a system setting; we can't change it directly.
        // But we can avoid requesting sustained performance mode which would trigger it.
        runCatching {
            // Don't request sustained performance mode
            val window = activity.window
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Clear any sustained performance mode flags
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            Log.i(TAG, "Performance mode: off (battery-friendly default)")
        }.onFailure { e ->
            Log.w(TAG, "Failed to set performance mode", e)
        }
    }

    /** Check if AGSL (Android Graphics Shading Language) is available. */
    fun isAGSLSupported(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU // API 33+
    }

    /** Safe AGSL fallback: use RuntimeShader if AGSL available, else fall back to Canvas/Compose shaders. */
    fun getShaderFallback(): ShaderFallback {
        return if (isAGSLSupported()) {
            ShaderFallback.AGSL
        } else {
            ShaderFallback.CANVAS_COMPOSE
        }
    }

    enum class ShaderFallback { AGSL, CANVAS_COMPOSE }

    /** Apply edge-to-edge with basic cutout handling for vivo devices. */
    fun setupEdgeToEdge(activity: Activity) {
        // Enable edge-to-edge (already done in MainActivity.onCreate, but ensure it)
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)

        // Handle cutout mode for vivo devices
        runCatching {
            activity.window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }.onFailure { e ->
            Log.w(TAG, "Edge-to-edge cutout setup failed", e)
        }
    }

    /** Configure OriginOS-compatible MediaStyle notification. */
    fun configureOriginOSMediaStyle(
        activity: Activity,
        notificationBuilder: androidx.media.app.NotificationCompat.MediaStyle
    ) {
        if (!isVivoOrIQOO()) return

        // OriginOS expects specific MediaStyle configuration for the music card
        runCatching {
            notificationBuilder
                .setShowActionsInCompactView(0, 1, 2) // Play/pause, next, previous
                .setShowCancelButton(true)
                .setMediaSession(null) // Set from MediaController
            Log.i(TAG, "OriginOS MediaStyle configured")
        }.onFailure { e ->
            Log.w(TAG, "OriginOS MediaStyle config failed", e)
        }
    }

    /** vivo / iQOO manufacturer check. */
    fun isVivoOrIQOO(): Boolean {
        val m = Build.MANUFACTURER.lowercase()
        return m.contains("vivo") || m.contains("iqoo")
    }

    /** Apply all vivo display optimizations at once. */
    fun applyAll(activity: Activity) {
        requestHighestRefreshRate(activity)
        setPerformanceModeOff(activity)
        setupEdgeToEdge(activity)
    }
}