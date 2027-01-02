package com.apollo.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.lyrics.ParsedLyrics
import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.LyricsStyle
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.core.model.PlayerCustomizationConfig
import com.apollo.music.core.model.PlayerStyle
import com.apollo.music.core.model.RepeatMode
import com.apollo.music.core.model.TrackTransitionStyle
import com.apollo.music.ui.components.AnimatedPlayerSkinDeck
import com.apollo.music.ui.components.ArtworkThumbnail
import com.apollo.music.ui.components.FullBleedArtwork
import com.apollo.music.ui.components.springClickable
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.formatDuration
import com.apollo.music.ui.visuals.FluidMeshBackdrop
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class NowPlayingMode { ARTWORK, LYRICS, QUEUE }
private enum class UtilityDrawer { NONE, SPEED, SLEEP }

@Composable
fun NowPlayingOverlay(
    state: PlaybackState,
    lyrics: ParsedLyrics?,
    outputConfig: AudioOutputConfig = state.outputConfig,
    customization: PlayerCustomizationConfig = PlayerCustomizationConfig(),
    onUpdateOutputConfig: (AudioOutputConfig) -> Unit = {},
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit = {},
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveQueueIndex: (Int) -> Unit = {},
    onSetSleepTimer: (Long?) -> Unit = {},
    onSetPlaybackSpeed: (Float) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    loopRange: com.apollo.music.core.model.PlaybackLoopRange? = null,
    loopStartMs: Long? = null,
    onToggleLoopPoint: () -> Unit = {},
    onNudgeLyricOffset: (Long) -> Unit = {},
    onResetLyricOffset: () -> Unit = {},
    onLoopLyricPhrase: (Long, Long) -> Unit = { _, _ -> }
) {
    val track = state.currentTrack ?: return
    var mode by remember { mutableStateOf(NowPlayingMode.ARTWORK) }
    var activeUtility by remember { mutableStateOf(UtilityDrawer.NONE) }
    var showPipeline by remember { mutableStateOf(false) }
    var showAmbientOled by remember { mutableStateOf(false) }
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Ambient fluid backdrop behind everything
        FluidMeshBackdrop(seed = track.album, artworkUri = track.artworkUri, intensity = 0.85f)

        // Full-bleed edge-to-edge hero artwork when FULL_BLEED skin is active
        if (mode == NowPlayingMode.ARTWORK && customization.playerStyle == PlayerStyle.FULL_BLEED) {
            AnimatedContent(
                targetState = track.id,
                transitionSpec = {
                    when (customization.transitionStyle) {
                        TrackTransitionStyle.WAVE_3D -> (fadeIn(tween(300)) + scaleIn(initialScale = 1.06f, animationSpec = tween(320, easing = FastOutSlowInEasing)))
                            .togetherWith(fadeOut(tween(220)) + scaleOut(targetScale = 0.95f))
                        TrackTransitionStyle.KINETIC_SLIDE -> (slideInHorizontally(tween(280)) { it / 3 } + fadeIn(tween(240)))
                            .togetherWith(slideOutHorizontally(tween(220)) { -it / 3 } + fadeOut(tween(180)))
                        TrackTransitionStyle.CLASSIC_FADE -> fadeIn(tween(260)).togetherWith(fadeOut(tween(200)))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.56f)
                    .align(Alignment.TopCenter),
                label = "ApolloFullBleedTransition"
            ) {
                FullBleedArtwork(
                    artworkUri = track.artworkUri,
                    seed = track.album,
                    fadeBottomColor = Color(0xFF0A0A0D),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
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
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.34f))
                        .clickable { showPipeline = true }
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("NOW PLAYING", fontSize = 9.sp, letterSpacing = 2.sp, color = Color.White.copy(alpha = 0.78f))
                    Text(
                        text = "${track.quality.badgeLabel()} ↗",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (track.quality.isLossless) ApolloColors.LosslessMint else ApolloColors.SolarGold
                    )
                }
                IconButton(onClick = { showAmbientOled = true }) {
                    Icon(
                        Icons.Rounded.NightsStay,
                        contentDescription = "OLED Ambient Mode",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            if (customization.showStatsForNerds) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${track.quality.codec} · ${track.quality.sampleRateHz}Hz · ${track.quality.bitDepth}b · ${if (state.isBitExactBypass) "BIT-EXACT" else "F32-DSP"} · ${state.activeDeckLabel}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = ApolloColors.LosslessMint,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            // Center stage: Player Skin (Full-Bleed / Modern Vinyl / Classic Vinyl / CD Deck / Cassette), Lyrics, or Floating Glass Queue
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val deckSize = minOf(maxWidth, maxHeight, 290.dp)
                when (mode) {
                    NowPlayingMode.ARTWORK -> {
                        if (customization.playerStyle == PlayerStyle.FULL_BLEED) {
                            Spacer(Modifier.fillMaxSize())
                        } else {
                            AnimatedContent(
                                targetState = track.id,
                                transitionSpec = {
                                    when (customization.transitionStyle) {
                                        TrackTransitionStyle.WAVE_3D -> (fadeIn(tween(280)) + scaleIn(initialScale = 0.88f))
                                            .togetherWith(fadeOut(tween(200)) + scaleOut(targetScale = 1.08f))
                                        TrackTransitionStyle.KINETIC_SLIDE -> (slideInHorizontally { it / 2 } + fadeIn())
                                            .togetherWith(slideOutHorizontally { -it / 2 } + fadeOut())
                                        TrackTransitionStyle.CLASSIC_FADE -> fadeIn().togetherWith(fadeOut())
                                    }
                                },
                                label = "ApolloDeckSkinTransition"
                            ) {
                                AnimatedPlayerSkinDeck(
                                    style = customization.playerStyle,
                                    artworkUri = track.artworkUri,
                                    seed = track.album,
                                    isPlaying = state.isPlaying,
                                    deckSize = deckSize
                                )
                            }
                        }
                    }
                    NowPlayingMode.LYRICS -> {
                        SyncedLyricsPanel(
                            lyrics = lyrics,
                            positionMs = state.positionMs,
                            lyricsStyle = customization.lyricsStyle,
                            blurUnfocused = customization.blurUnfocusedLyrics,
                            onSeek = onSeek,
                            onNudgeOffset = onNudgeLyricOffset,
                            onResetOffset = onResetLyricOffset,
                            onLoopPhrase = onLoopLyricPhrase
                        )
                    }
                    NowPlayingMode.QUEUE -> {
                        FloatingGlassQueueSheet(
                            state = state,
                            showHistory = customization.showQueueHistory,
                            onSelectIndex = onSelectQueueIndex,
                            onMoveItem = onMoveQueueItem,
                            onRemoveIndex = onRemoveQueueIndex,
                            onClose = { mode = NowPlayingMode.ARTWORK }
                        )
                    }
                }
            }

            // Track title + artist + inline live lyric line
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} ›",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = ApolloColors.SolarGold.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { onArtistClick(track.artist) }
                )
                val activeLyricLine = lyrics?.let { l ->
                    val i = l.activeLineIndex(state.positionMs)
                    if (i >= 0) l.lines.getOrNull(i)?.text else null
                }
                if (!activeLyricLine.isNullOrBlank() && mode == NowPlayingMode.ARTWORK) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "$activeLyricLine  ›",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = ApolloColors.SolarGold.copy(alpha = 0.94f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { mode = NowPlayingMode.LYRICS }
                    )
                }
            }

            // Sleek Pill Scrubber
            Spacer(Modifier.height(10.dp))
            com.apollo.music.ui.components.SleekPillScrubber(
                progress = progress,
                onSeekFraction = { frac -> onSeek((frac * state.durationMs).toLong()) },
                accentColor = Color.White
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(formatDuration(state.positionMs), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                Text(
                    text = state.activeDevice.specSummary(),
                    fontSize = 10.sp,
                    color = ApolloColors.SolarGold.copy(alpha = 0.85f),
                    modifier = Modifier.clickable { showPipeline = true }
                )
                Text("-${formatDuration((state.durationMs - state.positionMs).coerceAtLeast(0L))}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
            }

            // Transport controls
            Spacer(Modifier.height(8.dp))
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
                        .size(66.dp)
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

            // Inline Volume Bar (can be hidden via Settings -> Hide Volume Bar)
            if (!customization.hideVolumeBar) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeDown,
                        contentDescription = "Volume Down",
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                    Slider(
                        value = state.volume,
                        onValueChange = onVolumeChange,
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f).height(26.dp),
                        colors = SliderDefaults.colors(
                            activeTrackColor = Color.White.copy(alpha = 0.9f),
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                            thumbColor = Color.White
                        )
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Volume Up",
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Optional expandable Speed / Sleep drawer
            if (activeUtility == UtilityDrawer.SPEED) {
                val speedPresets = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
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
                val sleepPresets = listOf(
                    "Off" to null,
                    "15m" to 15 * 60_000L,
                    "30m" to 30 * 60_000L,
                    "45m" to 45 * 60_000L,
                    "60m" to 60 * 60_000L
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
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

            // Clean Bottom Utility Row: Lyrics · Speed · Pipeline/Output · Sleep · Queue
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    mode = if (mode == NowPlayingMode.LYRICS) NowPlayingMode.ARTWORK else NowPlayingMode.LYRICS
                }) {
                    Icon(
                        Icons.Rounded.Lyrics,
                        contentDescription = "Lyrics",
                        tint = if (mode == NowPlayingMode.LYRICS) ApolloColors.SolarGold else Color.White.copy(alpha = 0.72f)
                    )
                }
                IconButton(onClick = {
                    activeUtility = if (activeUtility == UtilityDrawer.SPEED) UtilityDrawer.NONE else UtilityDrawer.SPEED
                }) {
                    Icon(
                        Icons.Rounded.Speed,
                        contentDescription = "Playback Speed",
                        tint = if (kotlin.math.abs(state.playbackSpeed - 1f) > 0.01f || activeUtility == UtilityDrawer.SPEED) ApolloColors.SolarGold else Color.White.copy(alpha = 0.72f)
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .clickable { showPipeline = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Rounded.Headphones,
                        contentDescription = "Output Device",
                        tint = ApolloColors.SolarGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = state.activeDevice.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = when {
                        loopRange != null -> "A↔B"
                        loopStartMs != null -> "A…"
                        else -> "A-B"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (loopRange != null || loopStartMs != null) Color.Black else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (loopRange != null) ApolloColors.LosslessMint
                            else if (loopStartMs != null) ApolloColors.SolarGold
                            else Color.White.copy(alpha = 0.09f)
                        )
                        .clickable { onToggleLoopPoint() }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
                IconButton(onClick = {
                    activeUtility = if (activeUtility == UtilityDrawer.SLEEP) UtilityDrawer.NONE else UtilityDrawer.SLEEP
                }) {
                    Icon(
                        Icons.Rounded.Bedtime,
                        contentDescription = "Sleep Timer",
                        tint = if (state.sleepTimerRemainingMs != null || activeUtility == UtilityDrawer.SLEEP) ApolloColors.SolarGold else Color.White.copy(alpha = 0.72f)
                    )
                }
                IconButton(onClick = {
                    mode = if (mode == NowPlayingMode.QUEUE) NowPlayingMode.ARTWORK else NowPlayingMode.QUEUE
                }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Queue",
                        tint = if (mode == NowPlayingMode.QUEUE) ApolloColors.SolarGold else Color.White.copy(alpha = 0.72f)
                    )
                }
            }
        }

        if (showPipeline) {
            com.apollo.music.ui.components.AudioPipelineModal(
                state = state,
                outputConfig = outputConfig,
                onUpdateOutputConfig = onUpdateOutputConfig,
                onDismiss = { showPipeline = false }
            )
        }

        if (showAmbientOled) {
            AmbientOledStandByOverlay(
                state = state,
                onTogglePlay = onTogglePlay,
                onSkipPrevious = onSkipPrevious,
                onSkipNext = onSkipNext,
                onExit = { showAmbientOled = false }
            )
        }
    }
}

