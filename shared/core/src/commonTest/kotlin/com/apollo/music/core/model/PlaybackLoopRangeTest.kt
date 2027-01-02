package com.apollo.music.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackLoopRangeTest {
    @Test
    fun rejectsInvertedOrTinyLoopsAndTriggersAtEndBound() {
        assertNull(PlaybackLoopRange(5000L, 4000L).normalized(180_000L))
        assertNull(PlaybackLoopRange(5000L, 5300L).normalized(180_000L))

        val valid = PlaybackLoopRange(10_000L, 25_000L).normalized(180_000L)!!
        assertEquals(10_000L, valid.startMs)
        assertFalse(valid.shouldSeekBack(24_900L))
        assertTrue(valid.shouldSeekBack(25_050L))
    }
}
