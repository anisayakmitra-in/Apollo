package com.apollo.music.wear

import android.content.ContentUris
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlinx.coroutines.delay

/**
 * Standalone Wear OS entry point for Apollo.
 * Scans local watch audio via MediaStore and plays directly through Media3 ExoPlayer,
 * falling back cleanly to the showcase queue when no local files are present on the watch.
 */
class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val localTracks = scanWatchMediaStore()
        setContent {
            ApolloWearScreen(initialTracks = localTracks)
        }
    }

    private fun scanWatchMediaStore(): List<Track> = runCatching {
        val list = mutableListOf<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION
        )
        contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (cursor.moveToNext() && list.size < 50) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
                list += Track(
                    id = "wear_local:$id",
                    title = cursor.getString(titleCol).orEmpty().ifBlank { "Unknown" },
                    artist = cursor.getString(artistCol).orEmpty().ifBlank { "Unknown Artist" },
                    album = cursor.getString(albumCol).orEmpty().ifBlank { "Watch Library" },
                    durationMs = cursor.getLong(durCol).coerceAtLeast(1_000L),
                    uri = uri,
                    quality = AudioQualityInfo("PCM", isLossless = false)
                )
            }
        }
        list
    }.getOrDefault(emptyList())
}

@Composable
private fun ApolloWearScreen(initialTracks: List<Track>) {
    val context = LocalContext.current
    val tracks = remember(initialTracks) {
        initialTracks.ifEmpty {
            listOf(
                Track(id = "w1", title = "Golden Lyre", artist = "Solaris Collective", album = "Too Close to the Sun", durationMs = 234_000L, uri = "wear://1", quality = AudioQualityInfo("FLAC", 24, 96000, isLossless = true)),
                Track(id = "w2", title = "Aegean Horizon", artist = "Kestrel & Drift", album = "Nocturne Glass", durationMs = 212_000L, uri = "wear://2", quality = AudioQualityInfo("FLAC", 24, 48000, isLossless = true)),
                Track(id = "w3", title = "Obsidian Rain", artist = "Nyx Architecture", album = "Studio Master", durationMs = 198_000L, uri = "wear://3", quality = AudioQualityInfo("OPUS", bitrateKbps = 320, isLossless = false))
            )
        }
    }

    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(player) {
        onDispose { player.release() }
    }

    var trackIdx by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var eqModeIdx by remember { mutableIntStateOf(0) }
    val eqLabels = listOf("Flat", "Bass+", "Vocal")
    var rotarySeekMode by remember { mutableStateOf(false) }
    var volumePct by remember { mutableIntStateOf(80) }
    var positionMs by remember { mutableLongStateOf(0L) }
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val track = tracks[trackIdx]
    val isPlayableLocal = track.uri.startsWith("content://") || track.uri.startsWith("file://") || track.uri.startsWith("http")

    LaunchedEffect(trackIdx) {
        if (isPlayableLocal) {
            player.setMediaItem(MediaItem.fromUri(track.uri))
            player.prepare()
            if (isPlaying) player.play()
        }
        positionMs = 0L
    }

    LaunchedEffect(isPlaying, trackIdx) {
        if (isPlayableLocal) {
            if (isPlaying) player.play() else player.pause()
        }
        while (isPlaying) {
            delay(500L)
            positionMs = if (isPlayableLocal) {
                player.currentPosition.coerceAtLeast(0L)
            } else {
                (positionMs + 500L) % track.durationMs.coerceAtLeast(1_000L)
            }
        }
    }

    val progress = (positionMs.toFloat() / track.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val accent = Color(0xFFF5A623)

    val infinite = rememberInfiniteTransition()
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onRotaryScrollEvent { ev ->
                val dir = if (ev.verticalScrollPixels >= 0f) 1 else -1
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (rotarySeekMode) {
                    val nextPos = (positionMs + dir * 5_000L).coerceIn(0L, track.durationMs.coerceAtLeast(1_000L))
                    positionMs = nextPos
                    if (isPlayableLocal) player.seekTo(nextPos)
                } else {
                    volumePct = (volumePct + dir * 4).coerceIn(0, 100)
                    player.volume = volumePct / 100f
                }
                true
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(
                text = "APOLLO · ${if (rotarySeekMode) "CROWN SEEK" else "VOL $volumePct%"} · EQ:${eqLabels[eqModeIdx]}",
                fontSize = 8.sp,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                modifier = Modifier.clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    eqModeIdx = (eqModeIdx + 1) % eqLabels.size
                }
            )

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(accent, Color(0xFF7C2D12))))
                    .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        rotarySeekMode = !rotarySeekMode
                    }
                    .graphicsLayer { rotationZ = if (isPlaying) angle else 0f },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = track.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    color = Color(0xFF9E9EB0),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        trackIdx = (trackIdx - 1 + tracks.size) % tracks.size
                        positionMs = 0L
                    },
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF18181F))
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            isPlaying = !isPlaying
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        trackIdx = (trackIdx + 1) % tracks.size
                        positionMs = 0L
                    },
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF18181F))
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            val eqActive = eqModeIdx != 0
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (eqActive) accent.copy(alpha = 0.2f) else Color(0xFF18181F))
                    .border(1.dp, if (eqActive) accent else Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        eqModeIdx = (eqModeIdx + 1) % eqLabels.size
                    }
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = if (eqActive) accent else Color.Gray, modifier = Modifier.size(12.dp))
                Text(
                    text = "EQ: ${eqLabels[eqModeIdx].uppercase()}",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (eqActive) accent else Color.Gray
                )
            }
        }
    }
}
