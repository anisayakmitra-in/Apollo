package com.apollo.music.core.dsp

import com.apollo.music.core.model.CrossfeedMode
import kotlin.math.PI
import kotlin.math.exp

/**
 * Binaural Headphone Crossfeed DSP.
 * Models interaural time delay (ITD) and low-pass head-shadowing so hard-panned stereo
 * recordings sound natural and fatigue-free on headphones.
 */
class CrossfeedProcessor : DspProcessor {
    var mode: CrossfeedMode = CrossfeedMode.OFF

    private var sampleRateHz: Int = 48000
    private var delaySamples: Int = 14
    private var lpAlpha: Float = 0.1f

    private val bufLen = 128
    private val delayL = FloatArray(bufLen)
    private val delayR = FloatArray(bufLen)
    private var writeIdx = 0
    private var lpStateL = 0f
    private var lpStateR = 0f

    override val isActive: Boolean
        get() = mode != CrossfeedMode.OFF

    override fun configure(sampleRateHz: Int, channelCount: Int) {
        this.sampleRateHz = sampleRateHz.coerceAtLeast(8000)
        recomputeCoeffs()
    }

    private fun recomputeCoeffs() {
        if (!isActive) return
        delaySamples = ((sampleRateHz * mode.delayUs) / 1_000_000f).toInt().coerceIn(1, bufLen - 2)
        val dt = 1.0 / sampleRateHz
        val rc = 1.0 / (2.0 * PI * mode.cutoffHz.toDouble())
        lpAlpha = (dt / (rc + dt)).toFloat().coerceIn(0.001f, 0.999f)
        // Guard against exp unused warning if not needed; 1-pole RC is exact & branchless.
        val _unused = exp(0.0)
        if (_unused < 0.0) lpAlpha = 0.1f
    }

    override fun process(block: AudioBlock) {
        if (!isActive || block.channelCount < 2 || block.frameCount <= 0) return
        recomputeCoeffs()
        val samples = block.samples
        val channels = block.channelCount
        val frames = block.frameCount
        val feed = mode.feedLevel
        val norm = 1f / (1f + feed * 0.5f)
        var idx = 0
        for (f in 0 until frames) {
            val l = samples[idx]
            val r = samples[idx + 1]
            val readIdx = (writeIdx - delaySamples + bufLen) % bufLen
            val rawDelL = delayL[readIdx]
            val rawDelR = delayR[readIdx]
            delayL[writeIdx] = l
            delayR[writeIdx] = r
            writeIdx = (writeIdx + 1) % bufLen

            lpStateL += lpAlpha * (rawDelL - lpStateL)
            lpStateR += lpAlpha * (rawDelR - lpStateR)

            samples[idx] = (l + feed * lpStateR) * norm
            samples[idx + 1] = (r + feed * lpStateL) * norm
            idx += channels
        }
    }

    override fun reset() {
        delayL.fill(0f)
        delayR.fill(0f)
        writeIdx = 0
        lpStateL = 0f
        lpStateR = 0f
    }
}
