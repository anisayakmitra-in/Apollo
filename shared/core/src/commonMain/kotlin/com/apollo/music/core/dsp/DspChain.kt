package com.apollo.music.core.dsp

import com.apollo.music.core.model.EqProfile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tan
import kotlin.math.tanh

interface DspProcessor {
    val isActive: Boolean
    fun configure(sampleRateHz: Int, channelCount: Int)
    fun process(block: AudioBlock)
    fun reset()
}

/**
 * ReplayGain loudness normalization processor.
 * Applies track ReplayGain in dB; self-bypasses when disabled or gain is ~0 dB.
 */
class ReplayGainProcessor : DspProcessor {
    var enabled: Boolean = false
    var trackGainDb: Float = 0f

    override val isActive: Boolean
        get() = enabled && abs(trackGainDb) > 0.01f

    override fun configure(sampleRateHz: Int, channelCount: Int) = Unit

    override fun process(block: AudioBlock) {
        if (!isActive) return
        val linearGain = 10.0.pow(trackGainDb / 20.0).toFloat()
        val samples = block.samples
        val count = block.sampleCount
        for (i in 0 until count) {
            samples[i] *= linearGain
        }
    }

    override fun reset() = Unit
}

/**
 * 10-band Cytomic trapezoidal State-Variable Filter (SVF) peaking EQ + preamp.
 * Numerically stable across sample rates (44.1kHz–192kHz) with zero-allocation hot loop.
 */
class ParametricEqProcessor(
    private val frequenciesHz: FloatArray = EqProfile.BAND_FREQUENCIES_HZ,
    private val qFactor: Float = 1.41f
) : DspProcessor {
    var enabled: Boolean = false
    var preampDb: Float = 0f
    private val gainsDb = FloatArray(frequenciesHz.size)

    private var sampleRateHz: Int = 44100
    private var channelCount: Int = 2

    // Per-band SVF coefficients
    private val a1 = FloatArray(frequenciesHz.size)
    private val a2 = FloatArray(frequenciesHz.size)
    private val a3 = FloatArray(frequenciesHz.size)
    private val m1 = FloatArray(frequenciesHz.size)
    private val bandActive = BooleanArray(frequenciesHz.size)

    // Filter state: [band * maxChannels + channel]
    private var ic1eq = FloatArray(frequenciesHz.size * 8)
    private var ic2eq = FloatArray(frequenciesHz.size * 8)

    override val isActive: Boolean
        get() = enabled && (abs(preampDb) > 0.01f || gainsDb.any { abs(it) > 0.01f })

    fun setGains(newPreampDb: Float, bandGainsDb: List<Float>) {
        preampDb = newPreampDb.coerceIn(-15f, 15f)
        for (b in frequenciesHz.indices) {
            gainsDb[b] = bandGainsDb.getOrElse(b) { 0f }.coerceIn(-15f, 15f)
        }
        recomputeCoefficients()
    }

    override fun configure(sampleRateHz: Int, channelCount: Int) {
        if (this.sampleRateHz != sampleRateHz || this.channelCount != channelCount) {
            this.sampleRateHz = sampleRateHz.coerceAtLeast(8000)
            this.channelCount = channelCount.coerceIn(1, 8)
            val stateSize = frequenciesHz.size * this.channelCount
            if (ic1eq.size < stateSize) {
                ic1eq = FloatArray(stateSize)
                ic2eq = FloatArray(stateSize)
            }
            reset()
        }
        recomputeCoefficients()
    }

    private fun recomputeCoefficients() {
        val sr = sampleRateHz.toDouble()
        for (b in frequenciesHz.indices) {
            val db = gainsDb[b]
            val nyquistLimit = sr * 0.45
            if (abs(db) <= 0.01f || frequenciesHz[b] >= nyquistLimit) {
                bandActive[b] = false
                continue
            }
            bandActive[b] = true
            val a = 10.0.pow(db / 40.0)
            val g = tan(PI * frequenciesHz[b].toDouble() / sr)
            val k = 1.0 / (qFactor.toDouble() * a)
            val cA1 = 1.0 / (1.0 + g * (g + k))
            val cA2 = g * cA1
            val cA3 = g * cA2
            a1[b] = cA1.toFloat()
            a2[b] = cA2.toFloat()
            a3[b] = cA3.toFloat()
            m1[b] = (k * (a * a - 1.0)).toFloat()
        }
    }

    override fun process(block: AudioBlock) {
        if (!isActive) return
        if (block.sampleRateHz != sampleRateHz || block.channelCount != channelCount) {
            configure(block.sampleRateHz, block.channelCount)
        }
        val samples = block.samples
        val frames = block.frameCount
        val channels = block.channelCount
        val preampLinear = 10.0.pow(preampDb / 20.0).toFloat()

        if (abs(preampDb) > 0.01f) {
            val count = frames * channels
            for (i in 0 until count) {
                samples[i] *= preampLinear
            }
        }

        for (b in frequenciesHz.indices) {
            if (!bandActive[b]) continue
            val cA1 = a1[b]
            val cA2 = a2[b]
            val cA3 = a3[b]
            val cM1 = m1[b]
            val bandStateOffset = b * channels
            for (ch in 0 until channels) {
                var s1 = ic1eq[bandStateOffset + ch]
                var s2 = ic2eq[bandStateOffset + ch]
                var idx = ch
                for (f in 0 until frames) {
                    val v0 = samples[idx]
                    val v3 = v0 - s2
                    val v1 = cA1 * s1 + cA2 * v3
                    val v2 = s2 + cA2 * s1 + cA3 * v3
                    s1 = 2f * v1 - s1
                    s2 = 2f * v2 - s2
                    val out = v0 + cM1 * v1
                    samples[idx] = if (out.isFinite()) out else 0f
                    idx += channels
                }
                ic1eq[bandStateOffset + ch] = if (abs(s1) < 1e-20f) 0f else s1
                ic2eq[bandStateOffset + ch] = if (abs(s2) < 1e-20f) 0f else s2
            }
        }
    }

    override fun reset() {
        ic1eq.fill(0f)
        ic2eq.fill(0f)
    }
}

