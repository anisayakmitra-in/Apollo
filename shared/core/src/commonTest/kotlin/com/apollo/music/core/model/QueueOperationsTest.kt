package com.apollo.music.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class QueueOperationsTest {

    private fun track(id: String) = Track(
        id = id,
        title = "Track $id",
        artist = "Apollo",
        album = "Album",
        durationMs = 180_000L,
        uri = "file:///$id.flac"
    )

    @Test
    fun insertNextOnEmptyQueueStartsAtZero() {
        val t1 = track("1")
        val (queue, idx) = QueueOps.insertNext(emptyList(), -1, t1)
        assertEquals(listOf(t1), queue)
        assertEquals(0, idx)
    }

    @Test
    fun insertNextMidQueuePlacesDirectlyAfterCurrent() {
        val t1 = track("1")
        val t2 = track("2")
        val t3 = track("3")
        val inserted = track("next")
        val (queue, idx) = QueueOps.insertNext(listOf(t1, t2, t3), 1, inserted)
        assertEquals(listOf(t1, t2, inserted, t3), queue)
        assertEquals(1, idx)
    }

    @Test
    fun appendAddsTrackToEndWithoutChangingCurrentIndex() {
        val t1 = track("1")
        val t2 = track("2")
        val (q1, idx1) = QueueOps.append(emptyList(), -1, t1)
        assertEquals(listOf(t1), q1)
        assertEquals(0, idx1)

        val (q2, idx2) = QueueOps.append(q1, idx1, t2)
        assertEquals(listOf(t1, t2), q2)
        assertEquals(0, idx2)
    }

    @Test
    fun removeAtAdjustsCurrentIndexSafely() {
        val t1 = track("1")
        val t2 = track("2")
        val t3 = track("3")

        // Remove before currentIndex -> currentIndex decrements
        val (qBefore, idxBefore) = QueueOps.removeAt(listOf(t1, t2, t3), currentIndex = 2, removeIndex = 0)
        assertEquals(listOf(t2, t3), qBefore)
        assertEquals(1, idxBefore)

        // Remove after currentIndex -> currentIndex unchanged
        val (qAfter, idxAfter) = QueueOps.removeAt(listOf(t1, t2, t3), currentIndex = 0, removeIndex = 2)
        assertEquals(listOf(t1, t2), qAfter)
        assertEquals(0, idxAfter)

        // Remove currentIndex at end -> clamps to new lastIndex
        val (qAtEnd, idxAtEnd) = QueueOps.removeAt(listOf(t1, t2), currentIndex = 1, removeIndex = 1)
        assertEquals(listOf(t1), qAtEnd)
        assertEquals(0, idxAtEnd)

        // Remove last remaining track -> empty queue and -1
        val (qEmpty, idxEmpty) = QueueOps.removeAt(listOf(t1), currentIndex = 0, removeIndex = 0)
        assertEquals(emptyList(), qEmpty)
        assertEquals(-1, idxEmpty)

        // Out of bounds -> no-op
        val (qOob, idxOob) = QueueOps.removeAt(listOf(t1, t2), currentIndex = 1, removeIndex = 9)
        assertEquals(listOf(t1, t2), qOob)
        assertEquals(1, idxOob)
    }
}
