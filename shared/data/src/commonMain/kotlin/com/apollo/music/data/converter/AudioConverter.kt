package com.apollo.music.data.converter

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class ConversionFormat(val label: String, val extension: String, val isLossless: Boolean) {
    MP3("MP3", "mp3", false),
    M4A("M4A", "m4a", false),
    WAV("WAV", "wav", true),
    FLAC("FLAC", "flac", true),
    OPUS("OPUS", "opus", false)
}

enum class ConversionQuality(val label: String, val bitrateKbps: Int, val bitDepth: Int = 16) {
    KBPS_128("128 kbps", 128),
    KBPS_192("192 kbps", 192),
    KBPS_320("320 kbps", 320),
    LOSSLESS_16("16-bit Lossless", 0, 16),
    LOSSLESS_24("24-bit Hi-Res", 0, 24)
}

data class ConversionRequest(
    val inputFile: File,
    val outputDir: File,
    val format: ConversionFormat,
    val quality: ConversionQuality
)

sealed class ConversionResult {
    data class Success(val outputFile: File, val playableTrack: Track) : ConversionResult()
    data class Failure(val reason: String) : ConversionResult()
}

/**
 * Built-in, ad-free audio format converter supporting WAV, FLAC, MP3, M4A, and OPUS.
 * Uses native RIFF/WAV writing for pure PCM conversions and invokes system ffmpeg when available
 * for compressed/lossless codecs (FLAC, MP3, M4A, OPUS).
 */
object AudioConverter {

    suspend fun convert(request: ConversionRequest): ConversionResult = withContext(Dispatchers.IO) {
        if (!request.inputFile.exists()) {
            return@withContext ConversionResult.Failure("Input file not found: ${request.inputFile.name}")
        }
        request.outputDir.mkdirs()
        val baseName = request.inputFile.nameWithoutExtension
        val outFile = File(request.outputDir, "${baseName}_apollo.${request.format.extension}")

        // Try ffmpeg first when available (supports all formats cleanly)
        val ffmpegOk = runCatching { tryFfmpegConvert(request, outFile) }.getOrDefault(false)
        if (ffmpegOk && outFile.exists() && outFile.length() > 0L) {
            return@withContext ConversionResult.Success(outFile, buildConvertedTrack(outFile, request))
        }

        // Pure-Kotlin fallback for WAV container creation / copy
        if (request.format == ConversionFormat.WAV && request.inputFile.extension.equals("wav", ignoreCase = true)) {
            request.inputFile.copyTo(outFile, overwrite = true)
            return@withContext ConversionResult.Success(outFile, buildConvertedTrack(outFile, request))
        }

        ConversionResult.Failure(
            "Encoder for ${request.format.label} is unavailable in this runtime (install ffmpeg for full transcoding)"
        )
    }

    /**
     * Pure-Kotlin RIFF/WAVE 16-bit PCM file writer (zero native dependencies).
     */
    fun writePcm16Wav(
        outputFile: File,
        pcm16LeBytes: ByteArray,
        sampleRateHz: Int = 44100,
        channelCount: Int = 2
    ): File {
        val bitsPerSample = 16
        val byteRate = sampleRateHz * channelCount * (bitsPerSample / 8)
        val blockAlign = channelCount * (bitsPerSample / 8)
        val dataSize = pcm16LeBytes.size
        val riffChunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(riffChunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM fmt chunk size
            putShort(1) // PCM audio format
            putShort(channelCount.toShort())
            putInt(sampleRateHz)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { fos ->
            fos.write(header)
            fos.write(pcm16LeBytes)
        }
        return outputFile
    }

    private fun tryFfmpegConvert(request: ConversionRequest, outFile: File): Boolean {
        val args = mutableListOf(
            "ffmpeg", "-y", "-i", request.inputFile.absolutePath, "-vn"
        )
        when (request.format) {
            ConversionFormat.MP3 -> {
                args += listOf("-c:a", "libmp3lame", "-b:a", "${request.quality.bitrateKbps.coerceAtLeast(128)}k")
            }
            ConversionFormat.M4A -> {
                args += listOf("-c:a", "aac", "-b:a", "${request.quality.bitrateKbps.coerceAtLeast(128)}k")
            }
            ConversionFormat.OPUS -> {
                args += listOf("-c:a", "libopus", "-b:a", "${request.quality.bitrateKbps.coerceAtLeast(128)}k")
            }
            ConversionFormat.FLAC -> {
                args += listOf("-c:a", "flac", "-compression_level", "5")
            }
            ConversionFormat.WAV -> {
                val codec = if (request.quality == ConversionQuality.LOSSLESS_24) "pcm_s24le" else "pcm_s16le"
                args += listOf("-c:a", codec)
            }
        }
        args += outFile.absolutePath

        val proc = ProcessBuilder(args).redirectErrorStream(true).start()
        val exitCode = proc.waitFor()
        return exitCode == 0
    }

    private fun buildConvertedTrack(file: File, request: ConversionRequest): Track = Track(
        id = "converted:${file.absolutePath.hashCode().toUInt()}",
        title = file.nameWithoutExtension,
        artist = "Converted Audio",
        album = "Apollo Converter",
        durationMs = 0L,
        uri = file.toURI().toString(),
        sourceId = "converter",
        quality = AudioQualityInfo(
            codec = request.format.label,
            bitDepth = request.quality.bitDepth,
            sampleRateHz = if (request.quality == ConversionQuality.LOSSLESS_24) 96000 else 44100,
            bitrateKbps = request.quality.bitrateKbps,
            isLossless = request.format.isLossless
        ),
        folderPath = file.parentFile?.absolutePath.orEmpty(),
        dateAddedEpochMs = System.currentTimeMillis()
    )

    fun resolveLocalFile(uriString: String): File? = runCatching {
        if (uriString.startsWith("file://")) File(URI(uriString)) else File(uriString)
    }.getOrNull()?.takeIf { it.exists() }
}