/**
 * Transparent soft-knee peak limiter preventing digital clipping above threshold (~ -1 dBFS).
 */
class PeakLimiterProcessor(
    private val threshold: Float = 0.89125f // -1.0 dBFS
) : DspProcessor {
    var enabled: Boolean = true
    var ceilingHitCount: Long = 0L
        private set

    override val isActive: Boolean
        get() = enabled

    override fun configure(sampleRateHz: Int, channelCount: Int) = Unit

    override fun process(block: AudioBlock) {
        if (!isActive) return
        val samples = block.samples
        val count = block.sampleCount
        val headroom = 1.0f - threshold
        for (i in 0 until count) {
            val x = samples[i]
            val ax = abs(x)
            if (ax > threshold) {
                ceilingHitCount++
                val excess = (ax - threshold) / headroom
                val limited = threshold + headroom * tanh(excess.toDouble()).toFloat()
                samples[i] = if (x >= 0f) limited else -limited
            }
        }
    }

    override fun reset() {
        ceilingHitCount = 0L
    }
}

/**
 * Canonical Float32 DSP chain shared across Android (PrecisionAudioSink) and Desktop (JVM PCM Engine).
 * Guarantees true bit-exact bypass when EQ and ReplayGain are inactive.
 */
class DspChain {
    val replayGain = ReplayGainProcessor()
    val eq = ParametricEqProcessor()
    val limiter = PeakLimiterProcessor()

    /**
     * When true, callers can skip Float32 conversion altogether so 16/24-bit PCM passes
     * byte-identically to the output device.
     */
    val isBitExactBypass: Boolean
        get() = !replayGain.isActive && !eq.isActive

    fun applyProfile(profile: EqProfile, trackReplayGainDb: Float? = null) {
        replayGain.enabled = profile.replayGainEnabled
        replayGain.trackGainDb = trackReplayGainDb ?: 0f
        eq.enabled = profile.enabled
        eq.setGains(profile.preampDb, profile.bandGainsDb)
        limiter.enabled = profile.limiterEnabled
    }

    fun configure(sampleRateHz: Int, channelCount: Int) {
        replayGain.configure(sampleRateHz, channelCount)
        eq.configure(sampleRateHz, channelCount)
        limiter.configure(sampleRateHz, channelCount)
    }

    fun process(block: AudioBlock) {
        if (isBitExactBypass) return
        replayGain.process(block)
        eq.process(block)
        limiter.process(block)
    }

    fun reset() {
        replayGain.reset()
        eq.reset()
        limiter.reset()
    }
}
