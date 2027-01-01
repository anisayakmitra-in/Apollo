package com.apollo.music.core.dsp

import com.apollo.music.core.model.EqProfile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DspChainTest {

    @Test
    fun bitExactBypassLeavesSamplesIdentical() {
        val chain = DspChain()
        chain.applyProfile(EqProfile(enabled = false, replayGainEnabled = false))
        assertTrue(chain.isBitExactBypass)

        val block = AudioBlock(256)
        block.prepare(frameCount = 64, channelCount = 2, sampleRateHz = 44100)
        for (i in 0 until block.sampleCount) {
            block.samples[i] = sin(2.0 * PI * 440.0 * i / 44100.0).toFloat() * 0.5f
        }
        val snapshot = block.samples.copyOf(block.sampleCount)

        chain.process(block)

        for (i in 0 until block.sampleCount) {
            assertEquals(snapshot[i], block.samples[i], "Sample $i must be bit-identical in bypass")
        }
    }

    @Test
    fun eqBoostsTargetBandAndLimiterPreventsClipping() {
        val chain = DspChain()
        val boostedProfile = EqProfile(
            enabled = true,
            preampDb = 6.0f,
            bandGainsDb = listOf(12f, 12f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            limiterEnabled = true
        )
        chain.applyProfile(boostedProfile)
        chain.configure(44100, 2)
        assertFalse(chain.isBitExactBypass)

        val block = AudioBlock(2048)
        block.prepare(frameCount = 1024, channelCount = 2, sampleRateHz = 44100)
        for (f in 0 until 1024) {
            val s = sin(2.0 * PI * 62.0 * f / 44100.0).toFloat() * 0.6f
            block.samples[f * 2] = s
            block.samples[f * 2 + 1] = s
        }

        chain.process(block)

        var maxPeak = 0f
        for (i in 0 until block.sampleCount) {
            assertTrue(block.samples[i].isFinite())
            maxPeak = maxOf(maxPeak, abs(block.samples[i]))
        }
        assertTrue(maxPeak <= 1.0f, "Peak limiter must keep output <= 1.0, was $maxPeak")
        assertTrue(maxPeak > 0.7f, "Boosted bass should increase output amplitude, was $maxPeak")
    }

    @Test
    fun equalPowerCrossfadePreservesEnergy() {
        for (step in 0..10) {
            val p = step / 10f
            val gains = CrossfadeMath.equalPower(p)
            val energy = gains.outgoing * gains.outgoing + gains.incoming * gains.incoming
            assertTrue(abs(energy - 1.0f) < 1e-4f, "Energy at $p was $energy")
        }
        val mid = CrossfadeMath.equalPower(0.5f)
        val expected = (1.0 / sqrt(2.0)).toFloat()
        assertTrue(abs(mid.outgoing - expected) < 1e-4f)
        assertTrue(abs(mid.incoming - expected) < 1e-4f)
    }

    @Test
    fun pcm16RoundTripPreservesSignal() {
        val original = ByteArray(16)
        val testValues = shortArrayOf(0, 16384, -16384, 32767, -32768, 1234, -4321, 512)
        for (i in testValues.indices) {
            original[i * 2] = (testValues[i].toInt() and 0xFF).toByte()
            original[i * 2 + 1] = ((testValues[i].toInt() shr 8) and 0xFF).toByte()
        }
        val block = AudioBlock(16)
        block.decodePcm16Le(original, 0, original.size, channelCount = 2, sampleRateHz = 44100)
        val encoded = ByteArray(16)
        val written = block.encodePcm16Le(encoded)
        assertEquals(16, written)
        for (i in testValues.indices) {
            val lo = encoded[i * 2].toInt() and 0xFF
            val hi = encoded[i * 2 + 1].toInt()
            val decoded = ((hi shl 8) or lo).toShort()
            assertTrue(abs(decoded - testValues[i]) <= 1, "PCM16 round-trip diff > 1 at $i")
        }
    }

    @Test
    fun parametricLowShelfAndBalanceWorkCorrectly() {
        val chain = DspChain()
        val preset = ShareableEqPreset(
            name = "Bass Shelf + Right Pan",
            preampDb = 0f,
            balance = 0.5f, // Left attenuated by 50%, Right untouched
            limiterEnabled = false,
            bands = listOf(
                ParametricBand(freqHz = 120f, gainDb = 6.0f, qFactor = 0.71f, filterType = EqFilterType.LOW_SHELF)
            )
        )
        chain.applyShareablePreset(preset, enabled = true)
        chain.configure(44100, 2)
        assertFalse(chain.isBitExactBypass)

        val block = AudioBlock(2048)
        block.prepare(frameCount = 1024, channelCount = 2, sampleRateHz = 44100)
        for (f in 0 until 1024) {
            val s = sin(2.0 * PI * 50.0 * f / 44100.0).toFloat() * 0.25f
            block.samples[f * 2] = s
            block.samples[f * 2 + 1] = s
        }
        chain.process(block)

        var peakLeft = 0f
        var peakRight = 0f
        for (f in 512 until 1024) {
            peakLeft = maxOf(peakLeft, abs(block.samples[f * 2]))
            peakRight = maxOf(peakRight, abs(block.samples[f * 2 + 1]))
        }
        assertTrue(peakRight > 0.40f, "6dB Low Shelf at 50Hz should boost right channel > 0.40, was $peakRight")
        assertTrue(abs(peakLeft / peakRight - 0.5f) < 0.05f, "Balance +0.5 should make left ~50% of right")
    }

    @Test
    fun bassBoostAndSpatialDisableBitExactBypassAndModifyAudio() {
        val chain = DspChain()
        chain.configure(48000, 2)
        chain.applyProfile(EqProfile(enabled = false, bassBoostDb = 6f, limiterEnabled = false))
        assertFalse(chain.isBitExactBypass, "Bass Boost > 0 dB must disable bit-exact bypass")

        val block = AudioBlock(4096)
        block.prepare(frameCount = 1024, channelCount = 2, sampleRateHz = 48000)
        var inputEnergy = 0.0
        for (f in 0 until 1024) {
            val s = sin(2.0 * PI * 60.0 * f / 48000.0).toFloat() * 0.25f
            block.samples[f * 2] = s
            block.samples[f * 2 + 1] = s
            inputEnergy += s * s * 2.0
        }
        val inputRms = sqrt(inputEnergy / block.sampleCount)

        chain.process(block)

        var outputEnergy = 0.0
        for (i in 0 until block.sampleCount) {
            assertTrue(block.samples[i].isFinite())
            outputEnergy += block.samples[i] * block.samples[i]
        }
        val outputRms = sqrt(outputEnergy / block.sampleCount)
        assertTrue(outputRms > inputRms * 1.2, "6 dB Bass Boost at 60 Hz should raise RMS ($outputRms vs $inputRms)")

        chain.applyProfile(EqProfile(enabled = false, bassBoostDb = 0f, spatialRoomEnabled = false))
        assertTrue(chain.isBitExactBypass, "Resetting Bass Boost & Spatial Room must restore bit-exact bypass")

        val bypassBlock = AudioBlock(256)
        bypassBlock.prepare(frameCount = 64, channelCount = 2, sampleRateHz = 48000)
        for (i in 0 until bypassBlock.sampleCount) {
            bypassBlock.samples[i] = sin(2.0 * PI * 440.0 * i / 48000.0).toFloat() * 0.4f
        }
        val snapshot = bypassBlock.samples.copyOf(bypassBlock.sampleCount)
        chain.process(bypassBlock)
        for (i in 0 until bypassBlock.sampleCount) {
            assertEquals(snapshot[i], bypassBlock.samples[i], "Sample $i must remain bit-identical after returning to bypass")
        }
    }

    @Test
    fun spatialRoomProducesCrossfeedAndDisablesBypass() {
        val chain = DspChain()
        chain.configure(48000, 2)
        chain.applyProfile(EqProfile(enabled = false, spatialRoomEnabled = true, limiterEnabled = false))
        assertFalse(chain.isBitExactBypass, "Spatial Room must disable bit-exact bypass")

        val block = AudioBlock(2048)
        block.prepare(frameCount = 512, channelCount = 2, sampleRateHz = 48000)
        for (f in 0 until 512) {
            block.samples[f * 2] = if (f < 32) 0.5f else 0f
            block.samples[f * 2 + 1] = 0f
        }

        chain.process(block)

        var maxRight = 0f
        for (f in 0 until 512) {
            maxRight = maxOf(maxRight, abs(block.samples[f * 2 + 1]))
        }
        assertTrue(maxRight > 0.001f, "Spatial Room crossfeed should send energy to right channel, maxRight=$maxRight")
    }
}
