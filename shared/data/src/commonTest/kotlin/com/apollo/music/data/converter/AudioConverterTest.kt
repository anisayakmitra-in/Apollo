package com.apollo.music.data.converter

import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AudioConverterTest {

    @Test
    fun writesValidRiffWaveHeaderAndConvertsToPlayableTrack() = runTest {
        val tempDir = Files.createTempDirectory("apollo_conv_test").toFile()
        try {
            val pcm = ByteArray(44100 * 2 * 2 / 10) // 100ms stereo 16-bit PCM
            val inputWav = File(tempDir, "tone.wav")
            AudioConverter.writePcm16Wav(inputWav, pcm, sampleRateHz = 44100, channelCount = 2)

            assertTrue(inputWav.exists())
            assertEquals(44 + pcm.size.toLong(), inputWav.length())
            val header = inputWav.readBytes().copyOfRange(0, 12).decodeToString()
            assertTrue(header.startsWith("RIFF") && header.endsWith("WAVE"))

            val outDir = File(tempDir, "out")
            val result = AudioConverter.convert(
                ConversionRequest(
                    inputFile = inputWav,
                    outputDir = outDir,
                    format = ConversionFormat.WAV,
                    quality = ConversionQuality.LOSSLESS_16
                )
            )
            assertTrue(result is ConversionResult.Success)
            assertEquals("WAV", result.playableTrack.quality.codec)
            assertTrue(result.playableTrack.quality.isLossless)
            assertTrue(result.outputFile.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
