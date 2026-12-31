package com.euphonia.music.data.generate

import com.euphonia.music.data.local.db.SongPlayStatsEntity
import kotlin.math.ln

/**
 * Evidence from the existing device-side playback history. A skip-only row
 * is not a positive signal. Use a bounded score so a looped favourite cannot
 * drown out every other artist or a newly discovered favourite.
 */
internal fun localListeningTaste(
    stats: List<SongPlayStatsEntity>,
    excludedKeys: Set<String>,
    nowMillis: Long,
    limit: Int = 30,
): List<GeneratedTrack> {
    if (limit <= 0) return emptyList()
    val excluded = excludedKeys.mapTo(HashSet()) { it.trim().lowercase() }
    return stats.asSequence()
        .filter { it.title.isNotBlank() && it.artist.isNotBlank() }
        .filterNot { it.artist.equals("Podcast", ignoreCase = true) }
        .filter { it.playCount > 0 || it.totalPlayTimeMs >= 45_000L }
        .filter { row -> row.skipCount <= row.playCount + 1 || row.totalPlayTimeMs >= 180_000L }
        .map { row ->
            val id = row.videoId?.takeIf { Regex("[A-Za-z0-9_-]{11}").matches(it) }
            val song = GeneratedTrack(
                name = row.title,
                artist = row.artist,
                artworkUrl = row.artworkUrl,
                url = id?.let { "https://music.youtube.com/watch?v=$it" }.orEmpty(),
                playcount = row.playCount.coerceAtLeast(0).toLong(),
            )
            val ageDays = ((nowMillis - row.lastPlayedAtMillis).coerceAtLeast(0L) / 86_400_000.0)
            val duration = ln(1.0 + row.totalPlayTimeMs.coerceAtLeast(0L) / 60_000.0)
            val frequency = ln(1.0 + row.playCount.coerceAtLeast(0))
            val skipPenalty = row.skipCount.coerceIn(0, 10) * 0.35
            val score = duration + frequency + 1.5 / (1 + ageDays) - skipPenalty
            song to score
        }
        .filter { (song, _) -> song.key !in excluded }
        .sortedByDescending { it.second }
        .distinctBy { it.first.key }
        .take(limit)
        .map { it.first }
        .toList()
}
