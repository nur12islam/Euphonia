package com.euphonia.music.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsPlaybackClockTest {
    @Test
    fun projectionUsesActualPlaybackSpeed() {
        val clock = LyricsPlaybackClock(1000L)
        assertEquals(1000L, clock.position(1000L, 0L, 1.5f))
        assertEquals(1150L, clock.position(1000L, 100_000_000L, 1.5f))
        assertEquals(1200L, clock.position(1200L, 200_000_000L, 1.5f))
    }

    @Test
    fun stalledSamplesCannotKeepMovingTheLyrics() {
        val clock = LyricsPlaybackClock(1000L)
        clock.position(1000L, 0L, 1f)
        assertEquals(1250L, clock.position(1000L, 3_000_000_000L, 1f))
        assertEquals(1250L, clock.position(1000L, 6_000_000_000L, 1f))
    }

    @Test
    fun shortBackwardSeekSnapsImmediately() {
        val clock = LyricsPlaybackClock(1000L)
        clock.position(1000L, 0L, 1f)
        clock.position(1100L, 100_000_000L, 1f)
        assertEquals(1050L, clock.position(1050L, 150_000_000L, 1f))
    }

    @Test
    fun boundariesFollowRateAndAvoidLongIdleWaits() {
        assertEquals(100L, lyricBoundaryDelay(200L, 2f))
        assertEquals(200L, lyricBoundaryDelay(100L, 0.5f))
        assertNull(lyricBoundaryDelay(300L, 1f))
        assertNull(lyricBoundaryDelay(0L, 1f))
    }
}
