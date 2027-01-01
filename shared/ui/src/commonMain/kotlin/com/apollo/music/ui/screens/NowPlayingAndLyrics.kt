package com.apollo.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.lyrics.ParsedLyrics
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.core.model.RepeatMode
import com.apollo.music.ui.components.ArtworkThumbnail
import com.apollo.music.ui.components.springClickable
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.formatDuration
import com.apollo.music.ui.visuals.FluidMeshBackdrop

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Speed

private enum class NowPlayingMode { ARTWORK, LYRICS, QUEUE }
private enum class UtilityDrawer { NONE, SPEED, SLEEP }

@Composable
fun NowPlayingOverlay(
    state: PlaybackState,
    lyrics: ParsedLyrics?,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onRemoveQueueIndex: (Int) -> Unit = {},
    onSetSleepTimer: (Long?) -> Unit = {},
    onSetPlaybackSpeed: (Float) -> Unit = {}
) {
    val track = state.currentTrack ?: return
    var mode by remember { mutableStateOf(NowPlayingMode.ARTWORK) }
    var activeUtility by remember { mutableStateOf(UtilityDrawer.NONE) }
    var showPipeline by remember { mutableStateOf(false) }
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f

    Box(modifier = Modifier.fillMaxSize()) {
        FluidMeshBackdrop(seed = track.album, artworkUri = track.artworkUri, intensity = 0.85f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showPipeline = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("NOW PLAYING", fontSize = 10.sp, letterSpacing = 2.sp, color = Color.White.copy(alpha = 0.7f))
                    Text(
                        text = "${track.quality.badgeLabel()} ↗",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (track.quality.isLossless) ApolloColors.LosslessMint else ApolloColors.SolarGold
                    )
                }
                Row {
                    IconButton(onClick = {
                        mode = if (mode == NowPlayingMode.LYRICS) NowPlayingMode.ARTWORK else NowPlayingMode.LYRICS
                    }) {
                        Icon(
                            Icons.Rounded.Lyrics,
                            contentDescription = "Lyrics",
                            tint = if (mode == NowPlayingMode.LYRICS) ApolloColors.SolarGold else Color.White.copy(alpha = 0.75f)
                        )
                    }
                    IconButton(onClick = {
                        mode = if (mode == NowPlayingMode.QUEUE) NowPlayingMode.ARTWORK else NowPlayingMode.QUEUE
                    }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Queue",
                            tint = if (mode == NowPlayingMode.QUEUE) ApolloColors.SolarGold else Color.White.copy(alpha = 0.75f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Main center area: Breathing Artwork (responsive to screen height/width), Synced Lyrics, or Up Next Queue
            val artScale by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (state.isPlaying) 1.0f else 0.91f,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                )
            )
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val responsiveArtSize = minOf(maxWidth, maxHeight, 300.dp)
                when (mode) {
                    NowPlayingMode.ARTWORK -> {
                        ArtworkThumbnail(
                            artworkUri = track.artworkUri,
                            seed = track.album,
                            size = responsiveArtSize,
                            cornerRadius = 26.dp,
                            modifier = Modifier.graphicsLayer {
                                scaleX = artScale
                                scaleY = artScale
                            }
                        )
                    }
                    NowPlayingMode.LYRICS -> {
                        SyncedLyricsPanel(
                            lyrics = lyrics,
                            positionMs = state.positionMs,
                            onSeek = onSeek
                        )
                    }
                    NowPlayingMode.QUEUE -> {
                        QueuePanel(
                            state = state,
                            onSelectIndex = onSelectQueueIndex,
                            onRemoveIndex = onRemoveQueueIndex
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Track title + artist + inline live lyric line
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} · ${track.album}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val activeLyricLine = lyrics?.let { l ->
                    val i = l.activeLineIndex(state.positionMs)
                    if (i >= 0) l.lines.getOrNull(i)?.text else null
                }
                if (!activeLyricLine.isNullOrBlank() && mode == NowPlayingMode.ARTWORK) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "$activeLyricLine  ›",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = ApolloColors.SolarGold.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { mode = NowPlayingMode.LYRICS }
                    )
                }
            }

            // Sleek Pill Scrubber (Apollo feel)
            Spacer(Modifier.height(10.dp))
            com.apollo.music.ui.components.SleekPillScrubber(
                progress = progress,
                onSeekFraction = { frac -> onSeek((frac * state.durationMs).toLong()) },
                accentColor = Color.White
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(state.positionMs), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                Text("-${formatDuration((state.durationMs - state.positionMs).coerceAtLeast(0L))}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
            }

            // Transport controls with spring press physics
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) ApolloColors.SolarGold else Color.White.copy(alpha = 0.65f)
                    )
                }
                IconButton(onClick = onSkipPrevious, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(36.dp))
                }
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .springClickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (state.repeatMode != RepeatMode.OFF) ApolloColors.SolarGold else Color.White.copy(alpha = 0.65f)
                    )
                }
            }

            // Compact Utility Row: Playback Speed & Sleep Timer
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val speedLabel = if (kotlin.math.abs(state.playbackSpeed - 1.0f) < 0.01f) {
                    "1.0x"
                } else {
                    "${state.playbackSpeed}x"
                }
                val speedActive = kotlin.math.abs(state.playbackSpeed - 1.0f) >= 0.01f || activeUtility == UtilityDrawer.SPEED
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (speedActive) ApolloColors.SolarGold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f))
                        .border(1.dp, if (speedActive) ApolloColors.SolarGold.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                        .clickable {
                            activeUtility = if (activeUtility == UtilityDrawer.SPEED) UtilityDrawer.NONE else UtilityDrawer.SPEED
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Rounded.Speed,
                        contentDescription = "Playback Speed",
                        tint = if (speedActive) ApolloColors.SolarGold else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = speedLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (speedActive) ApolloColors.SolarGold else Color.White.copy(alpha = 0.9f)
                    )
                }

                Spacer(Modifier.width(10.dp))

                val sleepRem = state.sleepTimerRemainingMs
                val sleepActive = sleepRem != null || activeUtility == UtilityDrawer.SLEEP
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (sleepActive) ApolloColors.SolarGold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f))
                        .border(1.dp, if (sleepActive) ApolloColors.SolarGold.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                        .clickable {
                            activeUtility = if (activeUtility == UtilityDrawer.SLEEP) UtilityDrawer.NONE else UtilityDrawer.SLEEP
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Rounded.Bedtime,
                        contentDescription = "Sleep Timer",
                        tint = if (sleepActive) ApolloColors.SolarGold else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (sleepRem != null) "Sleep ${formatDuration(sleepRem)}" else "Sleep",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (sleepActive) ApolloColors.SolarGold else Color.White.copy(alpha = 0.9f)
                    )
                }
            }

            if (activeUtility == UtilityDrawer.SPEED) {
                Spacer(Modifier.height(8.dp))
                val speedPresets = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(speedPresets) { spd ->
                        val selected = kotlin.math.abs(state.playbackSpeed - spd) < 0.01f
                        Text(
                            text = "${spd}x",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.Black else Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) ApolloColors.SolarGold else Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    onSetPlaybackSpeed(spd)
                                    activeUtility = UtilityDrawer.NONE
                                }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            } else if (activeUtility == UtilityDrawer.SLEEP) {
                Spacer(Modifier.height(8.dp))
                val sleepPresets = listOf(
                    "Off" to null,
                    "15m" to 15 * 60_000L,
                    "30m" to 30 * 60_000L,
                    "45m" to 45 * 60_000L,
                    "60m" to 60 * 60_000L
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sleepPresets) { (label, ms) ->
                        val selected = (ms == null && state.sleepTimerRemainingMs == null)
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.Black else Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) ApolloColors.SolarGold else Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    onSetSleepTimer(ms)
                                    activeUtility = UtilityDrawer.NONE
                                }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        if (showPipeline) {
            com.apollo.music.ui.components.AudioPipelineModal(
                state = state,
                onDismiss = { showPipeline = false }
            )
        }
    }
}

