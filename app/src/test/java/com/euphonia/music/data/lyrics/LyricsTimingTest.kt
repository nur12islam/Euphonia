package com.euphonia.music.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LyricsTimingTest {

    @Test
    fun lateFileOffsetShiftsAllRowsAndEnhancedWords() {
        val lines = LyricsRepository.parseLrc(
            "[00:01.0]<00:01.0>Alpha <00:01.5>Beta<00:02.0>\n" +
                "[00:03.0]Gamma\n[offset:+500]",
        )
        assertEquals(listOf(1500L, 3500L), lines.map { it.timeMs })
        assertEquals(listOf(1500L, 2000L), lines[0].syllables.map { it.timeMs })
        assertEquals(listOf(500L, 500L), lines[0].syllables.map { it.durationMs })
    }

    @Test
    fun repeatedEnhancedRowKeepsRelativeWordTiming() {
        val lines = LyricsRepository.parseLrc(
            "[00:01.00][00:11.00]<00:01.00>Alpha <00:01.50>Beta<00:02.00>",
        )
        assertEquals(listOf(1000L, 11000L), lines.map { it.timeMs })
        assertEquals(listOf(11000L, 11500L), lines[1].syllables.map { it.timeMs })
    }

    @Test
    fun negativeOffsetClipsWordStartsAndEndsTogether() {
        val lines = LyricsRepository.parseLrc(
            "[offset:-500]\n[00:00.30]<00:00.30>Alpha <00:00.80>Beta<00:01.00>",
        )
        assertEquals(0L, lines.single().timeMs)
        assertEquals(listOf(0L, 300L), lines.single().syllables.map { it.timeMs })
        assertEquals(listOf(300L, 200L), lines.single().syllables.map { it.durationMs })
    }

    @Test
    fun simultaneousRowsUseTheNextDistinctTimestamp() {
        val lines = LyricsRepository.parseLrc(
            "[00:01.00]Alpha\n[00:01.00](Beta)\n[00:03.00]Gamma",
        )
        assertEquals(listOf(2000L, 2000L, 0L), lines.map { it.durationMs })
        assertEquals(2000L, lines[1].syllables.single().durationMs)
    }

    @Test
    fun timedResultsOutrankPlainWithoutOverridingEqualTimingPreference() {
        val plain = LyricsResult.Success(emptyList(), isSynced = false, plainLyrics = "Synthetic")
        val line = LyricsResult.Success(listOf(LyricLine(1000L, text = "Synthetic")), isSynced = true)
        val word = line.copy(isWordSynced = true)
        assertSame(line, preferLyricTiming(plain, line))
        assertSame(line, preferLyricTiming(line, plain))
        assertSame(line, preferLyricTiming(line, line.copy(source = "Other")))
        assertSame(word, preferLyricTiming(line, word))
        assertSame(word, preferLyricTiming(word, line))
    }
}
