package com.euphonia.music.data.generate

import com.euphonia.music.data.local.db.SongPlayStatsEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LocalListeningTasteTest {
    private val now = 1_000_000_000L
    private fun row(
        title: String,
        artist: String = "Synthetic artist",
        millis: Long = 0,
        plays: Int = 0,
        skips: Int = 0,
        ageDays: Long = 0,
        videoId: String? = null,
    ) = SongPlayStatsEntity(
        trackKey = "$title|$artist".lowercase(),
        title = title,
        artist = artist,
        videoId = videoId,
        totalPlayTimeMs = millis,
        playCount = plays,
        skipCount = skips,
        lastPlayedAtMillis = now - ageDays * 86_400_000L,
    )

    @Test
    fun ignoresSkipsExplicitExclusionsAndPodcasts() {
        val stats = listOf(
            row("Loved", millis = 240_000, plays = 2, videoId = "synthetic01"),
            row("Skipped", millis = 2_000, skips = 4),
            row("Excluded", millis = 240_000, plays = 4),
            row("Podcast sample", artist = "Podcast", millis = 180_000, plays = 1),
        )
        val result = localListeningTaste(stats, setOf("excluded|synthetic artist"), now)
        assertThat(result.map { it.name }).containsExactly("Loved")
        assertThat(result.single().url).isEqualTo("https://music.youtube.com/watch?v=synthetic01")
    }

    @Test
    fun prefersRecentMeaningfulPlayOverSkipHeavyAndOld() {
        val stats = listOf(
            row("Older", millis = 180_000, plays = 1, ageDays = 20),
            row("Recent", millis = 180_000, plays = 1),
            row("Often skipped", millis = 90_000, plays = 1, skips = 8),
        )
        assertThat(localListeningTaste(stats, emptySet(), now).map { it.name })
            .containsExactly("Recent", "Older").inOrder()
    }

    @Test
    fun deduplicatesAndRespectsLimit_withoutTreatingLocalPathAsVideoId() {
        val stats = listOf(
            row("First", millis = 300_000, plays = 2, videoId = "/private/local.mp3"),
            row(" First ", millis = 200_000, plays = 1),
            row("Second", millis = 100_000, plays = 1),
        )
        val result = localListeningTaste(stats, emptySet(), now, limit = 1)
        assertThat(result.map { it.name }).containsExactly("First")
        assertThat(result.single().url).isEmpty()
    }
}
