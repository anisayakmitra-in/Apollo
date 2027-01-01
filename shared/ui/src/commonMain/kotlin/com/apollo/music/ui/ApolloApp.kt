package com.apollo.music.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.ui.components.DesktopPlayerDock
import com.apollo.music.ui.components.MobileMiniPlayerBar
import com.apollo.music.ui.screens.EqualizerScreen
import com.apollo.music.ui.screens.HomeScreen
import com.apollo.music.ui.screens.LibraryScreen
import com.apollo.music.ui.screens.NowPlayingOverlay
import com.apollo.music.ui.screens.QueuePanel
import com.apollo.music.ui.screens.SearchScreen
import com.apollo.music.ui.screens.SyncedLyricsPanel
import com.apollo.music.ui.state.ApolloController
import com.apollo.music.ui.state.InspectorTab
import com.apollo.music.ui.state.NavTab
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.ApolloTheme
import com.apollo.music.ui.visuals.FluidMeshBackdrop

/**
 * Self-adapting root shell for Apollo:
 * - Compact (< 760dp / Android Phone): Floating Liquid Glass bottom bar + swipe-to-skip mini-player + full-screen Now Playing sheet.
 * - Expanded (>= 760dp / Windows & Linux Desktop): Translucent left sidebar + persistent bottom player dock + docked Lyrics/Queue inspector.
 */
@Composable
fun ApolloApp(controller: ApolloController) {
    val playback by controller.playbackState.collectAsState()
    val tracks by controller.tracks.collectAsState()
    val pins by controller.pins.collectAsState()
    val smartMixes by controller.smartMixes.collectAsState()
    val selectedTab by controller.selectedTab.collectAsState()
    val expandedNowPlaying by controller.isNowPlayingExpanded.collectAsState()
    val inspectorTab by controller.inspectorTab.collectAsState()
    val searchQuery by controller.searchQuery.collectAsState()
    val lyrics by controller.currentLyrics.collectAsState()
    val isScanning by controller.isScanning.collectAsState()

    ApolloTheme {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isDesktopLayout = maxWidth >= 760.dp

            FluidMeshBackdrop(
                seed = playback.currentTrack?.album,
                artworkUri = playback.currentTrack?.artworkUri,
                intensity = 0.40f
            )

            if (isDesktopLayout) {
                // Windows & Linux Adaptive Desktop Layout
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        DesktopSidebar(
                            selectedTab = selectedTab,
                            onSelectTab = controller::selectTab
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            MainTabContent(
                                selectedTab = selectedTab,
                                controller = controller,
                                tracks = tracks,
                                pins = pins,
                                smartMixes = smartMixes,
                                playback = playback,
                                searchQuery = searchQuery,
                                isScanning = isScanning,
                                bottomPadding = PaddingValues(bottom = 24.dp)
                            )
                        }
                        if (inspectorTab != InspectorTab.NONE) {
                            Column(
                                modifier = Modifier
                                    .width(320.dp)
                                    .fillMaxHeight()
                                    .background(ApolloColors.GlassTint)
                                    .border(1.dp, ApolloColors.GlassBorder)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = if (inspectorTab == InspectorTab.LYRICS) "Synced Lyrics" else "Up Next",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ApolloColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                                when (inspectorTab) {
                                    InspectorTab.LYRICS -> SyncedLyricsPanel(
                                        lyrics = lyrics,
                                        positionMs = playback.positionMs,
                                        onSeek = controller.engine::seekTo
                                    )
                                    InspectorTab.QUEUE -> QueuePanel(
                                        state = playback,
                                        onSelectIndex = { idx -> controller.playTrackFromList(playback.queue, idx) }
                                    )
                                    InspectorTab.NONE -> Unit
                                }
                            }
                        }
                    }

                    DesktopPlayerDock(
                        state = playback,
                        inspectorTab = inspectorTab,
                        onTogglePlay = controller.engine::togglePlayPause,
                        onSkipNext = controller.engine::skipNext,
                        onSkipPrevious = controller.engine::skipPrevious,
                        onSeek = controller.engine::seekTo,
                        onVolumeChange = controller.engine::setVolume,
                        onToggleShuffle = { controller.engine.setShuffle(!playback.shuffleEnabled) },
                        onCycleRepeat = controller.engine::cycleRepeatMode,
                        onToggleInspector = controller::toggleInspector,
                        onOpenNowPlaying = { controller.setNowPlayingExpanded(true) }
                    )
                }
            } else {
                // Android Phone Adaptive 1-Thumb Layout
                Box(modifier = Modifier.fillMaxSize()) {
                    MainTabContent(
                        selectedTab = selectedTab,
                        controller = controller,
                        tracks = tracks,
                        pins = pins,
                        smartMixes = smartMixes,
                        playback = playback,
                        searchQuery = searchQuery,
                        isScanning = isScanning,
                        bottomPadding = PaddingValues(bottom = 160.dp)
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MobileMiniPlayerBar(
                            state = playback,
                            onTogglePlay = controller.engine::togglePlayPause,
                            onSkipNext = controller.engine::skipNext,
                            onSkipPrevious = controller.engine::skipPrevious,
                            onExpand = { controller.setNowPlayingExpanded(true) }
                        )
                        MobileGlassBottomBar(
                            selectedTab = selectedTab,
                            onSelectTab = controller::selectTab
                        )
                    }
                }
            }

            // Full-Screen Immersive Now Playing Sheet (both Mobile & Desktop)
            AnimatedVisibility(
                visible = expandedNowPlaying && playback.currentTrack != null,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                NowPlayingOverlay(
                    state = playback,
                    lyrics = lyrics,
                    onClose = { controller.setNowPlayingExpanded(false) },
                    onTogglePlay = controller.engine::togglePlayPause,
                    onSkipNext = controller.engine::skipNext,
                    onSkipPrevious = controller.engine::skipPrevious,
                    onSeek = controller.engine::seekTo,
                    onToggleShuffle = { controller.engine.setShuffle(!playback.shuffleEnabled) },
                    onCycleRepeat = controller.engine::cycleRepeatMode,
                    onSelectQueueIndex = { idx -> controller.playTrackFromList(playback.queue, idx) }
                )
            }
        }
    }
}

