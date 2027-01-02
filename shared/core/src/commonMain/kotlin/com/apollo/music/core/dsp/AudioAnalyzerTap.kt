package com.apollo.music.core.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class AudioTelemetrySnapshot(
    val bands64: List<Float> = List(64) { 0f },
    val peakDbLeft: Float = -96f,
    val peakDbRight: Float = -96f,
    val approxLufs: Float = -96f,
    val correlation: Float = 1f
)

/**
 * Lock-free-friendly 512-point Cooley-Tukey radix-2 FFT + True-Peak dBFS, approx LUFS,
 * and stereo phase correlation meter. Read-only tap: never mutates AudioBlock samples.
 */
class AudioAnalyzerTap(val fftSize: Int = 512) {
    private val ring = FloatArray(fftSize)
    private var ringIdx = 0
    private var sampleRateHz = 48000

    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val window = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }

    private var peakL = 0f
    private var peakR = 0f
    private var rmsAccum = 0.0
    private var rmsCount = 0
    private var corrNum = 0.0
    private var corrDenL = 0.0
    private var corrDenR = 0.0

    private val smoothedBands = FloatArray(64)

    fun pushBlock(block: AudioBlock) {
        if (block.frameCount <= 0 || block.channelCount <= 0) return
        sampleRateHz = block.sampleRateHz.coerceAtLeast(8000)
        val samples = block.samples
        val ch = block.channelCount
        val frames = block.frameCount

        var pL = 0f
        var pR = 0f
        var sumSq = 0.0
        var cNum = 0.0
        var cL = 0.0
        var cR = 0.0

        var idx = 0
        for (f in 0 until frames) {
            val l = samples[idx]
            val r = if (ch >= 2) samples[idx + 1] else l
            val mono = 0.5f * (l + r)
            ring[ringIdx] = mono
            ringIdx = (ringIdx + 1) % fftSize

            val absL = kotlin.math.abs(l)
            val absR = kotlin.math.abs(r)
            if (absL > pL) pL = absL
            if (absR > pR) pR = absR

            sumSq += (l * l + r * r) * 0.5
            cNum += (l * r).toDouble()
            cL += (l * l).toDouble()
            cR += (r * r).toDouble()

            idx += ch
        }

        peakL = max(pL, peakL * 0.72f)
        peakR = max(pR, peakR * 0.72f)
        rmsAccum = sumSq
        rmsCount = frames
        corrNum = cNum
        corrDenL = cL
        corrDenR = cR
    }

    fun snapshot(): AudioTelemetrySnapshot {
        // Copy ring into FFT buffers with Hann window
        for (i in 0 until fftSize) {
            val s = ring[(ringIdx + i) % fftSize]
            real[i] = s * window[i]
            imag[i] = 0f
        }

        fftInPlace(real, imag)

        val half = fftSize / 2
        val minFreq = 25.0
        val maxFreq = (sampleRateHz / 2.0).coerceAtLeast(4000.0)
        val logRatio = ln(maxFreq / minFreq)

        for (b in 0 until 64) {
            val fLow = minFreq * kotlin.math.exp(logRatio * b / 64.0)
            val fHigh = minFreq * kotlin.math.exp(logRatio * (b + 1) / 64.0)
            val binLow = ((fLow * fftSize) / sampleRateHz).toInt().coerceIn(1, half - 1)
            val binHigh = ((fHigh * fftSize) / sampleRateHz).toInt().coerceIn(binLow, half - 1)

            var maxMag = 0f
            for (k in binLow..binHigh) {
                val re = real[k]
                val im = imag[k]
                val mag = sqrt(re * re + im * im) / (fftSize * 0.25f)
                if (mag > maxMag) maxMag = mag
            }
            val db = 20f * log10(maxMag.coerceAtLeast(1e-5f))
            val norm = ((db + 60f) / 60f).coerceIn(0f, 1f)
            smoothedBands[b] = if (norm > smoothedBands[b]) norm else smoothedBands[b] * 0.80f + norm * 0.20f
        }

        val peakDbL = (20f * log10(peakL.coerceAtLeast(1e-5f))).coerceIn(-96f, 6f)
        val peakDbR = (20f * log10(peakR.coerceAtLeast(1e-5f))).coerceIn(-96f, 6f)
        val rms = if (rmsCount > 0) sqrt(rmsAccum / rmsCount).toFloat() else 0f
        val lufs = (20f * log10(rms.coerceAtLeast(1e-5f)) - 0.691f).coerceIn(-96f, 6f)
        val denom = sqrt(corrDenL * corrDenR)
        val corr = if (denom > 1e-9) (corrNum / denom).toFloat().coerceIn(-1f, 1f) else 1f

        return AudioTelemetrySnapshot(
            bands64 = smoothedBands.toList(),
            peakDbLeft = peakDbL,
            peakDbRight = peakDbR,
            approxLufs = lufs,
            correlation = corr
        )
    }

    fun reset() {
        ring.fill(0f)
        ringIdx = 0
        peakL = 0f
        peakR = 0f
        rmsAccum = 0.0
        rmsCount = 0
        smoothedBands.fill(0f)
    }

    private fun fftInPlace(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang).toFloat()
            val wLenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                val halfLen = len shr 1
                for (k in 0 until halfLen) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + halfLen] * wRe - im[i + k + halfLen] * wIm
                    val vIm = re[i + k + halfLen] * wIm + im[i + k + halfLen] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + halfLen] = uRe - vRe
                    im[i + k + halfLen] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }
}
