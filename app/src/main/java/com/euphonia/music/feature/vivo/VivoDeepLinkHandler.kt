package com.euphonia.music.feature.vivo

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import com.euphonia.music.ui.navigation.Screen
import dagger.hilt.EntryPoints

/**
 * Handles vivo / iQOO (OriginOS / Funtouch OS) deep links with ordered fallbacks.
 *
 * OriginOS uses several schemes to launch the music card / Origin Island:
 *   1. `vivo.musicwidgetmix://...` — native widget bridge (preferred)
 *   2. `https://origin-island.vivo.com/...` — web fallback
 *   3. `euphonia://jam?code=...` — app's own jam deep link (always works)
 *   4. `https://jam.clashgram.org/?code=...` — legacy web invite (deprecated upstream)
 *
 * Each attempt is logged with the scheme, success/failure, and latency so we can
 * tune the order if vivo changes their integration.
 */
object VivoDeepLinkHandler {
    private const val TAG = "VivoDeepLink"

    /** Attempt to open a vivo deep link, trying each scheme in order until one succeeds. */
    fun openVivoJamLink(
        context: Context,
        jamCode: String,
        onResult: (Boolean) -> Unit = { }
    ) {
        val schemes = listOf(
            // 1. Native widget bridge (OriginOS 4+)
            VivoScheme(
                name = "vivo.musicwidgetmix",
                uriBuilder = { "vivo.musicwidgetmix://jam?code=$jamCode" },
                packageName = "com.vivo.musicwidgetmix"
            ),
            // 2. Origin Island web (works on older OriginOS / Funtouch)
            VivoScheme(
                name = "https-origin-island",
                uriBuilder = { "https://origin-island.vivo.com/jam?code=$jamCode" },
                packageName = null // browser
            ),
            // 3. Our own jam deep link (always works if app installed)
            VivoScheme(
                name = "euphonia-jam",
                uriBuilder = { "euphonia://jam?code=$jamCode" },
                packageName = context.packageName
            ),
            // 4. Legacy web invite (deprecated upstream, kept for compat)
            VivoScheme(
                name = "legacy-jam-web",
                uriBuilder = { "https://jam.clashgram.org/?code=$jamCode" },
                packageName = null
            )
        )

        runCatching {
            schemes.forEach { scheme ->
                val start = System.currentTimeMillis()
                val uri = Uri.parse(scheme.uriBuilder())
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    scheme.packageName?.let { setPackage(it) }
                }
                val success = try {
                    ContextCompat.startActivity(context, intent, null)
                    true
                } catch (e: Exception) {
                    Log.w(TAG, "Scheme ${scheme.name} failed: ${e.message}")
                    false
                }
                val latency = System.currentTimeMillis() - start
                Log.i(TAG, "Deep link ${scheme.name}: success=$success, latency=${latency}ms, uri=$uri")

                if (success) {
                    onResult(true)
                    return@runCatching
                }
            }
            // All schemes failed
            Log.w(TAG, "All vivo deep link schemes failed for code: $jamCode")
            onResult(false)
        }.recoverCatching {
            Log.e(TAG, "Unexpected error handling vivo deep link", it)
            onResult(false)
        }
    }

    /** Attempt to open the OriginOS music card settings directly. */
    fun openVivoMusicCardSettings(context: Context): Boolean {
        // vivo's music widget mix settings page
        val intent = Intent().apply {
            action = "android.settings.APPLICATION_DETAILS_SETTINGS"
            data = Uri.parse("package:com.vivo.musicwidgetmix")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            ContextCompat.startActivity(context, intent, null)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Cannot open vivo music card settings: ${e.message}")
            false
        }
    }

    /** Check if vivo music widget mix is installed. */
    fun isVivoMusicWidgetInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo("com.vivo.musicwidgetmix", 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    private data class VivoScheme(
        val name: String,
        val uriBuilder: () -> String,
        val packageName: String?
    )
}

/**
 * Utility to navigate to a Jam screen from a vivo deep link.
 * Usage: call from MainActivity.handleNavigationIntent when a vivo scheme is detected.
 */
fun Activity.handleVivoJamIntent(intent: Intent): Boolean {
    val uri = intent.data
    if (uri == null) return false

    // vivo music widget mix sends jam code in query parameter
    val code = uri.getQueryParameter("code")
    if (code.isNullOrBlank()) return false

    // Log the incoming vivo intent
    Log.i("VivoDeepLink", "Received vivo jam intent: scheme=${uri.scheme}, host=${uri.host}, code=$code")

    // Navigate to the Jam screen via AppRouteNavigator
    try {
        val navigator = (applicationContext as? com.euphonia.music.EuphoniaApplication)?.appRouteNavigator
        navigator?.navigateTo(Screen.Jam.createRoute(code))
        return true
    } catch (e: Exception) {
        Log.e("VivoDeepLink", "Failed to navigate to Jam screen", e)
        return false
    }
}