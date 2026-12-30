package com.euphonia.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueOrderPolicyTest {
    @Test fun shuffledUpcomingFollowsActualOrderRatherThanPhysicalIndex() {
        assertEquals(listOf(0, 3), QueueOrderPolicy.upcomingIndices(listOf(2, 1, 0, 3), 4, 1))
    }

    @Test fun lastShuffledItemHasNoUpcomingTracks() {
        assertEquals(emptyList<Int>(), QueueOrderPolicy.upcomingIndices(listOf(3, 2, 1, 0), 4, 0))
    }

    @Test fun incompleteTimelineDoesNotRemoveArbitraryItems() {
        assertEquals(emptyList<Int>(), QueueOrderPolicy.upcomingIndices(listOf(1, 3), 4, 1))
        assertEquals(emptyList<Int>(), QueueOrderPolicy.upcomingIndices(emptyList(), 0, -1))
    }

    @Test fun addingTrackDoesNotRestartManuallyPausedQueue() {
        assertFalse(QueueOrderPolicy.shouldStartAfterInsert(false, true, false))
        assertFalse(QueueOrderPolicy.shouldStartAfterInsert(false, false, false))
        assertFalse(QueueOrderPolicy.shouldStartAfterInsert(false, true, true, atEnd = false))
    }

    @Test fun firstTrackOrNaturallyEndedPlayingQueueCanStart() {
        assertTrue(QueueOrderPolicy.shouldStartAfterInsert(true, false, false))
        assertTrue(QueueOrderPolicy.shouldStartAfterInsert(false, true, true))
    }
}
