package com.euphonia.music

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.euphonia.music.ui.common.ArtworkViewModel
import com.euphonia.music.ui.common.LocalArtworkViewModel
import com.euphonia.music.ui.common.LocalArtworkCellular
import com.euphonia.music.util.AppLocaleManager
import com.euphonia.music.feature.vivo.VivoDisplayOptimization
import com.euphonia.music.feature.vivo.VivoBatteryGuide
import com.euphonia.music.feature.vivo.VivoFirstRunGuideState
import com.euphonia.music.feature.vivo.handleVivoJamIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.euphonia.music.data.repository.LastFmAuthCallbackCoordinator
import com.euphonia.music.ui.navigation.EuphoniaNavHost
import com.euphonia.music.ui.navigation.Screen
import com.euphonia.music.ui.player.PlayerHost
import com.euphonia.music.ui.theme.EuphoniaTheme
import com.euphonia.music.ui.theme.ThemeViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

// Last.fm redirects its Custom Tab to this Activity after approval.
@AndroidEntryPoint
open class MainShellActivity : androidx.fragment.app.FragmentActivity() {

    @Inject
    lateinit var lastFmAuthCallback: LastFmAuthCallbackCoordinator

    @Inject
    lateinit var linkPlaybackResolver: dagger.Lazy<com.euphonia.music.playback.LinkPlaybackResolver>

    @Inject
    lateinit var appRouteNavigator: dagger.Lazy<com.euphonia.music.ui.navigation.AppRouteNavigator>

    @Inject
    lateinit var settingsPreferences: com.euphonia.music.data.local.SettingsPreferences

    @Inject
    lateinit var appLocaleManager: AppLocaleManager

    @Inject
    lateinit var trackDownloadManager: dagger.Lazy<com.euphonia.music.data.download.TrackDownloadManager>

