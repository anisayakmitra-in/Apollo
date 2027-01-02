package com.apollo.music.core.dsp

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Smart digital silence detector and energy-matched crossfade curve selector.
 */
object SilenceDetector {
    fun isSilentBlock(block: AudioBlock, thresholdDb: Float = -60f): Boolean {
        val count = block.sampleCount
        if (count <= 0) return true
        val thresholdAmp = 10.0.pow(thresholdDb / 20.0).toFloat()
        var sumSq = 0.0
        val samples = block.samples
        for (i in 0 until count) {
            val s = samples[i]
            if (s.isNaN() || s.isInfinite()) continue
            sumSq += (s * s).toDouble()
        }
        val rms = sqrt(sumSq / count).toFloat()
        return rms <= thresholdAmp
    }

    fun selectOptimalCrossfadeCurve(outgoingRms: Float, incomingRms: Float): CrossfadeCurve {
        return if (abs(outgoingRms - incomingRms) > 0.12f) {
            CrossfadeCurve.LOGARITHMIC
        } else {
            CrossfadeCurve.EQUAL_POWER
        }
    }
}
