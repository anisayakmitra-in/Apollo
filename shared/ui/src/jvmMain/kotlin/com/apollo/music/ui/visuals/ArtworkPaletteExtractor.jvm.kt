package com.apollo.music.ui.visuals

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.min

actual suspend fun extractArtworkColors(artworkUri: String?): Pair<Color, Color>? = withContext(Dispatchers.IO) {
    if (artworkUri.isNullOrBlank() || !artworkUri.startsWith("file://")) return@withContext null
    runCatching {
        val file = File(URI(artworkUri))
        if (!file.exists()) return@runCatching null
        val image = ImageIO.read(file) ?: return@runCatching null

        val stepX = max(1, image.width / 24)
        val stepY = max(1, image.height / 24)

        var bestSat = -1f
        var vibrantR = 245
        var vibrantG = 166
        var vibrantB = 35
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0L

        var y = 0
        while (y < image.height) {
            var x = 0
            while (x < image.width) {
                val rgb = image.getRGB(x, y)
                val r = (rgb shr 16) and 0xFF
                val g = (rgb shr 8) and 0xFF
                val b = rgb and 0xFF
                sumR += r
                sumG += g
                sumB += b
                count++

                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val sat = if (maxC > 24) (maxC - minC).toFloat() / maxC.toFloat() else 0f
                val luma = (r * 0.299f + g * 0.587f + b * 0.114f) / 255f
                if (luma in 0.2f..0.85f && sat > bestSat) {
                    bestSat = sat
                    vibrantR = r
                    vibrantG = g
                    vibrantB = b
                }
                x += stepX
            }
            y += stepY
        }

        if (count == 0L) return@runCatching null
        val avgR = ((sumR / count) * 0.65).toInt().coerceIn(0, 255)
        val avgG = ((sumG / count) * 0.65).toInt().coerceIn(0, 255)
        val avgB = ((sumB / count) * 0.65).toInt().coerceIn(0, 255)

        Color(vibrantR, vibrantG, vibrantB) to Color(avgR, avgG, avgB)
    }.getOrNull()
}
