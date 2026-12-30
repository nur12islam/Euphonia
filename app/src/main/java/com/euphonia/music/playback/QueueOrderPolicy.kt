package com.euphonia.music.playback

/** Queue transport decisions independent of Media3 for deterministic tests. */
internal object QueueOrderPolicy {
    /** In shuffle, indices after the current item in the permutation are the upcoming tracks. */
    fun upcomingIndices(playOrder: List<Int>, count: Int, currentIndex: Int): List<Int> {
        if (currentIndex !in 0 until count) return emptyList()
        // A transient timeline update can yield an incomplete order. Fail
        // closed rather than removing arbitrary items from a shuffled queue.
        val validOrder = playOrder.size == count &&
            playOrder.toSet().size == count &&
            playOrder.all { it in 0 until count }
        if (!validOrder) return emptyList()
        return playOrder.drop(playOrder.indexOf(currentIndex) + 1)
    }

    /** Adding to a manually paused, ended queue must not restart playback. */
    fun shouldStartAfterInsert(
        wasEmpty: Boolean,
        wasEnded: Boolean,
        playWhenReady: Boolean,
        atEnd: Boolean = true,
    ): Boolean = wasEmpty || (wasEnded && playWhenReady && atEnd)
}
