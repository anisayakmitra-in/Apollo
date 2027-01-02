package com.apollo.music.core.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LrcParserOffsetTest {
    @Test
    fun shiftClampsAtZeroAndRoundTripsSerializedLrc() {
        val lines = listOf(
            LyricLine(startTimeMs = 500L, text = "First line"),
            LyricLine(startTimeMs = 62_340L, text = "Second line")
        )
        val shifted = LrcParser.applyOffset(lines, offsetMs = -1000L)
        assertEquals(0L, shifted[0].startTimeMs)
        assertEquals(61_340L, shifted[1].startTimeMs)

        val lrcText = LrcParser.serialize(shifted)
        assertTrue(lrcText.contains("[00:00.00]First line"))
        assertTrue(lrcText.contains("[01:01.34]Second line"))
    }
}
