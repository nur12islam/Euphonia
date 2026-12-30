package com.euphonia.music.ui.player

import kotlin.math.roundToLong

/** Clock measured from authoritative player samples, never from wall time alone. */
internal class LyricsPlaybackClock(initialPositionMs: Long) {
    private var lastSampleMs = initialPositionMs
    private var sampleNanos = -1L
    private var shownMs = initialPositionMs

    fun position(sampleMs: Long, nowNanos: Long, speed: Float): Long {
        if (sampleNanos < 0L || sampleMs != lastSampleMs) {
            if (sampleMs < lastSampleMs || kotlin.math.abs(sampleMs - shownMs) > 300L) {
                shownMs = sampleMs
            }
            lastSampleMs = sampleMs
            sampleNanos = nowNanos
        }
        val rate = validLyricsPlaybackSpeed(speed)
        val elapsedMs = ((nowNanos - sampleNanos).coerceAtLeast(0L) / 1_000_000.0)
            .coerceAtMost(LINE_BOUNDARY_WAKE_WINDOW_MS.toDouble())
        val projected = sampleMs + (elapsedMs * rate).roundToLong()
        // Never advance indefinitely while the samples stop (buffering, a
        // suspended lifecycle, or a stalled audio sink). Keep ordinary sample
        // jitter smooth without suppressing a genuine backward seek.
        val upper = sampleMs + (LINE_BOUNDARY_WAKE_WINDOW_MS * rate.toDouble()).roundToLong()
        shownMs = maxOf(shownMs, projected).coerceIn(sampleMs, upper)
        return shownMs
    }
}

internal fun validLyricsPlaybackSpeed(speed: Float): Float =
    speed.takeIf { it.isFinite() && it > 0f } ?: 1f

/** Convert time to the next lyric in media milliseconds into real wait time. */
internal fun lyricBoundaryDelay(mediaDeltaMs: Long, speed: Float): Long? =
    if (mediaDeltaMs <= 0L) null else {
        val realMs = kotlin.math.ceil(mediaDeltaMs / validLyricsPlaybackSpeed(speed).toDouble()).toLong()
        realMs.takeIf { it in 1L..LINE_BOUNDARY_WAKE_WINDOW_MS }
    }
