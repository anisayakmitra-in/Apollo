package com.apollo.music.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.model.PinnedItem
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.core.model.Playlist
import com.apollo.music.core.model.Track
import com.apollo.music.data.source.SavedSourceConfig
import com.apollo.music.ui.components.ArtworkThumbnail
import com.apollo.music.ui.components.DesktopPlayerDock
import com.apollo.music.ui.components.MobileMiniPlayerBar
import com.apollo.music.ui.components.springClickable
import com.apollo.music.ui.screens.ArtistProfileScreen
import com.apollo.music.ui.screens.EqualizerScreen
import com.apollo.music.ui.screens.ExploreScreen
import com.apollo.music.ui.screens.HomeScreen
import com.apollo.music.ui.screens.LibraryScreen
import com.apollo.music.ui.screens.NowPlayingOverlay
import com.apollo.music.ui.screens.QueuePanel
import com.apollo.music.ui.screens.SearchScreen
import com.apollo.music.ui.screens.SettingsScreen
import com.apollo.music.ui.screens.SyncedLyricsPanel
import com.apollo.music.ui.state.ApolloController
import com.apollo.music.ui.state.InspectorTab
import com.apollo.music.ui.state.NavTab
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.ApolloTheme

/**
 * Self-adapting Pure-OLED + Liquid Glass root shell for Apollo:
 * - Compact (< 760dp / Android Phone): Pure OLED #000000 canvas, morphing Icon+Label Liquid Glass nav bar,
 *   floating circular spinning artwork progress orb (on Home/DSP/Sources) or expanded mini-player pill,
 *   and full-bleed Now Playing overlay.
 * - Expanded (>= 760dp / Windows & Linux Desktop): Pure OLED sidebar + persistent bottom dock + docked Lyrics/Queue inspector.
 */