/**
 * Floating translucent glass Queue sheet with pinned Now Playing header,
 * Up Next reorder arrows (↑/↓) & remove (×), and optional history display.
 */
@Composable
private fun FloatingGlassQueueSheet(
    state: PlaybackState,
    showHistory: Boolean,
    onSelectIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF14181E).copy(alpha = 0.86f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Queue", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("${state.queue.size} tracks in queue", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
            }
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close Queue", tint = Color.White.copy(alpha = 0.78f))
            }
        }

        state.currentTrack?.let { cur ->
            Text("Now Playing", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ApolloColors.SolarGold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ApolloColors.SolarGold.copy(alpha = 0.14f))
                    .border(1.dp, ApolloColors.SolarGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkThumbnail(cur.artworkUri, cur.album, size = 42.dp, cornerRadius = 10.dp)
                Column(modifier = Modifier.padding(start = 10.dp).weight(1f)) {
                    Text(cur.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(cur.artist, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("Playing", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApolloColors.SolarGold)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Next Up", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.7f))
            Text("Tap ↑↓ to reorder · × to remove", fontSize = 10.sp, color = Color.White.copy(alpha = 0.45f))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(state.queue) { idx, track ->
                val isCurrent = idx == state.currentIndex
                if (!showHistory && idx < state.currentIndex) return@itemsIndexed
                if (isCurrent) return@itemsIndexed
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = if (idx < state.currentIndex) 0.03f else 0.06f))
                        .clickable { onSelectIndex(idx) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkThumbnail(track.artworkUri, track.album, size = 38.dp, cornerRadius = 8.dp)
                    Column(modifier = Modifier.padding(start = 10.dp).weight(1f)) {
                        Text(
                            text = track.title,
                            color = if (idx < state.currentIndex) Color.White.copy(alpha = 0.5f) else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (idx > 0) {
                        IconButton(onClick = { onMoveItem(idx, idx - 1) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(15.dp))
                        }
                    }
                    if (idx < state.queue.lastIndex) {
                        IconButton(onClick = { onMoveItem(idx, idx + 1) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(15.dp))
                        }
                    }
                    IconButton(onClick = { onRemoveIndex(idx) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

/**
 * Pure #000000 OLED Ambient / StandBy Mode with subtle anti-burn-in pixel shift,
 * minimalist live clock, song title/artist, thin Solar Gold progress bar, and minimal controls.
 */
@Composable
private fun AmbientOledStandByOverlay(
    state: PlaybackState,
    onTogglePlay: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onExit: () -> Unit
) {
    val track = state.currentTrack ?: return
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    var clockText by remember { mutableStateOf("") }
    var shiftStep by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clockText = fmt.format(Date())
            delay(15_000L)
            shiftStep = (shiftStep + 1) % 6
        }
    }

    val shiftOffsets = listOf(0 to 0, 6 to -4, -5 to 5, 4 to 6, -6 to -3, 3 to -6)
    val (ox, oy) = shiftOffsets[shiftStep]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onExit)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset(x = ox.dp, y = oy.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = clockText.ifBlank { "--:--" },
                fontSize = 68.sp,
                fontWeight = FontWeight.Thin,
                letterSpacing = 2.sp,
                color = Color.White.copy(alpha = 0.88f)
            )
            Text(
                text = "APOLLO AMBIENT · ${state.activeDevice.name}",
                fontSize = 10.sp,
                letterSpacing = 2.sp,
                color = ApolloColors.SolarGold.copy(alpha = 0.72f)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = track.title,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = track.artist,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(ApolloColors.SolarGold.copy(alpha = 0.85f))
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                IconButton(onClick = onSkipPrevious) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White.copy(alpha = 0.7f))
                }
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = ApolloColors.SolarGold,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(onClick = onSkipNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Tap anywhere to exit Ambient Mode",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.30f)
            )
        }
    }
}

/**
 * Synced lyrics renderer supporting 5 styles (Dynamic, Timeline, Kinetic, Classic, Solar Noir)
 * + optional depth-of-field blur on unfocused lines and tap-to-seek.
 */
@Composable
fun SyncedLyricsPanel(
    lyrics: ParsedLyrics?,
    positionMs: Long,
    lyricsStyle: LyricsStyle = LyricsStyle.DYNAMIC,
    blurUnfocused: Boolean = true,
    onSeek: (Long) -> Unit,
    onNudgeOffset: (Long) -> Unit = {},
    onResetOffset: () -> Unit = {},
    onLoopPhrase: (Long, Long) -> Unit = { _, _ -> },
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

    Column(modifier = modifier.fillMaxSize()) {
        if (lyrics.isSynced) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "-0.25s",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = ApolloColors.SolarGold,
                    modifier = Modifier.clickable { onNudgeOffset(-250L) }.padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Text(
                    text = "Sync ${if (lyrics.offsetMs >= 0) "+" else ""}${lyrics.offsetMs}ms · Reset",
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.clickable { onResetOffset() }
                )
                Text(
                    text = "+0.25s",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = ApolloColors.SolarGold,
                    modifier = Modifier.clickable { onNudgeOffset(250L) }.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

    LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 24.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (lyricsStyle == LyricsStyle.CLASSIC) 14.dp else 20.dp)
    ) {
        itemsIndexed(lyrics.lines) { idx, line ->
            val isActive = idx == activeIndex
            val activeWordIdx = if (isActive) lyrics.activeWordIndex(idx, positionMs) else -1
            val lineScale by androidx.compose.animation.core.animateFloatAsState(
                targetValue = when {
                    !isActive -> 0.95f
                    lyricsStyle == LyricsStyle.KINETIC -> 1.07f
                    lyricsStyle == LyricsStyle.CLASSIC -> 1.0f
                    else -> 1.03f
                },
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy
                )
            )
            val textAlign = when (lyricsStyle) {
                LyricsStyle.CLASSIC, LyricsStyle.SOLAR_NOIR -> TextAlign.Center
                else -> TextAlign.Start
            }
            val activeColor = when (lyricsStyle) {
                LyricsStyle.SOLAR_NOIR -> ApolloColors.SolarGold
                else -> Color.White
            }
            val baseMod = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = lineScale
                    scaleY = lineScale
                    alpha = if (isActive) 1f else 0.36f
                }
                .let { if (!isActive && blurUnfocused) it.blur(2.dp) else it }
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = lyrics.isSynced) { onSeek(line.startTimeMs) }
                .padding(vertical = 2.dp)

            val prefix = if (lyricsStyle == LyricsStyle.TIMELINE) "${formatDuration(line.startTimeMs)}  " else ""

            if (isActive && line.words.isNotEmpty()) {
                val annotated = androidx.compose.ui.text.buildAnnotatedString {
                    if (prefix.isNotEmpty()) {
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = ApolloColors.SolarGold.copy(alpha = 0.7f), fontSize = 13.sp))
                        append(prefix)
                        pop()
                    }
                    line.words.forEachIndexed { wIdx, word ->
                        val wordColor = when {
                            wIdx == activeWordIdx -> ApolloColors.SolarGold
                            wIdx < activeWordIdx -> activeColor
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
                    fontSize = if (lyricsStyle == LyricsStyle.KINETIC) 28.sp else 25.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = textAlign,
                    modifier = baseMod
                )
            } else {
                Text(
                    text = prefix + line.text.ifBlank { "♪" },
                    fontSize = if (isActive) 25.sp else 19.sp,
                    lineHeight = if (isActive) 34.sp else 26.sp,
                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = if (isActive) activeColor else Color.White,
                    textAlign = textAlign,
                    modifier = baseMod
                )
            }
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