/**
 * synced lyrics renderer with depth-of-field blur on inactive lines,
 * spring active-line scaling, word-by-word solar highlight, and tap-to-seek.
 */
@Composable
fun SyncedLyricsPanel(
    lyrics: ParsedLyrics?,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (lyrics == null || lyrics.lines.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No synced lyrics found for this track",
                color = ApolloColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }

    val activeIndex = lyrics.activeLineIndex(positionMs)
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 32.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        itemsIndexed(lyrics.lines) { idx, line ->
            val isActive = idx == activeIndex
            val activeWordIdx = if (isActive) lyrics.activeWordIndex(idx, positionMs) else -1
            val lineScale by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (isActive) 1.03f else 0.96f,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy
                )
            )
            val lineModifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = lineScale
                    scaleY = lineScale
                    alpha = if (isActive) 1f else 0.36f
                }
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = lyrics.isSynced) { onSeek(line.startTimeMs) }
                .padding(vertical = 2.dp)

            if (isActive && line.words.isNotEmpty()) {
                val annotated = androidx.compose.ui.text.buildAnnotatedString {
                    line.words.forEachIndexed { wIdx, word ->
                        val wordColor = when {
                            wIdx == activeWordIdx -> ApolloColors.SolarGold
                            wIdx < activeWordIdx -> Color.White
                            else -> Color.White.copy(alpha = 0.42f)
                        }
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = wordColor))
                        append(word.text)
                        pop()
                        if (wIdx < line.words.lastIndex) append(" ")
                    }
                }
                Text(
                    text = annotated,
                    fontSize = 26.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = lineModifier
                )
            } else {
                Text(
                    text = line.text.ifBlank { "♪" },
                    fontSize = if (isActive) 26.sp else 20.sp,
                    lineHeight = if (isActive) 34.sp else 27.sp,
                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = Color.White,
                    modifier = lineModifier
                )
            }
        }
    }
}

@Composable
fun QueuePanel(
    state: PlaybackState,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(state.queue) { idx, track ->
            val isCurrent = idx == state.currentIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isCurrent) ApolloColors.SolarGold.copy(alpha = 0.16f) else Color.Transparent)
                    .border(
                        width = if (isCurrent) 1.dp else 0.dp,
                        color = if (isCurrent) ApolloColors.SolarGold.copy(alpha = 0.4f) else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelectIndex(idx) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkThumbnail(track.artworkUri, track.album, size = 40.dp, cornerRadius = 8.dp)
                Column(modifier = Modifier.padding(start = 10.dp).weight(1f)) {
                    Text(
                        text = track.title,
                        color = if (isCurrent) ApolloColors.SolarGold else ApolloColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        color = ApolloColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!isCurrent && onRemoveIndex != null) {
                    IconButton(
                        onClick = { onRemoveIndex(idx) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove from queue",
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