@Composable
fun ApolloApp(controller: ApolloController) {
    val playback by controller.playbackState.collectAsState()
    val tracks by controller.tracks.collectAsState()
    val pins by controller.pins.collectAsState()
    val smartMixes by controller.smartMixes.collectAsState()
    val savedSources by controller.savedSources.collectAsState()
    val toleranceSec by controller.trackLengthToleranceSec.collectAsState()
    val appearance by controller.appearance.collectAsState()
    val themeMode by controller.themeMode.collectAsState()
    val isSettingsOpen by controller.isSettingsOpen.collectAsState()
    val updateResult by controller.updateResult.collectAsState()
    val outputConfig by controller.outputConfig.collectAsState()
    val conversionStatus by controller.conversionStatus.collectAsState()
    val selectedTab by controller.selectedTab.collectAsState()
    val expandedNowPlaying by controller.isNowPlayingExpanded.collectAsState()
    val inspectorTab by controller.inspectorTab.collectAsState()
    val searchQuery by controller.searchQuery.collectAsState()
    val lyrics by controller.currentLyrics.collectAsState()
    val isScanning by controller.isScanning.collectAsState()

    ApolloTheme(appearance = appearance, themeMode = themeMode) {
        val tokens = com.apollo.music.ui.theme.LocalApolloTokens.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.background)
        ) {
            val isDesktopLayout = maxWidth >= 760.dp

            if (isDesktopLayout) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        DesktopSidebar(
                            selectedTab = selectedTab,
                            isSettingsOpen = isSettingsOpen,
                            onSelectTab = controller::selectTab,
                            onOpenSettings = controller::openSettings
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            MainTabContent(
                                selectedTab = selectedTab,
                                isSettingsOpen = isSettingsOpen,
                                controller = controller,
                                tracks = tracks,
                                pins = pins,
                                smartMixes = smartMixes,
                                savedSources = savedSources,
                                toleranceSec = toleranceSec,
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
                                    .background(ApolloColors.SurfaceDark)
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
                                        onSeek = controller.engine::seekTo,
                                        onNudgeOffset = controller::nudgeLyricOffset,
                                        onResetOffset = controller::resetLyricOffset,
                                        onLoopPhrase = controller::loopLyricPhrase
                                    )
                                    InspectorTab.QUEUE -> QueuePanel(
                                        state = playback,
                                        onSelectIndex = { idx -> controller.playTrackFromList(playback.queue, idx) },
                                        onRemoveIndex = controller::removeFromQueue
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
                // Android Phone Adaptive Edge-to-Edge Shell with persistent floating Mini-Player + 5-Tab Lower Dock (EQ in center!)
                val hasTrack = playback.currentTrack != null
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .displayCutoutPadding()
                    ) {
                        MainTabContent(
                            selectedTab = selectedTab,
                            isSettingsOpen = isSettingsOpen,
                            controller = controller,
                            tracks = tracks,
                            pins = pins,
                            smartMixes = smartMixes,
                            savedSources = savedSources,
                            toleranceSec = toleranceSec,
                            playback = playback,
                            searchQuery = searchQuery,
                            isScanning = isScanning,
                            bottomPadding = PaddingValues(bottom = if (hasTrack && !isSettingsOpen) 168.dp else 108.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasTrack && !isSettingsOpen) {
                            MobileMiniPlayerBar(
                                state = playback,
                                onTogglePlay = controller.engine::togglePlayPause,
                                onSkipNext = controller.engine::skipNext,
                                onSkipPrevious = controller.engine::skipPrevious,
                                onExpand = { controller.setNowPlayingExpanded(true) }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MobileGlassBottomBar(
                                selectedTab = selectedTab,
                                isSettingsOpen = isSettingsOpen,
                                onSelectTab = controller::selectTab,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Full-Screen Immersive Now Playing Overlay with spring physics
            val customization by controller.customization.collectAsState()
            AnimatedVisibility(
                visible = expandedNowPlaying && playback.currentTrack != null,
                enter = slideInVertically(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { it } + fadeIn(tween(180)),
                exit = slideOutVertically(
                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                ) { it } + fadeOut(tween(160))
            ) {
                val loopRange by controller.loopRange.collectAsState()
                val loopStartMs by controller.loopStartMs.collectAsState()
                NowPlayingOverlay(
                    state = playback,
                    lyrics = lyrics,
                    outputConfig = outputConfig,
                    customization = customization,
                    onUpdateOutputConfig = controller::updateOutputConfig,
                    onClose = { controller.setNowPlayingExpanded(false) },
                    onTogglePlay = controller.engine::togglePlayPause,
                    onSkipNext = controller.engine::skipNext,
                    onSkipPrevious = controller.engine::skipPrevious,
                    onSeek = controller.engine::seekTo,
                    onVolumeChange = controller.engine::setVolume,
                    onToggleShuffle = { controller.engine.setShuffle(!playback.shuffleEnabled) },
                    onCycleRepeat = controller.engine::cycleRepeatMode,
                    onSelectQueueIndex = { idx -> controller.playTrackFromList(playback.queue, idx) },
                    onMoveQueueItem = controller.engine::moveQueueItem,
                    onRemoveQueueIndex = controller::removeFromQueue,
                    onSetSleepTimer = controller.engine::setSleepTimer,
                    onSetPlaybackSpeed = controller.engine::setPlaybackSpeed,
                    onArtistClick = controller::openArtist,
                    loopRange = loopRange,
                    loopStartMs = loopStartMs,
                    onToggleLoopPoint = controller::toggleLoopPoint,
                    onNudgeLyricOffset = controller::nudgeLyricOffset,
                    onResetLyricOffset = controller::resetLyricOffset,
                    onLoopLyricPhrase = controller::loopLyricPhrase
                )
            }

            // First-Time Welcome Prompt: "What should we address you as?"
            if (customization.displayName.isBlank()) {
                var nameDraft by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.86f))
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color(0xFF121218))
                            .border(1.dp, tokens.accent.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("APOLLO", fontSize = 13.sp, letterSpacing = 4.sp, fontWeight = FontWeight.ExtraBold, color = tokens.accent)
                        Text(
                            text = "What should we address you as?",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Used to personalize your home screen & Mesh Surround Monarch badge.",
                            fontSize = 12.sp,
                            color = ApolloColors.TextSecondary
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            placeholder = { Text("Enter your name...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            androidx.compose.material3.OutlinedButton(
                                onClick = { controller.updateCustomization(customization.copy(displayName = "Listener")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Skip")
                            }
                            androidx.compose.material3.Button(
                                onClick = {
                                    val chosen = nameDraft.trim().ifBlank { "Listener" }
                                    controller.updateCustomization(customization.copy(displayName = chosen))
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Continue")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainTabContent(
    selectedTab: NavTab,
    isSettingsOpen: Boolean,
    controller: ApolloController,
    tracks: List<Track>,
    pins: List<PinnedItem>,
    smartMixes: List<Playlist>,
    savedSources: List<SavedSourceConfig>,
    toleranceSec: Int,
    playback: PlaybackState,
    searchQuery: String,
    isScanning: Boolean,
    bottomPadding: PaddingValues
) {
    val selectedArtist by controller.selectedArtistName.collectAsState()
    val artistTracks by controller.artistTracks.collectAsState()
    val isLoadingArtist by controller.isLoadingArtist.collectAsState()
    val customization by controller.customization.collectAsState()

    AnimatedContent(
        targetState = when {
            isSettingsOpen -> "SETTINGS"
            selectedArtist != null -> "ARTIST:$selectedArtist"
            else -> selectedTab.name
        },
        transitionSpec = {
            (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 28 })
                .togetherWith(fadeOut(tween(130)))
        },
        label = "ApolloTabTransition"
    ) { route ->
        if (route == "SETTINGS") {
        val appearance by controller.appearance.collectAsState()
        val themeMode by controller.themeMode.collectAsState()
        val outputConfig by controller.outputConfig.collectAsState()
        val conversionStatus by controller.conversionStatus.collectAsState()
        val backupStatus by controller.backupStatus.collectAsState()
        val updateResult by controller.updateResult.collectAsState()
        val meshState by controller.meshState.collectAsState()
        SettingsScreen(
            appearance = appearance,
            themeMode = themeMode,
            outputConfig = outputConfig,
            savedSources = savedSources,
            toleranceSec = toleranceSec,
            currentTrack = playback.currentTrack,
            conversionStatus = conversionStatus,
            backupStatus = backupStatus,
            updateResult = updateResult,
            customization = customization,
            meshState = meshState,
            onSelectAppearance = controller::setAppearance,
            onSelectThemeMode = controller::setThemeMode,
            onUpdateOutputConfig = controller::updateOutputConfig,
            onUpdateCustomization = controller::updateCustomization,
            onSelectAppIcon = controller::selectAppIcon,
            onSetSurroundRole = controller::setSurroundRole,
            onStartMeshHost = controller::startMeshHost,
            onJoinMeshHost = controller::joinMeshHost,
            onStopMesh = controller::stopMesh,
            onSetMeshSyncOffset = controller::setMeshSyncOffset,
            onPassMonarchy = controller::passMonarchyTo,
            onOpenSystemAudioSharing = controller::openSystemAudioSharing,
            onPreviewLockScreen = controller::launchLockScreenPreview,
            onAddSource = controller::addRemoteSource,
            onToggleSource = controller::toggleRemoteSource,
            onRemoveSource = controller::removeRemoteSource,
            onMoveSource = controller::moveRemoteSource,
            onToleranceChange = controller::updateTrackLengthTolerance,
            onRescan = controller::rescanLibrary,
            onConvertTrack = controller::convertTrackAndPlay,
            onExportBackup = controller::exportBackup,
            onCheckForUpdates = controller::checkForUpdates,
            onOpenUpdateUrl = controller::openUpdateUrl,
            onOpenAudioLab = { controller.selectTab(NavTab.DSP) },
            onBack = controller::closeSettings,
            bottomPadding = bottomPadding
        )
        } else if (route.startsWith("ARTIST:") && selectedArtist != null) {
            ArtistProfileScreen(
                artistName = selectedArtist!!,
                tracks = artistTracks,
                isLoading = isLoadingArtist,
                currentTrackId = playback.currentTrack?.id,
                onPlayTrack = controller::playTrackFromList,
                onShufflePlay = controller::shufflePlayList,
                onToggleLike = controller::toggleLike,
                onTogglePin = controller::togglePinTrack,
                onBack = controller::closeArtist,
                bottomPadding = bottomPadding
            )
        } else {
            val onlineHomeTracks by controller.onlineHomeTracks.collectAsState()
            val isLoadingOnlineHome by controller.isLoadingOnlineHome.collectAsState()
            val onlineSearchResults by controller.onlineSearchResults.collectAsState()
            val isSearchingOnline by controller.isSearchingOnline.collectAsState()
            val downloadStatus by controller.downloadStatus.collectAsState()
            val exploreTracks by controller.exploreTracks.collectAsState()
            val activeExploreCategory by controller.activeExploreCategory.collectAsState()
            val isLoadingExplore by controller.isLoadingExplore.collectAsState()

            when (selectedTab) {
                NavTab.HOME -> HomeScreen(
                    tracks = tracks,
                    onlineTracks = onlineHomeTracks,
                    isLoadingOnline = isLoadingOnlineHome,
                    pins = pins,
                    smartMixes = smartMixes,
                    currentTrackId = playback.currentTrack?.id,
                    isScanning = isScanning,
                    displayName = customization.displayName,
                    onPlayTrack = controller::playTrackFromList,
                    onPlayMix = controller::playPlaylist,
                    onToggleLike = controller::toggleLike,
                    onTogglePin = controller::togglePinTrack,
                    onOpenArtist = controller::openArtist,
                    onSelectMoodCategory = { title, q ->
                        controller.loadExploreCategory(title, q)
                        controller.selectTab(NavTab.EXPLORE)
                    },
                    onRescan = controller::rescanLibrary,
                    onAddFolder = controller::triggerAddFolder,
                    onOpenSettings = controller::openSettings,
                    bottomPadding = bottomPadding
                )
                NavTab.EXPLORE -> ExploreScreen(
                    tracks = tracks,
                    onlineTracks = onlineHomeTracks,
                    exploreTracks = exploreTracks,
                    activeCategory = activeExploreCategory,
                    isLoadingCategory = isLoadingExplore,
                    currentTrackId = playback.currentTrack?.id,
                    smartMixes = smartMixes,
                    onSelectCategory = controller::loadExploreCategory,
                    onPlayTrack = controller::playTrackFromList,
                    onPlayMix = controller::playPlaylist,
                    onToggleLike = controller::toggleLike,
                    onTogglePin = controller::togglePinTrack,
                    onOpenArtist = controller::openArtist,
                    onOpenSettings = controller::openSettings,
                    bottomPadding = bottomPadding
                )
                NavTab.LIBRARY -> {
                    val customSmartPlaylists by controller.customSmartPlaylists.collectAsState()
                    val dnaReport = androidx.compose.runtime.remember(tracks) { controller.buildListeningDnaReport() }
                    LibraryScreen(
                        tracks = tracks,
                        customSmartPlaylists = customSmartPlaylists,
                        listeningDnaReport = dnaReport,
                        currentTrackId = playback.currentTrack?.id,
                        onPlayTrack = controller::playTrackFromList,
                        onPlayPlaylist = controller::playPlaylist,
                        onCreateSmartRulePlaylist = controller::createSmartRulePlaylist,
                        onToggleLike = controller::toggleLike,
                        onTogglePin = controller::togglePinTrack,
                        onOpenArtist = controller::openArtist,
                        bottomPadding = bottomPadding
                    )
                }
                NavTab.SEARCH -> SearchScreen(
                    query = searchQuery,
                    tracks = tracks,
                    onlineResults = onlineSearchResults,
                    isSearchingOnline = isSearchingOnline,
                    downloadStatus = downloadStatus,
                    currentTrackId = playback.currentTrack?.id,
                    onQueryChange = controller::updateSearchQuery,
                    onPlayTrack = controller::playTrackFromList,
                    onToggleLike = controller::toggleLike,
                    onTogglePin = controller::togglePinTrack,
                    onDownloadTrack = controller::downloadTrack,
                    onOpenArtist = controller::openArtist,
                    bottomPadding = bottomPadding
                )
                NavTab.DSP -> {
                    val appearance by controller.appearance.collectAsState()
                    val outputConfig by controller.outputConfig.collectAsState()
                    val conversionStatus by controller.conversionStatus.collectAsState()
                    val telemetry by controller.telemetry.collectAsState()
                    val abState by controller.abState.collectAsState()
                    val boundDeviceMessage by controller.boundDeviceMessage.collectAsState()
                    EqualizerScreen(
                        state = playback,
                        appearance = appearance,
                        outputConfig = outputConfig,
                        conversionStatus = conversionStatus,
                        telemetry = telemetry,
                        abState = abState,
                        boundDeviceMessage = boundDeviceMessage,
                        onSelectAppearance = controller::setAppearance,
                        onUpdateOutputConfig = controller::updateOutputConfig,
                        onUpdateEq = controller::updateEqProfile,
                        onUpdateCrossfade = controller::updateCrossfade,
                        onVolumeChange = controller.engine::setVolume,
                        onConvertTrack = controller::convertTrackAndPlay,
                        onBindCurrentDevice = controller::bindCurrentDeviceProfile,
                        onStartAbTrial = controller::startAbTrial,
                        onSwitchAbSlot = controller::switchAbSlot,
                        onVoteAbSlot = controller::voteAbSlot,
                        onStopAbTrial = controller::stopAbTrial,
                        bottomPadding = bottomPadding
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopSidebar(
    selectedTab: NavTab,
    isSettingsOpen: Boolean,
    onSelectTab: (NavTab) -> Unit,
    onOpenSettings: () -> Unit
) {
    val tokens = com.apollo.music.ui.theme.LocalApolloTokens.current
    Column(
        modifier = Modifier
            .width(216.dp)
            .fillMaxHeight()
            .background(tokens.surface)
            .border(1.dp, tokens.border)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "APOLLO",
                fontSize = 18.sp,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.ExtraBold,
                color = tokens.accent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
            )
            NavTab.entries.forEach { tab ->
                val selected = !isSettingsOpen && tab == selectedTab
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) tokens.accent.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = tab.label,
                        tint = if (selected) tokens.accent else tokens.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) tokens.textPrimary else tokens.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (isSettingsOpen) tokens.accent.copy(alpha = 0.16f) else Color.Transparent)
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Settings",
                tint = if (isSettingsOpen) tokens.accent else tokens.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Settings",
                color = if (isSettingsOpen) tokens.textPrimary else tokens.textSecondary,
                fontWeight = if (isSettingsOpen) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

/**
 * Morphing nav bar with spring pill expansion & smooth label reveal.
 */
@Composable
private fun MobileGlassBottomBar(
    selectedTab: NavTab,
    isSettingsOpen: Boolean,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = com.apollo.music.ui.theme.LocalApolloTokens.current
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(tokens.pillRadius))
            .background(tokens.chromeTint)
            .border(1.dp, tokens.border, RoundedCornerShape(tokens.pillRadius))
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavTab.entries.forEach { tab ->
            val selected = !isSettingsOpen && tab == selectedTab
            Row(
                modifier = Modifier
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) tokens.accent.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = if (selected) 10.dp else 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = tabIcon(tab),
                    contentDescription = tab.label,
                    tint = if (selected) tokens.accent else tokens.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
                AnimatedVisibility(
                    visible = selected,
                    enter = fadeIn(tween(180)) + expandHorizontally(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium)),
                    exit = fadeOut(tween(120)) + shrinkHorizontally(tween(140))
                ) {
                    Text(
                        text = tab.label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Floating circular spinning artwork orb with live circular progress ring.
 */
@Composable
private fun FloatingArtworkProgressOrb(
    state: PlaybackState,
    onClick: () -> Unit
) {
    val track = state.currentTrack ?: return
    val tokens = com.apollo.music.ui.theme.LocalApolloTokens.current
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    val infinite = rememberInfiniteTransition()
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart)
    )

    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(tokens.chromeTint)
            .border(1.dp, tokens.border, CircleShape)
            .springClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            drawArc(
                color = tokens.textPrimary.copy(alpha = 0.16f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = tokens.accent,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        ArtworkThumbnail(
            artworkUri = track.artworkUri,
            seed = track.album,
            size = 38.dp,
            cornerRadius = 19.dp,
            modifier = Modifier.graphicsLayer {
                rotationZ = if (state.isPlaying) angle else 0f
            }
        )
    }
}

private fun tabIcon(tab: NavTab): ImageVector = when (tab) {
    NavTab.HOME -> Icons.Rounded.Home
    NavTab.EXPLORE -> Icons.Rounded.Explore
    NavTab.LIBRARY -> Icons.Rounded.LibraryMusic
    NavTab.SEARCH -> Icons.Rounded.Search
    NavTab.DSP -> Icons.Rounded.GraphicEq
}
