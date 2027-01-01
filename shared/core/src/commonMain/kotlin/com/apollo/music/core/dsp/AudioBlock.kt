package com.apollo.music.core.dsp

/**
 * Reusable zero-allocation interleaved Float32 audio block.
 * Samples are normalized in [-1.0f, 1.0f] and laid out as [L0, R0, L1, R1, ...].
 */
class AudioBlock(initialCapacitySamples: Int = 4096) {
    var samples: FloatArray = FloatArray(initialCapacitySamples)
        private set
    var frameCount: Int = 0
        private set
    var channelCount: Int = 2
        private set
    var sampleRateHz: Int = 44100
        private set

    val sampleCount: Int
        get() = frameCount * channelCount

    fun prepare(frameCount: Int, channelCount: Int, sampleRateHz: Int) {
        val needed = frameCount * channelCount
        if (samples.size < needed) {
            samples = FloatArray(needed)
        }
        this.frameCount = frameCount
        this.channelCount = channelCount
        this.sampleRateHz = sampleRateHz
    }

    /** Decode little-endian signed 16-bit PCM bytes into Float32 samples. */
    fun decodePcm16Le(bytes: ByteArray, offset: Int, byteLength: Int, channelCount: Int, sampleRateHz: Int) {
        val totalSamples = byteLength / 2
        val frames = totalSamples / channelCount
        prepare(frames, channelCount, sampleRateHz)
        var byteIdx = offset
        for (i in 0 until totalSamples) {
            val lo = bytes[byteIdx].toInt() and 0xFF
            val hi = bytes[byteIdx + 1].toInt()
            val sample16 = (hi shl 8) or lo
            samples[i] = sample16 / 32768.0f
            byteIdx += 2
        }
    }

    /** Encode Float32 samples back into little-endian signed 16-bit PCM bytes. */
    fun encodePcm16Le(outBytes: ByteArray, offset: Int = 0): Int {
        val totalSamples = sampleCount
        var byteIdx = offset
        for (i in 0 until totalSamples) {
            val clamped = samples[i].coerceIn(-1.0f, 1.0f)
            val scaled = (clamped * 32767.0f).toInt().coerceIn(-32768, 32767)
            outBytes[byteIdx] = (scaled and 0xFF).toByte()
            outBytes[byteIdx + 1] = ((scaled shr 8) and 0xFF).toByte()
            byteIdx += 2
        }
        return totalSamples * 2
    }
}