    @Inject
    lateinit var musicPlayer: dagger.Lazy<com.euphonia.music.playback.MusicPlayer>

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            android.util.Log.w(STARTUP_TAG, "POST_NOTIFICATIONS permission denied")
        }
        checkAndRequestAudioPermission()
    }
    private val audioPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            lifecycleScope.launch(Dispatchers.IO) {
                runCatching { trackDownloadManager.get().restoreDownloadsAfterReinstall() }
            }
        } else {
            android.util.Log.w(STARTUP_TAG, "Audio permission denied")
        }
    }
    private var hasPromptedAudioThisSession = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installSplashScreen().setOnExitAnimationListener { provider ->
            runCatching {
                provider.view.animate()
                    .alpha(0f)
                    .scaleX(1.025f)
                    .scaleY(1.025f)
                    .setDuration(260L)
                    .setInterpolator(android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f))
                    .withEndAction { runCatching { provider.remove() } }
                    .start()
            }.onFailure {
                android.util.Log.w(STARTUP_TAG, "Splash exit animation skipped", it)
                runCatching { provider.remove() }
            }
        }
        runCatching {
            enableEdgeToEdge(
                statusBarStyle = androidx.activity.SystemBarStyle.auto(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                ),
                navigationBarStyle = androidx.activity.SystemBarStyle.auto(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                ),
            )
        }
        // Apply vivo display optimizations (120 Hz, performance mode, edge-to-edge, foldables)
        if (VivoDisplayOptimization.isVivoOrIQOO()) {
            VivoDisplayOptimization.applyAll(this)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    display
                } else {
                    @Suppress("DEPRECATION")
                    windowManager.defaultDisplay
                }
                val modes = currentDisplay?.supportedModes
                val maxRefreshMode = modes?.maxByOrNull { it.refreshRate }
                if (maxRefreshMode != null && maxRefreshMode.refreshRate > 60f) {
                    val params = window.attributes
                    params.preferredDisplayModeId = maxRefreshMode.modeId
                    window.attributes = params
                }
            }
        }
        if (savedInstanceState == null) {
            val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

            if (needsNotificationPermission) {
                runCatching { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    .onFailure {
                        android.util.Log.w(STARTUP_TAG, "Notification permission request skipped", it)
                        checkAndRequestAudioPermission()
                    }
            } else {
                checkAndRequestAudioPermission()
            }
        }

        setContent {
            val themeViewModel: ThemeViewModel = hiltViewModel()
            val themeState by themeViewModel.uiState.collectAsStateWithLifecycle()

            // Track whether to show vivo first-run guide
            val showVivoGuide = remember { androidx.compose.runtime.mutableStateOf(false) }
            val vivoGuide = remember { androidx.compose.runtime.mutableStateOf<com.euphonia.music.feature.vivo.VivoFirstRunGuideState?>(null) }

            // Launch vivo guide check in background
            if (savedInstanceState == null && VivoBatteryGuide.isVivoOrIQOO()) {
                lifecycleScope.launch {
                    val guide = com.euphonia.music.feature.vivo.VivoFirstRunGuideState(this@MainShellActivity)
                    if (!guide.hasShown && !guide.hasCompleted) {
                        kotlinx.coroutines.delay(800)
                        vivoGuide.value = guide
                        showVivoGuide.value = true
                    }
                }
            }

            // Show vivo first-run guide dialog
            if (showVivoGuide.value && vivoGuide.value != null) {
                showVivoFirstRunGuide(
                    guide = vivoGuide.value!!,
                    onDismiss = { showVivoGuide.value = false },
                    onComplete = { showVivoGuide.value = false; vivoGuide.value!!.markCompleted() },
                )
            }

            EuphoniaTheme(themeState = themeState) {
                val currentConfig = androidx.compose.ui.platform.LocalViewConfiguration.current
                val customViewConfig = androidx.compose.runtime.remember(currentConfig) {
                    object : androidx.compose.ui.platform.ViewConfiguration by currentConfig {
                        override val touchSlop: Float
                            get() = currentConfig.touchSlop * 1.5f
                        override val minimumTouchTargetSize: androidx.compose.ui.unit.DpSize
                            get() = androidx.compose.ui.unit.DpSize(48.dp, 48.dp)
                    }
                }
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalViewConfiguration provides customViewConfig
                ) {
                    val navController = rememberNavController()
                    val backStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = backStackEntry?.destination?.route
                    val hasBottomNavigation = currentRoute == Screen.MainShell.route && !themeState.hideNavTabs
                    val isJamScreen = currentRoute == Screen.Jam.route || currentRoute?.startsWith("jam") == true

                    val isWebLoginScreen = currentRoute == Screen.SpotifyLogin.route ||
                        currentRoute == Screen.SpotifyTokenImport.route ||
                        currentRoute == Screen.YouTubeLogin.route

                    val artworkVm: ArtworkViewModel = hiltViewModel()
                    val artworkCellular by artworkVm.isCellular.collectAsStateWithLifecycle()

                    CompositionLocalProvider(
                        LocalArtworkViewModel provides artworkVm,
                        LocalArtworkCellular provides artworkCellular,
                    ) {
                        PlayerHost(
                            hasBottomNavigation = hasBottomNavigation,
                            material3NavigationEnabled = themeState.md3NavBar,
                            hideMiniPlayer = isJamScreen,
                            webContentScreen = isWebLoginScreen,
                        ) {
                            EuphoniaNavHost(navController)
                        }
                        // Desktop-style in-app update dialog, shared by every screen.
                        com.euphonia.music.ui.update.AppUpdateDialogHost()
                    }
                }
            }
            // Show vivo first-run guide dialog
            if (showVivoGuide.value && vivoGuide.value != null) {
                showVivoFirstRunGuide(
                    guide = vivoGuide.value!!,
                    onDismiss = { showVivoGuide.value = false },
                    onComplete = { showVivoGuide.value = false; vivoGuide.value!!.markCompleted() },
                )
            }
        }
        StartupTrail.mark("activity.content.set")
        // First drawn frame: if the process dies between content.set and
        // here, the killer lives in first composition (theme/backdrop/mini
        // player init). Past this point the UI is alive.
        runCatching {
            window.decorView.viewTreeObserver.addOnPreDrawListener(
                object : android.view.ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        runCatching {
                            window.decorView.viewTreeObserver.removeOnPreDrawListener(this)
                        }
                        StartupTrail.mark("activity.firstFrame")
                        return true
                    }
                },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        requestHighestSupportedRefreshRate()
    }

    /**
     * Buffered log records are written on a 200ms cadence, so anything logged
     * just before the app leaves the foreground would otherwise sit unwritten
     * until the next launch.
     */
    override fun onStop() {
        super.onStop()
        com.euphonia.music.diagnostics.AppLog.flush()
    }

    /**
     * Marks the session as ended on purpose, so the next launch does not report
     * a phantom "ended without a clean-shutdown marker".
     *
     * `isFinishing` excludes configuration changes, which destroy and recreate
     * this activity while the session is plainly still alive.
     */
    override fun onDestroy() {
        if (isFinishing) {
            com.euphonia.music.diagnostics.Diagnostics.markCleanShutdown(this)
        }
        super.onDestroy()
    }

    /**
     * Ask the window scheduler for the panel's fastest supported rate. This is
     * a preference, not a forced mode: Android can still lower it for battery,
     * thermals or a user's display setting, and 60 Hz panels remain at 60 Hz.
     */
    @Suppress("DEPRECATION")
    private fun requestHighestSupportedRefreshRate() {
        runCatching {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display ?: windowManager.defaultDisplay
            } else {
                windowManager.defaultDisplay
            }
            val currentMode = display.mode
            val matchingModes = display.supportedModes.filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            val highestMode = matchingModes.maxByOrNull { it.refreshRate } ?: currentMode
            val attributes = window.attributes
            var changed = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && attributes.preferredDisplayModeId != highestMode.modeId) {
                attributes.preferredDisplayModeId = highestMode.modeId
                changed = true
            }
            if (changed) window.attributes = attributes
        }
    }

    private fun handlePlaybackIntent(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        if (data == null) return
        val isSupportedMusicLink = intent.action == Intent.ACTION_VIEW &&
            (data!!.scheme == "http" || data!!.scheme == "https") &&
            data!!.host in setOf("music.youtube.com", "www.youtube.com", "youtube.com", "m.youtube.com", "youtu.be")
        val isLocalAudioIntent = intent.action == Intent.ACTION_VIEW &&
            data!!.scheme == "content" &&
            intent.type?.startsWith("audio/") == true
        val hasPlaybackTarget = isSupportedMusicLink || isLocalAudioIntent || intent?.action == Intent.ACTION_SEND
        if (hasPlaybackTarget) {
            runCatching { linkPlaybackResolver.get().handleIntent(intent) }
        }
    }

    private fun handleNavigationIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getStringExtra("widget_navigation") == "search") {
            runCatching { appRouteNavigator.get().navigateTo(Screen.Search.createRoute()) }
            return
        }
        if (intent.action == com.euphonia.music.widget.wave.WaveWidgetNavigation.ACTION_OPEN_NOW_PLAYING) {
            com.euphonia.music.widget.wave.WaveWidgetNavigation.requestOpen()
            return
        }
        val uri = intent.data
        if (uri == null) return

        // vivo / iQOO deep link handling (vivo.musicwidgetmix://, origin-island.vivo.com, etc.)
        if (uri.scheme?.startsWith("vivo") == true || uri.host?.contains("vivo") == true || uri.host?.contains("origin-island") == true) {
            handleVivoJamIntent(intent)
            return
        }

        val isJamDeepLink = (uri.scheme == "euphonia" && (uri.host == "jam" || uri.host == "sync")) ||
            ((uri.scheme == "https" || uri.scheme == "http") && (uri.host == "jam.clashgram.org" || uri.host == "jam.clashprojects.qd.je"))
        if (isJamDeepLink) {
            val code = uri.getQueryParameter("code")
            code?.let { runCatching { appRouteNavigator.get().navigateTo(Screen.Jam.createRoute(it)) } }
            return
        }
        val isDownloadsTarget = intent.action == com.euphonia.music.data.download.TrackDownloadManager.ACTION_VIEW_DOWNLOADS ||
            intent.getStringExtra(com.euphonia.music.data.download.TrackDownloadManager.EXTRA_NAVIGATE_TO) == Screen.Downloads.route
        if (isDownloadsTarget) {
            runCatching { appRouteNavigator.get().navigateTo(Screen.Downloads.route) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runCatching { lastFmAuthCallback.capture(intent) }
        handlePlaybackIntent(intent)
        handleNavigationIntent(intent)
    }

    private fun checkAndRequestAudioPermission() {
        if (hasPromptedAudioThisSession) return
        hasPromptedAudioThisSession = true

        if (com.euphonia.music.data.download.TrackDownloadManager.isDownloadsScanned(this)) return

        val requiredPermission = com.euphonia.music.data.download.TrackDownloadManager.getRequiredAudioPermission()
        if (checkSelfPermission(requiredPermission) == PackageManager.PERMISSION_GRANTED) {
            lifecycleScope.launch(Dispatchers.IO) {
                runCatching { trackDownloadManager.get().restoreDownloadsAfterReinstall() }
            }
            return
        }

        runCatching {
            audioPermissionLauncher.launch(requiredPermission)
        }.onFailure {
            android.util.Log.w(STARTUP_TAG, "Audio permission request skipped", it)
        }
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.action == android.view.KeyEvent.ACTION_DOWN) {
            val player = runCatching { musicPlayer.get() }.getOrNull()
            if (player != null && player.state.value.isCasting) {
                when (event.keyCode) {
                    android.view.KeyEvent.KEYCODE_VOLUME_UP -> {
                        val current = player.state.value.appVolume
                        player.setAppVolume((current + 0.05f).coerceIn(0f, 1f))
                        return true
                    }
                    android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> {
                        val current = player.state.value.appVolume
                        player.setAppVolume((current - 0.05f).coerceIn(0f, 1f))
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * Shows the vivo "Keep Playback Alive" first-run guide as a dialog.
     * This must be called from a @Composable context.
     */
    @Composable
    fun showVivoFirstRunGuide(
        guide: com.euphonia.music.feature.vivo.VivoFirstRunGuideState,
        onDismiss: () -> Unit,
        onComplete: () -> Unit,
    ) {
        val context = androidx.compose.ui.platform.LocalContext.current
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                androidx.compose.material3.Text(
                    text = context.getString(com.euphonia.music.R.string.vivo_guide_title),
                    style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
            },
            text = {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalContext provides androidx.compose.ui.platform.LocalContext.current,
                ) {
                    com.euphonia.music.feature.vivo.VivoFirstRunGuide(
                        onDismiss = onDismiss,
                        onComplete = onComplete,
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = onComplete) {
                    androidx.compose.material3.Text(context.getString(com.euphonia.music.R.string.common_done))
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = onDismiss) {
                    androidx.compose.material3.Text(context.getString(com.euphonia.music.R.string.common_close))
                }
            },
        )
    }

    private companion object {
        const val STARTUP_TAG = "EuphoniaStartup"
        @Volatile
        var hasPromptedAudioThisSession = false
    }
}

/** Legacy alias class retained for backwards compatibility with any explicit intents. */
@AndroidEntryPoint
class MainActivity : MainShellActivity()