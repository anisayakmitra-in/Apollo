package com.apollo.music.core.dsp

import com.apollo.music.core.model.EqProfile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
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
 * Stereo L/R balance processor (-1.0 = full left, 0.0 = center/bypass, +1.0 = full right).
 */
class BalanceProcessor : DspProcessor {
    var balance: Float = 0f

    override val isActive: Boolean
        get() = abs(balance) > 0.005f

    override fun configure(sampleRateHz: Int, channelCount: Int) = Unit

    override fun process(block: AudioBlock) {
        if (!isActive || block.channelCount < 2) return
        val b = balance.coerceIn(-1f, 1f)
        val leftGain = if (b > 0f) 1f - b else 1f
        val rightGain = if (b < 0f) 1f + b else 1f
        val samples = block.samples
        val channels = block.channelCount
        val frames = block.frameCount
        var idx = 0
        for (f in 0 until frames) {
            samples[idx] *= leftGain
            samples[idx + 1] *= rightGain
            idx += channels
        }
    }

    override fun reset() = Unit
}

/**
 * Arbitrary-band Cytomic trapezoidal State-Variable Filter (SVF) Parametric & Graphic EQ.
 * Supports up to 32 bands with PEAKING, LOW_SHELF, HIGH_SHELF, LOW_PASS, and HIGH_PASS filters
 * so Poweramp JSON and AutoEQ / Squiglink presets run natively at exact frequency and Q.
 */
