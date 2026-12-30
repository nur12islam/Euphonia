package com.euphonia.music.data.recommend

import android.util.Log
import com.euphonia.music.data.local.RecommendationSource
import com.euphonia.music.data.local.SettingsPreferences
import com.euphonia.music.data.music.InnerTubeMusicApi
import com.euphonia.music.data.music.YouTubeMusicTrack
import com.euphonia.music.data.repository.RelatedGraphRepository
import com.euphonia.music.data.spotify.SpotifyPreferences
import com.euphonia.music.data.spotify.SpotifyRecommendationApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecommendationRepository @Inject constructor(
    private val innerTube: InnerTubeMusicApi,
    private val relatedGraph: RelatedGraphRepository,
    private val spotifyRecommendations: SpotifyRecommendationApi,
    private val settingsPreferences: SettingsPreferences,
    private val spotifyPreferences: SpotifyPreferences,
) {
    suspend fun relatedFor(
        seedVideoId: String?,
        title: String,
        artist: String,
        limit: Int = 20,
        durationSeconds: Int? = null,
    ): List<YouTubeMusicTrack> {
        if (limit <= 0) return emptyList()
        val seed = seedVideoId?.takeIf(String::isNotBlank)
        val matched = if (isSpotifyActive()) {
            spotifyTracks(title, artist, durationSeconds, limit)
                .filter { it.videoId.isNotBlank() && it.videoId != seed }
                .distinctBy { it.videoId }
                .take(limit)
        } else emptyList()

        // A few Spotify matches aren't a complete station. Request enough
        // graph candidates to fill the remaining slots even after deduplication.
        if (matched.size >= limit || seed == null) return matched
        val fallback = try {
            withTimeoutOrNull(FALLBACK_WAIT_MS) {
                relatedGraph.relatedFor(seed, limit, prefetchStreams = false)
            }.orEmpty()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "Related tracks unavailable: ${error.javaClass.simpleName}")
            emptyList()
        }
        return (matched + fallback)
            .filter { it.videoId.isNotBlank() && it.videoId != seed }
            .distinctBy { it.videoId }
            .take(limit)
    }

    suspend fun isSpotifyActive(): Boolean =
        settingsPreferences.settings.first().recommendationSource == RecommendationSource.SPOTIFY &&
            spotifyPreferences.isConnected.first()

    private suspend fun spotifyTracks(
        title: String,
        artist: String,
        durationSeconds: Int?,
        limit: Int,
    ): List<YouTubeMusicTrack> = try {
        val candidates = withTimeoutOrNull(SPOTIFY_WAIT_MS) { spotifyRecommendations.recommendationsFor(
            title = title,
            artist = artist,
            durationMs = durationSeconds?.toLong()?.times(1000L),
            limit = limit.coerceAtMost(MAX_MATCHES_PER_CALL),
        ) }.orEmpty()
        val matched = coroutineScope {
            val semaphore = Semaphore(MAX_CONCURRENT_MATCHES)
            val pending = candidates.take(MAX_MATCHES_PER_CALL).map { candidate ->
                async {
                    val name = candidate.name?.takeIf { it.isNotBlank() } ?: return@async null
                    val primaryArtist = candidate.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: ""
                    val additionalArtists = candidate.artists.drop(1).mapNotNull { it.name?.takeIf(String::isNotBlank) }
                    val artists = if (additionalArtists.isNotEmpty() && !FEAT_REGEX.containsMatchIn(name)) {
                        if (primaryArtist.isNotBlank()) "$primaryArtist feat. ${additionalArtists.joinToString(", ")}" else additionalArtists.joinToString(", ")
                    } else {
                        primaryArtist.ifBlank {
                            candidate.artists.mapNotNull { it.name?.takeIf(String::isNotBlank) }.joinToString(", ")
                        }
                    }
                    val expectedDurationMs = candidate.duration_ms ?: candidate.durationMs
                    semaphore.withPermit {
                        try {
                            withTimeoutOrNull(MATCH_WAIT_MS) {
                                innerTube.findBestMatchOrNull(
                                    name,
                                    artists,
                                    prefetchStreams = false,
                                    expectedDurationMs = expectedDurationMs,
                                )
                            }
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (error: Exception) {
                            // One failed candidate must not discard all good matches.
                            Log.w(TAG, "Recommendation match unavailable: ${error.javaClass.simpleName}")
                            null
                        }
                    }
                }
            }
            val completed = withTimeoutOrNull(MATCH_BATCH_WAIT_MS) { pending.awaitAll() }
            if (completed != null) {
                completed.filterNotNull()
            } else {
                val ready = pending.filter { it.isCompleted }.mapNotNull { it.await() }
                pending.filterNot { it.isCompleted }.forEach { it.cancel() }
                ready
            }
        }.distinctBy { it.videoId }
        Log.i(TAG, "Spotify -> ${matched.size}/${candidates.size} tracks matched on YouTube Music")
        matched
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Log.w(TAG, "Spotify seeds unavailable, keeping YouTube Music: ${error.message}")
        emptyList()
    }

    private companion object {
        const val TAG = "RecommendationRepository"
        const val MAX_CONCURRENT_MATCHES = 4
        const val MAX_MATCHES_PER_CALL = 24
        const val SPOTIFY_WAIT_MS = 1_500L
        const val MATCH_WAIT_MS = 1_500L
        const val MATCH_BATCH_WAIT_MS = 2_500L
        const val FALLBACK_WAIT_MS = 2_500L
        val FEAT_REGEX = Regex("""\b(feat|ft|featuring)\b""", RegexOption.IGNORE_CASE)
    }
}
