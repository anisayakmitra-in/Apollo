package com.apollo.music.core.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LrcParserTest {

    @Test
    fun parsesStandardSyncedLrcAndActiveLine() {
        val raw = """
            [ar:Test Artist]
            [ti:Fly High]
            [00:05.00]First line
            [00:10.50]Second line
            [00:20.00]Third line
        """.trimIndent()

        val parsed = LrcParser.parse(raw)
        assertTrue(parsed.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals(5_000L, parsed.lines[0].startTimeMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(10_500L, parsed.lines[1].startTimeMs)

        assertEquals(-1, parsed.activeLineIndex(2_000L))
        assertEquals(0, parsed.activeLineIndex(5_000L))
        assertEquals(1, parsed.activeLineIndex(15_000L))
        assertEquals(2, parsed.activeLineIndex(25_000L))
    }

    @Test
    fun parsesEnhancedWordSyncedLrc() {
        val raw = "[00:12.00]<00:12.00>Wings <00:12.40>of <00:12.80>wax"
        val parsed = LrcParser.parse(raw)

        assertTrue(parsed.isSynced)
        assertEquals(1, parsed.lines.size)
        assertEquals("Wings of wax", parsed.lines[0].text)
        assertEquals(3, parsed.lines[0].words.size)
        assertEquals(0, parsed.activeWordIndex(0, 12_100L))
        assertEquals(1, parsed.activeWordIndex(0, 12_500L))
        assertEquals(2, parsed.activeWordIndex(0, 13_000L))
    }

    @Test
    fun fallsBackToPlainLyricsWhenNoTimestampsPresent() {
        val raw = "Line one\nLine two"
        val parsed = LrcParser.parse(raw)
        assertFalse(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(-1, parsed.activeLineIndex(1000L))
    }
}
