package com.apollo.music.ui.visuals

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object AndroidArtworkPaletteContext {
    @Volatile
    var appContext: Context? = null
}

actual suspend fun extractArtworkColors(artworkUri: String?): Pair<Color, Color>? = withContext(Dispatchers.IO) {
    if (artworkUri.isNullOrBlank()) return@withContext null
    runCatching {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        val bitmap = when {
            artworkUri.startsWith("content://") -> {
                val ctx = AndroidArtworkPaletteContext.appContext ?: return@runCatching null
                ctx.contentResolver.openInputStream(Uri.parse(artworkUri))?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
            artworkUri.startsWith("file://") -> {
                val file = File(java.net.URI(artworkUri))
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath, opts) else null
            }
            else -> null
        } ?: return@runCatching null

        val palette = Palette.from(bitmap).maximumColorCount(12).generate()
        bitmap.recycle()

        val primaryInt = palette.vibrantSwatch?.rgb
            ?: palette.lightVibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: return@runCatching null
        val secondaryInt = palette.darkMutedSwatch?.rgb
            ?: palette.darkVibrantSwatch?.rgb
            ?: palette.mutedSwatch?.rgb
            ?: primaryInt

        Color(primaryInt) to Color(secondaryInt)
    }.getOrNull()
}
