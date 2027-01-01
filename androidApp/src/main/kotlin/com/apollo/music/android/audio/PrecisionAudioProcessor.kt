package com.apollo.music.android.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.apollo.music.core.dsp.AudioBlock
import com.apollo.music.core.dsp.DspChain
import com.apollo.music.core.model.EqProfile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Media3 AudioProcessor bridging ExoPlayer PCM buffers to Apollo's shared Float32 DspChain.
 * Supports BOTH native 32-bit Float (C.ENCODING_PCM_FLOAT — zero quantization/downsampling!)
 * and 16-bit PCM (C.ENCODING_PCM_16BIT), with true bit-exact byte passthrough when DSP is neutral.
 */
@OptIn(UnstableApi::class)
class PrecisionAudioProcessor : BaseAudioProcessor() {
    val dspChain = DspChain()
    private var block = AudioBlock(16384)
    private var scratchBytes = ByteArray(32768)

    @Volatile
    private var activeProfile: EqProfile = EqProfile()

    @Volatile
    private var currentReplayGainDb: Float? = null

    val isBitExactBypass: Boolean
        get() = dspChain.isBitExactBypass

    fun updateProfile(profile: EqProfile, trackReplayGainDb: Float? = currentReplayGainDb) {
        activeProfile = profile
        currentReplayGainDb = trackReplayGainDb
        dspChain.applyProfile(profile, trackReplayGainDb)
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        dspChain.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val output = replaceOutputBuffer(remaining)
        if (dspChain.isBitExactBypass) {
            // Bit-exact bypass: copy raw PCM/Float bytes untouched
            output.put(inputBuffer)
            output.flip()
            return
        }

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)

        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            val sampleCount = remaining / 4
            val frameCount = sampleCount / channels
            if (block.samples.size < sampleCount) {
                block = AudioBlock(sampleCount)
            }
            block.prepare(frameCount = frameCount, channelCount = channels, sampleRateHz = sampleRate)
            val src = inputBuffer.slice().order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            src.get(block.samples, 0, frameCount * channels)
            inputBuffer.position(inputBuffer.position() + frameCount * channels * 4)

            dspChain.process(block)

            output.order(ByteOrder.LITTLE_ENDIAN)
            val dst = output.asFloatBuffer()
            dst.put(block.samples, 0, frameCount * channels)
            output.position(frameCount * channels * 4)
            output.flip()
            return
        }

        // PCM 16-bit path
        if (scratchBytes.size < remaining) {
            scratchBytes = ByteArray(remaining)
        }
        val neededSamples = remaining / 2
        if (block.samples.size < neededSamples) {
            block = AudioBlock(neededSamples)
        }
        inputBuffer.get(scratchBytes, 0, remaining)
        block.decodePcm16Le(
            bytes = scratchBytes,
            offset = 0,
            byteLength = remaining,
            channelCount = channels,
            sampleRateHz = sampleRate
        )
        dspChain.process(block)
        val written = block.encodePcm16Le(scratchBytes, 0)
        output.put(scratchBytes, 0, written)
        output.flip()
    }

    override fun onFlush() {
        dspChain.reset()
    }

    override fun onReset() {
        dspChain.reset()
    }
}
