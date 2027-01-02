package com.apollo.music.core.dsp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SilenceDetectorTest {
    @Test
    fun detectsDigitalSilenceBelowThreshold() {
        val silent = AudioBlock(128).apply {
            prepare(frameCount = 64, channelCount = 2, sampleRateHz = 48000)
            for (i in 0 until 128) samples[i] = 0.0001f
        }
        val loud = AudioBlock(128).apply {
            prepare(frameCount = 64, channelCount = 2, sampleRateHz = 48000)
            for (i in 0 until 128) samples[i] = 0.2f
        }
        assertTrue(SilenceDetector.isSilentBlock(silent, thresholdDb = -60f))
        assertFalse(SilenceDetector.isSilentBlock(loud, thresholdDb = -60f))
    }

    @Test
    fun selectsEqualPowerForMatchedEnergyAndLogarithmicForDynamicMismatch() {
        assertEquals(CrossfadeCurve.EQUAL_POWER, SilenceDetector.selectOptimalCrossfadeCurve(0.25f, 0.24f))
        assertEquals(CrossfadeCurve.LOGARITHMIC, SilenceDetector.selectOptimalCrossfadeCurve(0.40f, 0.08f))
    }
}