@Composable
private fun MainTabContent(
    selectedTab: NavTab,
    controller: ApolloController,
    tracks: List<com.apollo.music.core.model.Track>,
    pins: List<com.apollo.music.core.model.PinnedItem>,
    smartMixes: List<com.apollo.music.core.model.Playlist>,
    playback: com.apollo.music.core.model.PlaybackState,
    searchQuery: String,
    isScanning: Boolean,
    bottomPadding: PaddingValues
) {
    when (selectedTab) {
        NavTab.HOME -> HomeScreen(
            tracks = tracks,
            pins = pins,
            smartMixes = smartMixes,
            currentTrackId = playback.currentTrack?.id,
            isScanning = isScanning,
            onPlayTrack = controller::playTrackFromList,
            onPlayMix = controller::playPlaylist,
            onToggleLike = controller::toggleLike,
            onTogglePin = controller::togglePinTrack,
            onRescan = controller::rescanLibrary,
            onAddFolder = controller::triggerAddFolder,
            bottomPadding = bottomPadding
        )
        NavTab.LIBRARY -> LibraryScreen(
            tracks = tracks,
            currentTrackId = playback.currentTrack?.id,
            onPlayTrack = controller::playTrackFromList,
            onToggleLike = controller::toggleLike,
            onTogglePin = controller::togglePinTrack,
            bottomPadding = bottomPadding
        )
        NavTab.SEARCH -> SearchScreen(
            query = searchQuery,
            tracks = tracks,
            currentTrackId = playback.currentTrack?.id,
            onQueryChange = controller::updateSearchQuery,
            onPlayTrack = controller::playTrackFromList,
            onToggleLike = controller::toggleLike,
            onTogglePin = controller::togglePinTrack,
            bottomPadding = bottomPadding
        )
        NavTab.DSP -> EqualizerScreen(
            state = playback,
            onUpdateEq = controller::updateEqProfile,
            onUpdateCrossfade = controller::updateCrossfade,
            bottomPadding = bottomPadding
        )
    }
}

@Composable
private fun DesktopSidebar(selectedTab: NavTab, onSelectTab: (NavTab) -> Unit) {
    Column(
        modifier = Modifier
            .width(216.dp)
            .fillMaxHeight()
            .background(ApolloColors.GlassTint)
            .border(1.dp, ApolloColors.GlassBorder)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "APOLLO",
            fontSize = 18.sp,
            letterSpacing = 4.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ApolloColors.SolarGold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        )
        NavTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) ApolloColors.SolarGold.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = tabIcon(tab),
                    contentDescription = tab.label,
                    tint = if (selected) ApolloColors.SolarGold else ApolloColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = tab.label,
                    color = if (selected) ApolloColors.TextPrimary else ApolloColors.TextSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun MobileGlassBottomBar(selectedTab: NavTab, onSelectTab: (NavTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(60.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(ApolloColors.GlassTint)
            .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(30.dp)),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = tabIcon(tab),
                    contentDescription = tab.label,
                    tint = if (selected) ApolloColors.SolarGold else ApolloColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = tab.label,
                    fontSize = 10.sp,
                    color = if (selected) ApolloColors.SolarGold else ApolloColors.TextSecondary
                )
            }
        }
    }
}

private fun tabIcon(tab: NavTab): ImageVector = when (tab) {
    NavTab.HOME -> Icons.Rounded.Home
    NavTab.LIBRARY -> Icons.Rounded.LibraryMusic
    NavTab.SEARCH -> Icons.Rounded.Search
    NavTab.DSP -> Icons.Rounded.GraphicEq
}
