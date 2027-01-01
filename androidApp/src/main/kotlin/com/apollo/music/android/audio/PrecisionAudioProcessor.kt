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

/**
 * Media3 AudioProcessor bridging ExoPlayer PCM buffers to Apollo's shared Float32 DspChain.
 * When EQ and ReplayGain are off, passes bytes straight through for true bit-exact bypass.
 */
@OptIn(UnstableApi::class)
class PrecisionAudioProcessor : BaseAudioProcessor() {
    val dspChain = DspChain()
    private val block = AudioBlock(8192)
    private var scratchBytes = ByteArray(16384)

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
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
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
            // Bit-exact bypass: copy raw PCM untouched without Float32 conversion
            output.put(inputBuffer)
            output.flip()
            return
        }

        if (scratchBytes.size < remaining) {
            scratchBytes = ByteArray(remaining)
        }
        inputBuffer.get(scratchBytes, 0, remaining)
        block.decodePcm16Le(
            bytes = scratchBytes,
            offset = 0,
            byteLength = remaining,
            channelCount = inputAudioFormat.channelCount,
            sampleRateHz = inputAudioFormat.sampleRate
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
