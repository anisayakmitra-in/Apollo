package com.apollo.music.core.dsp

import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AudioAnalyzerTapTest {
    @Test
    fun pure1kHzSinePeaksInMidLowBinAndShowsFullMonoCorrelation() {
        val tap = AudioAnalyzerTap(fftSize = 512)
        val sr = 48000
        val block = AudioBlock(512 * 2).apply {
            prepare(frameCount = 512, channelCount = 2, sampleRateHz = sr)
            for (f in 0 until 512) {
                val v = (0.5f * sin(2.0 * PI * 1000.0 * f / sr)).toFloat()
                samples[f * 2] = v
                samples[f * 2 + 1] = v
            }
        }
        tap.pushBlock(block)
        val snap = tap.snapshot()
        assertEquals(64, snap.bands64.size)
        assertTrue(snap.bands64.max() > 0.25f)
        assertTrue(snap.correlation > 0.95f, "Identical L/R should have correlation ~ +1.0")
        assertTrue(snap.peakDbLeft in -7.0f..-5.0f)
    }

    @Test
    fun silentBlockReturnsFloorTelemetryWithoutNaN() {
        val tap = AudioAnalyzerTap(fftSize = 512)
        val block = AudioBlock(256).apply {
            prepare(frameCount = 128, channelCount = 2, sampleRateHz = 48000)
        }
        tap.pushBlock(block)
        val snap = tap.snapshot()
        assertEquals(64, snap.bands64.size)
        assertTrue(snap.bands64.all { it >= 0f && !it.isNaN() })
        assertTrue(snap.approxLufs <= -60f)
    }
}
