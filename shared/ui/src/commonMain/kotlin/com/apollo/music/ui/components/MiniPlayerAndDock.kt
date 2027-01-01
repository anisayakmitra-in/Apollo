package com.apollo.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.core.model.RepeatMode
import com.apollo.music.ui.state.InspectorTab
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.formatDuration

/**
 * Mobile Liquid-Glass mini-player with Spotify-style horizontal swipe-to-skip
 * and tap-to-expand into the full Now Playing sheet.
 */
@Composable
fun MobileMiniPlayerBar(
    state: PlaybackState,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = state.currentTrack ?: return
    var dragAccum by remember { mutableFloatStateOf(0f) }
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(ApolloColors.GlassTint)
            .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(18.dp))
            .pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                    onDragEnd = {
                        if (dragAccum < -80f) onSkipNext()
                        else if (dragAccum > 80f) onSkipPrevious()
                    }
                )
            }
            .clickable(onClick = onExpand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkThumbnail(
                artworkUri = track.artworkUri,
                seed = track.album,
                size = 44.dp,
                cornerRadius = 10.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ApolloColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} · ${track.quality.codec}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApolloColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onTogglePlay) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = ApolloColors.TextPrimary
                )
            }
            IconButton(onClick = onSkipNext) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = ApolloColors.TextPrimary
                )
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = ApolloColors.SolarGold,
            trackColor = Color.White.copy(alpha = 0.08f)
        )
    }
}

/**
 * Windows & Linux persistent desktop bottom dock with scrubber, volume slider,
 * lossless quality badge, and Lyrics/Queue inspector toggles.
 */
@Composable
fun DesktopPlayerDock(
    state: PlaybackState,
    inspectorTab: InspectorTab,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleInspector: (InspectorTab) -> Unit,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = state.currentTrack
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(84.dp)
            .background(ApolloColors.SurfaceDark.copy(alpha = 0.96f))
            .border(1.dp, ApolloColors.GlassBorder)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Track info & audio badge
        Row(
            modifier = Modifier
                .weight(0.28f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = track != null, onClick = onOpenNowPlaying)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkThumbnail(
                artworkUri = track?.artworkUri,
                seed = track?.album,
                size = 52.dp,
                cornerRadius = 10.dp
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = track?.title ?: "Nothing Playing",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ApolloColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track?.artist ?: "Pick a track to fly",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApolloColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (track != null) {
                    Text(
                        text = track.quality.badgeLabel(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (track.quality.isLossless) ApolloColors.LosslessMint else ApolloColors.SolarGold
                    )
                }
            }
        }

        // Center: Transport + scrubber
        Column(
            modifier = Modifier.weight(0.44f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = onToggleShuffle, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) ApolloColors.SolarGold else ApolloColors.TextSecondary
                    )
                }
                IconButton(onClick = onSkipPrevious, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = ApolloColors.TextPrimary)
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ApolloColors.SolarGold)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black
                    )
                }
                IconButton(onClick = onSkipNext, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = ApolloColors.TextPrimary)
                }
                IconButton(onClick = onCycleRepeat, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (state.repeatMode != RepeatMode.OFF) ApolloColors.SolarGold else ApolloColors.TextSecondary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(formatDuration(state.positionMs), fontSize = 11.sp, color = ApolloColors.TextSecondary)
                Slider(
                    value = progress,
                    onValueChange = { frac -> onSeek((frac * state.durationMs).toLong()) },
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp).height(20.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = ApolloColors.SolarGold,
                        activeTrackColor = ApolloColors.SolarGold,
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                    )
                )
                Text(formatDuration(state.durationMs), fontSize = 11.sp, color = ApolloColors.TextSecondary)
            }
        }

        // Right: Inspector toggles & Volume
        Row(
            modifier = Modifier.weight(0.28f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(onClick = { onToggleInspector(InspectorTab.LYRICS) }) {
                Icon(
                    Icons.Rounded.Lyrics,
                    contentDescription = "Lyrics",
                    tint = if (inspectorTab == InspectorTab.LYRICS) ApolloColors.SolarGold else ApolloColors.TextSecondary
                )
            }
            IconButton(onClick = { onToggleInspector(InspectorTab.QUEUE) }) {
                Icon(
                    Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Queue",
                    tint = if (inspectorTab == InspectorTab.QUEUE) ApolloColors.SolarGold else ApolloColors.TextSecondary
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "Volume",
                tint = ApolloColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Slider(
                value = state.volume,
                onValueChange = onVolumeChange,
                modifier = Modifier.width(96.dp),
                colors = SliderDefaults.colors(
                    thumbColor = ApolloColors.TextPrimary,
                    activeTrackColor = ApolloColors.SolarGold,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                )
            )
        }
    }
}