class ParametricEqProcessor(
    private val defaultFrequenciesHz: FloatArray = EqProfile.BAND_FREQUENCIES_HZ,
    private val defaultQ: Float = 1.41f
) : DspProcessor {
    companion object {
        private const val MAX_BANDS = 32
    }

    var enabled: Boolean = false
    var preampDb: Float = 0f

    private var bands: List<ParametricBand> = defaultFrequenciesHz.map { hz ->
        ParametricBand(freqHz = hz, gainDb = 0f, qFactor = defaultQ, filterType = EqFilterType.PEAKING)
    }

    private var sampleRateHz: Int = 44100
    private var channelCount: Int = 2

    // Per-band Cytomic SVF coefficients
    private val a1 = FloatArray(MAX_BANDS)
    private val a2 = FloatArray(MAX_BANDS)
    private val a3 = FloatArray(MAX_BANDS)
    private val m0 = FloatArray(MAX_BANDS)
    private val m1 = FloatArray(MAX_BANDS)
    private val m2 = FloatArray(MAX_BANDS)
    private val bandActive = BooleanArray(MAX_BANDS)

    // Filter state: [band * channelCount + channel]
    private var ic1eq = FloatArray(MAX_BANDS * 8)
    private var ic2eq = FloatArray(MAX_BANDS * 8)

    override val isActive: Boolean
        get() = enabled && (abs(preampDb) > 0.01f || bands.any { b ->
            b.enabled && (b.filterType == EqFilterType.LOW_PASS || b.filterType == EqFilterType.HIGH_PASS || abs(b.gainDb) > 0.01f)
        })

    fun setGains(newPreampDb: Float, bandGainsDb: List<Float>) {
        preampDb = newPreampDb.coerceIn(-15f, 15f)
        bands = defaultFrequenciesHz.mapIndexed { idx, hz ->
            ParametricBand(
                freqHz = hz,
                gainDb = bandGainsDb.getOrElse(idx) { 0f }.coerceIn(-15f, 15f),
                qFactor = defaultQ,
                filterType = EqFilterType.PEAKING
            )
        }
        recomputeCoefficients()
    }

    fun setParametricBands(newPreampDb: Float, newBands: List<ParametricBand>) {
        preampDb = newPreampDb.coerceIn(-15f, 15f)
        bands = newBands.take(MAX_BANDS)
        reset()
        recomputeCoefficients()
    }

    override fun configure(sampleRateHz: Int, channelCount: Int) {
        if (this.sampleRateHz != sampleRateHz || this.channelCount != channelCount) {
            this.sampleRateHz = sampleRateHz.coerceAtLeast(8000)
            this.channelCount = channelCount.coerceIn(1, 8)
            val stateSize = MAX_BANDS * this.channelCount
            if (ic1eq.size < stateSize) {
                ic1eq = FloatArray(stateSize)
                ic2eq = FloatArray(stateSize)
            }
            reset()
        }
        recomputeCoefficients()
    }

    private fun recomputeCoefficients() {
        bandActive.fill(false)
        val sr = sampleRateHz.toDouble()
        val nyquistLimit = sr * 0.45

        for (b in bands.indices) {
            if (b >= MAX_BANDS) break
            val band = bands[b]
            val isPassFilter = band.filterType == EqFilterType.LOW_PASS || band.filterType == EqFilterType.HIGH_PASS
            if (!band.enabled || band.freqHz >= nyquistLimit || band.freqHz < 10f || (!isPassFilter && abs(band.gainDb) <= 0.01f)) {
                continue
            }
            bandActive[b] = true
            val q = band.qFactor.toDouble().coerceIn(0.1, 12.0)
            val a = 10.0.pow(band.gainDb.coerceIn(-15f, 15f) / 40.0)
            val gBase = tan(PI * band.freqHz.toDouble() / sr)

            val g: Double
            val k: Double
            val cM0: Double
            val cM1: Double
            val cM2: Double

            when (band.filterType) {
                EqFilterType.PEAKING -> {
                    g = gBase
                    k = 1.0 / (q * a)
                    cM0 = 1.0
                    cM1 = k * (a * a - 1.0)
                    cM2 = 0.0
                }
                EqFilterType.LOW_SHELF -> {
                    g = gBase / sqrt(a)
                    k = 1.0 / q
                    cM0 = 1.0
                    cM1 = k * (a - 1.0)
                    cM2 = a * a - 1.0
                }
                EqFilterType.HIGH_SHELF -> {
                    g = gBase * sqrt(a)
                    k = 1.0 / q
                    cM0 = a * a
                    cM1 = k * (1.0 - a) * a
                    cM2 = 1.0 - a * a
                }
                EqFilterType.LOW_PASS -> {
                    g = gBase
                    k = 1.0 / q
                    cM0 = 0.0
                    cM1 = 0.0
                    cM2 = 1.0
                }
                EqFilterType.HIGH_PASS -> {
                    g = gBase
                    k = 1.0 / q
                    cM0 = 1.0
                    cM1 = -k
                    cM2 = -1.0
                }
            }

            val cA1 = 1.0 / (1.0 + g * (g + k))
            val cA2 = g * cA1
            val cA3 = g * cA2
            a1[b] = cA1.toFloat()
            a2[b] = cA2.toFloat()
            a3[b] = cA3.toFloat()
            m0[b] = cM0.toFloat()
            m1[b] = cM1.toFloat()
            m2[b] = cM2.toFloat()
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

        for (b in bands.indices) {
            if (b >= MAX_BANDS || !bandActive[b]) continue
            val cA1 = a1[b]
            val cA2 = a2[b]
            val cA3 = a3[b]
            val cM0 = m0[b]
            val cM1 = m1[b]
            val cM2 = m2[b]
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
                    val out = cM0 * v0 + cM1 * v1 + cM2 * v2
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
 * Mid/Side stereo width processor (0% = mono, 100% = neutral/bit-exact bypass, 200% = expanded stage).
 */
class StereoWidthProcessor : DspProcessor {
    var widthPct: Float = 100f

    override val isActive: Boolean
        get() = abs(widthPct - 100f) > 0.5f

    override fun configure(sampleRateHz: Int, channelCount: Int) = Unit

    override fun process(block: AudioBlock) {
        if (!isActive || block.channelCount < 2) return
        val sideScale = (widthPct.coerceIn(0f, 200f) / 100f)
        val samples = block.samples
        val channels = block.channelCount
        val frames = block.frameCount
        var idx = 0
        for (f in 0 until frames) {
            val l = samples[idx]
            val r = samples[idx + 1]
            val mid = 0.5f * (l + r)
            val side = 0.5f * (l - r) * sideScale
            samples[idx] = mid + side
            samples[idx + 1] = mid - side
            idx += channels
        }
    }

    override fun reset() = Unit
}

/**
 * Canonical Float32 DSP chain shared across Android and Desktop playback engines.
 * Guarantees true bit-exact bypass when EQ, ReplayGain, Stereo Width, and Balance are neutral.
 */
class DspChain {
    val replayGain = ReplayGainProcessor()
    val eq = ParametricEqProcessor()
    val stereoWidth = StereoWidthProcessor()
    val balance = BalanceProcessor()
    val limiter = PeakLimiterProcessor()

    /**
     * When true, callers can skip Float32 conversion altogether so 16/24-bit PCM passes
     * byte-identically to the output device.
     */
    val isBitExactBypass: Boolean
        get() = !replayGain.isActive && !eq.isActive && !stereoWidth.isActive && !balance.isActive

    fun applyProfile(profile: EqProfile, trackReplayGainDb: Float? = null) {
        replayGain.enabled = profile.replayGainEnabled
        replayGain.trackGainDb = trackReplayGainDb ?: 0f
        eq.enabled = profile.enabled
        eq.setGains(profile.preampDb, profile.bandGainsDb)
        stereoWidth.widthPct = profile.stereoWidthPct
        balance.balance = profile.balance
        limiter.enabled = profile.limiterEnabled
    }

    /** Applies an imported parametric JSON or AutoEQ preset at exact frequencies & Q. */
    fun applyShareablePreset(preset: ShareableEqPreset, enabled: Boolean = true) {
        eq.enabled = enabled
        eq.setParametricBands(preset.preampDb, preset.bands)
        balance.balance = preset.balance
        limiter.enabled = preset.limiterEnabled
    }

    fun configure(sampleRateHz: Int, channelCount: Int) {
        replayGain.configure(sampleRateHz, channelCount)
        eq.configure(sampleRateHz, channelCount)
        stereoWidth.configure(sampleRateHz, channelCount)
        balance.configure(sampleRateHz, channelCount)
        limiter.configure(sampleRateHz, channelCount)
    }

    fun process(block: AudioBlock) {
        if (isBitExactBypass) return
        replayGain.process(block)
        eq.process(block)
        stereoWidth.process(block)
        balance.process(block)
        limiter.process(block)
    }

    fun reset() {
        replayGain.reset()
        eq.reset()
        stereoWidth.reset()
        balance.reset()
        limiter.reset()
    }
}
