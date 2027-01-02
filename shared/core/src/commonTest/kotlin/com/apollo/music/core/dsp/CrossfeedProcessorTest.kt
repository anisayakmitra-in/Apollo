package com.apollo.music.core.dsp

import com.apollo.music.core.model.CrossfeedMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrossfeedProcessorTest {
    @Test
    fun offModeIsInactiveAndBitExact() {
        val proc = CrossfeedProcessor().apply { mode = CrossfeedMode.OFF }
        proc.configure(48000, 2)
        assertFalse(proc.isActive)
        val block = AudioBlock(4).apply {
            prepare(frameCount = 2, channelCount = 2, sampleRateHz = 48000)
            samples[0] = 0.8f; samples[1] = 0.0f; samples[2] = -0.4f; samples[3] = 0.0f
        }
        proc.process(block)
        assertEquals(0.8f, block.samples[0])
        assertEquals(0.0f, block.samples[1])
    }

    @Test
    fun naturalCrossfeedBlendsHardPannedLeftIntoRightWithoutNaN() {
        val proc = CrossfeedProcessor().apply { mode = CrossfeedMode.NATURAL }
        proc.configure(48000, 2)
        assertTrue(proc.isActive)
        val block = AudioBlock(128).apply {
            prepare(frameCount = 64, channelCount = 2, sampleRateHz = 48000)
            for (i in 0 until 128) samples[i] = if (i % 2 == 0) 0.75f else 0.0f
        }
        proc.process(block)
        assertTrue((0 until block.sampleCount).all { !block.samples[it].isNaN() && block.samples[it].isFinite() })
        assertTrue(block.samples[127] > 0.01f, "Expected delayed low-passed left bleed in right channel")
    }

    @Test
    fun emptyBlockDoesNotCrash() {
        val proc = CrossfeedProcessor().apply { mode = CrossfeedMode.STUDIO_NEARFIELD }
        proc.configure(44100, 2)
        val block = AudioBlock(0).apply { prepare(frameCount = 0, channelCount = 2, sampleRateHz = 44100) }
        proc.process(block)
    }
}
