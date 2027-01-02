package com.apollo.music.core.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class CrossfadeCurve {
    EQUAL_POWER,
    LOGARITHMIC
}

/**
 * Equal-power crossfade and micro-fade curves.
 */
object CrossfadeMath {
    data class GainPair(val outgoing: Float, val incoming: Float)

    /**
     * Equal-power sin/cos crossfade curve for progress in [0f, 1f].
     * Preserves perceived loudness across the transition midpoint (outgoing^2 + incoming^2 == 1).
     */
    fun equalPower(progress: Float): GainPair {
        val p = progress.coerceIn(0f, 1f).toDouble()
        val angle = p * (PI / 2.0)
        return GainPair(
            outgoing = cos(angle).toFloat(),
            incoming = sin(angle).toFloat()
        )
    }

    /**
     * Smooth raised-cosine micro-fade envelope for zero-pop pause/resume/skip transitions.
     */
    fun microFadeGain(progress: Float, fadeIn: Boolean): Float {
        val p = progress.coerceIn(0f, 1f).toDouble()
        val smooth = 0.5 * (1.0 - cos(PI * p))
        return if (fadeIn) smooth.toFloat() else (1.0 - smooth).toFloat()
    }
}
