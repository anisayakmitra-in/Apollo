package com.apollo.music.ui.state

import com.apollo.music.core.lyrics.ParsedLyrics
import com.apollo.music.core.model.AudioEngine
import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.CrossfadeConfig
import com.apollo.music.core.model.EqProfile
import com.apollo.music.core.model.PinType
import com.apollo.music.core.model.PinnedItem
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.core.model.Playlist
import com.apollo.music.core.model.Track
import com.apollo.music.data.lyrics.LyricsRepository
import com.apollo.music.data.repository.LibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class NavTab(val label: String) {
    HOME("Home"),
    EXPLORE("Explore"),
    DSP("EQ"),
    LIBRARY("Library"),
    SEARCH("Search")
}

enum class InspectorTab {
    NONE, LYRICS, QUEUE
}

/**
 * Shared reactive controller connecting AudioEngine, LibraryRepository, and LyricsRepository.
 * Automatically swaps per-device EQ profiles whenever the active audio device changes.
 */
class ApolloController(
    val engine: AudioEngine,
    val library: LibraryRepository,
    val lyricsRepository: LyricsRepository,
    private val onPickFolder: (() -> Unit)? = null,
    private val onOpenUrl: ((String) -> Unit)? = null,
    private val onApplyAppIcon: ((com.apollo.music.core.model.ApolloAppIcon) -> Unit)? = null,
    private val onOpenBluetoothSettings: (() -> Unit)? = null,
    private val onPreviewLockScreen: ((com.apollo.music.core.model.PlayerCustomizationConfig) -> Unit)? = null,
    private val onKeepScreenOnChanged: ((Boolean) -> Unit)? = null,
    private val updater: com.apollo.music.data.updater.GitHubReleaseUpdater = com.apollo.music.data.updater.GitHubReleaseUpdater(),
    private val preferencesStore: com.apollo.music.data.prefs.ApolloPreferencesStore = com.apollo.music.data.prefs.ApolloPreferencesStore(),
    private val downloadManager: com.apollo.music.data.download.OfflineDownloadManager = com.apollo.music.data.download.OfflineDownloadManager()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val initialPrefs = preferencesStore.load()

    val playbackState: StateFlow<PlaybackState> = engine.state

    val tracks: StateFlow<List<Track>> = library.tracks
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val pins: StateFlow<List<PinnedItem>> = library.pins
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val smartMixes: StateFlow<List<Playlist>> = library.smartMixes
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val savedSources: StateFlow<List<com.apollo.music.data.source.SavedSourceConfig>> = library.savedSources
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _trackLengthToleranceSec = MutableStateFlow(initialPrefs.trackLengthToleranceSec)
    val trackLengthToleranceSec: StateFlow<Int> = _trackLengthToleranceSec.asStateFlow()

    private val _appearance = MutableStateFlow(com.apollo.music.core.model.ApolloAppearance.SOLAR_NOIR)
    val appearance: StateFlow<com.apollo.music.core.model.ApolloAppearance> = _appearance.asStateFlow()

    private val _themeMode = MutableStateFlow(initialPrefs.themeMode)
    val themeMode: StateFlow<com.apollo.music.core.model.ThemeMode> = _themeMode.asStateFlow()

    private val _customization = MutableStateFlow(initialPrefs.customization)
    val customization: StateFlow<com.apollo.music.core.model.PlayerCustomizationConfig> = _customization.asStateFlow()

    private val meshService = com.apollo.music.data.mesh.ApolloMeshSyncService { packet ->
        val current = engine.state.value.currentTrack
        if (current == null || current.uri != packet.uri) {
            val remoteTrack = Track(
                id = packet.trackId,
                title = packet.title,
                artist = packet.artist,
                album = packet.album,
                durationMs = packet.durationMs,
                uri = packet.uri,
                artworkUri = packet.artworkUri,
                sourceId = "mesh_sync"
            )
            engine.playQueue(listOf(remoteTrack), 0)
        }
        engine.seekTo(packet.positionMs)
        if (packet.isPlaying) engine.play() else engine.pause()
    }
    val meshState: StateFlow<com.apollo.music.data.mesh.MeshUiState> = meshService.state

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _updateResult = MutableStateFlow<com.apollo.music.data.updater.UpdateCheckResult>(
        com.apollo.music.data.updater.UpdateCheckResult.Idle
    )
    val updateResult: StateFlow<com.apollo.music.data.updater.UpdateCheckResult> = _updateResult.asStateFlow()

    private val _outputConfig = MutableStateFlow(initialPrefs.outputConfig)
    val outputConfig: StateFlow<com.apollo.music.core.model.AudioOutputConfig> = _outputConfig.asStateFlow()

    private val _conversionStatus = MutableStateFlow<String?>(null)
    val conversionStatus: StateFlow<String?> = _conversionStatus.asStateFlow()

    private val _downloadStatus = MutableStateFlow<String?>(null)
    val downloadStatus: StateFlow<String?> = _downloadStatus.asStateFlow()

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    private val _selectedTab = MutableStateFlow(NavTab.HOME)
    val selectedTab: StateFlow<NavTab> = _selectedTab.asStateFlow()

    private val _isNowPlayingExpanded = MutableStateFlow(false)
    val isNowPlayingExpanded: StateFlow<Boolean> = _isNowPlayingExpanded.asStateFlow()

    private val _inspectorTab = MutableStateFlow(InspectorTab.LYRICS)
    val inspectorTab: StateFlow<InspectorTab> = _inspectorTab.asStateFlow()

    private val onlineCatalog = com.apollo.music.data.source.OnlineCatalogService()
    private var onlineSearchJob: kotlinx.coroutines.Job? = null
    private var exploreLoadJob: kotlinx.coroutines.Job? = null

    private val _onlineHomeTracks = MutableStateFlow<List<Track>>(emptyList())
    val onlineHomeTracks: StateFlow<List<Track>> = _onlineHomeTracks.asStateFlow()

    private val _isLoadingOnlineHome = MutableStateFlow(false)
    val isLoadingOnlineHome: StateFlow<Boolean> = _isLoadingOnlineHome.asStateFlow()

    private val _onlineSearchResults = MutableStateFlow<List<Track>>(emptyList())
    val onlineSearchResults: StateFlow<List<Track>> = _onlineSearchResults.asStateFlow()

    private val _isSearchingOnline = MutableStateFlow(false)
    val isSearchingOnline: StateFlow<Boolean> = _isSearchingOnline.asStateFlow()

    private val _exploreTracks = MutableStateFlow<List<Track>>(emptyList())
    val exploreTracks: StateFlow<List<Track>> = _exploreTracks.asStateFlow()

    private val _activeExploreCategory = MutableStateFlow<String?>(null)
    val activeExploreCategory: StateFlow<String?> = _activeExploreCategory.asStateFlow()

    private val _isLoadingExplore = MutableStateFlow(false)
    val isLoadingExplore: StateFlow<Boolean> = _isLoadingExplore.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _currentLyrics = MutableStateFlow<ParsedLyrics?>(null)
    val currentLyrics: StateFlow<ParsedLyrics?> = _currentLyrics.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    init {
        // Auto-load saved EQ profile whenever output device changes
        scope.launch {
            playbackState
                .distinctUntilChangedBy { it.activeDevice.key }
                .collect { st ->
                    val saved = library.getOrCreateEqProfile(st.activeDevice)
                    engine.applyEqProfile(saved)
                }
        }

        // Auto-load lyrics & record play whenever current track changes
        scope.launch {
            playbackState
                .distinctUntilChangedBy { it.currentTrack?.id }
                .collect { st ->
                    val track = st.currentTrack
                    if (track == null) {
                        _currentLyrics.value = null
                    } else {
                        library.recordPlay(track.id)
                        _currentLyrics.value = lyricsRepository.getLyrics(track)
                        preResolveInBackground(st.queue.getOrNull(st.currentIndex + 1))
                    }
                }
        }

        // Initial local scan + fallback sample showcase if library is empty
        scope.launch {
            val found = library.scanAllSources()
            if (found == 0) {
                library.seedDemoTracksIfEmpty(sampleShowcaseTracks())
            }
        }

        // Auto-load live online trending catalog for Home & Explore
        refreshOnlineHome()
    }

    fun refreshOnlineHome() {
        scope.launch {
            _isLoadingOnlineHome.value = true
            val fetched = runCatching { onlineCatalog.fetchHomeTrending() }.getOrDefault(emptyList())
            if (fetched.isNotEmpty()) {
                _onlineHomeTracks.value = fetched
            }
            _isLoadingOnlineHome.value = false
        }
    }

    private val _selectedArtistName = MutableStateFlow<String?>(null)
    val selectedArtistName: StateFlow<String?> = _selectedArtistName.asStateFlow()

    private val _artistTracks = MutableStateFlow<List<Track>>(emptyList())
    val artistTracks: StateFlow<List<Track>> = _artistTracks.asStateFlow()

    private val _isLoadingArtist = MutableStateFlow(false)
    val isLoadingArtist: StateFlow<Boolean> = _isLoadingArtist.asStateFlow()

    fun selectTab(tab: NavTab) {
        _isSettingsOpen.value = false
        _selectedArtistName.value = null
        _selectedTab.value = tab
    }

    fun openArtist(rawArtist: String) {
        val clean = rawArtist.split(",", "&", "feat.", "ft.", "·")
            .firstOrNull()?.trim()?.takeIf { it.isNotBlank() } ?: return
        _isNowPlayingExpanded.value = false
        _isSettingsOpen.value = false
        _selectedArtistName.value = clean
        val localMatches = (tracks.value + onlineHomeTracks.value)
            .filter { it.artist.contains(clean, ignoreCase = true) }
            .distinctBy { it.id }
        _artistTracks.value = localMatches
        scope.launch {
            _isLoadingArtist.value = true
            val online = runCatching { onlineCatalog.searchOnline(clean) }.getOrDefault(emptyList())
            _artistTracks.value = (localMatches + online).distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
            _isLoadingArtist.value = false
        }
    }

    fun closeArtist() {
        _selectedArtistName.value = null
    }

    fun shufflePlayList(list: List<Track>) {
        if (list.isEmpty()) return
        val shuffled = list.shuffled()
        playTrackFromList(shuffled, 0)
    }

    fun openSettings() {
        _selectedArtistName.value = null
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun setAppearance(newAppearance: com.apollo.music.core.model.ApolloAppearance) {
        _appearance.value = newAppearance
    }

    private fun persistPreferences() {
        preferencesStore.save(
            com.apollo.music.data.prefs.ApolloUserPreferences(
                themeMode = _themeMode.value,
                outputConfig = _outputConfig.value,
                crossfadeConfig = playbackState.value.crossfadeConfig,
                trackLengthToleranceSec = _trackLengthToleranceSec.value,
                customization = _customization.value
            )
        )
    }

    fun updateCustomization(updated: com.apollo.music.core.model.PlayerCustomizationConfig) {
        val prev = _customization.value
        _customization.value = updated
        if (prev.keepScreenOnInPlayer != updated.keepScreenOnInPlayer) {
            onKeepScreenOnChanged?.invoke(updated.keepScreenOnInPlayer)
        }
        persistPreferences()
    }

    fun selectAppIcon(icon: com.apollo.music.core.model.ApolloAppIcon) {
        _customization.value = _customization.value.copy(appIcon = icon)
        onApplyAppIcon?.invoke(icon)
        persistPreferences()
    }

    fun setSurroundRole(role: com.apollo.music.core.model.SurroundRole) {
        _customization.value = _customization.value.copy(surroundRole = role)
        val eq = playbackState.value.activeEqProfile
        updateEqProfile(eq.copy(balance = role.balanceValue, bassBoostDb = role.bassBoostDb))
        persistPreferences()
    }

    fun startMeshHost() {
        meshService.startHost()
        broadcastCurrentToMesh()
    }

    fun joinMeshHost(target: String) {
        meshService.joinHost(target)
    }

    fun stopMesh() {
        meshService.stop()
    }

    fun setMeshSyncOffset(offsetMs: Int) {
        meshService.updateSyncOffset(offsetMs)
    }

    fun passMonarchyTo(memberName: String) {
        meshService.passMonarchyTo(memberName)
    }

    fun openSystemAudioSharing() {
        onOpenBluetoothSettings?.invoke()
    }

    fun launchLockScreenPreview() {
        onPreviewLockScreen?.invoke(_customization.value)
    }

    private fun broadcastCurrentToMesh() {
        val st = playbackState.value
        val tr = st.currentTrack ?: return
        meshService.broadcastState(
            com.apollo.music.data.mesh.MeshSyncPacket(
                trackId = tr.id,
                title = tr.title,
                artist = tr.artist,
                album = tr.album,
                uri = tr.uri,
                artworkUri = tr.artworkUri,
                durationMs = tr.durationMs,
                isPlaying = st.isPlaying,
                positionMs = st.positionMs,
                hostEpochMs = System.currentTimeMillis()
            )
        )
    }

    fun setThemeMode(mode: com.apollo.music.core.model.ThemeMode) {
        _themeMode.value = mode
        persistPreferences()
    }

    fun checkForUpdates() {
        scope.launch {
            _updateResult.value = com.apollo.music.data.updater.UpdateCheckResult.Checking
            _updateResult.value = updater.checkForUpdate()
        }
    }

    fun openUpdateUrl(url: String) {
        onOpenUrl?.invoke(url)
    }

    fun updateOutputConfig(config: com.apollo.music.core.model.AudioOutputConfig) {
        _outputConfig.value = config
        persistPreferences()
    }

    fun downloadTrack(track: Track) {
        scope.launch {
            _downloadStatus.value = "Downloading \"${track.title}\"..."
            val resolved = runCatching { onlineCatalog.resolvePlayableTrack(track) }.getOrDefault(track)
            when (val res = downloadManager.downloadTrack(resolved)) {
                is com.apollo.music.data.download.DownloadResult.Success -> {
                    library.saveDownloadedTrack(res.localTrack)
                    _downloadStatus.value = "Saved offline: ${res.localTrack.title} (Library → Downloads)"
                }
                is com.apollo.music.data.download.DownloadResult.Failure -> {
                    _downloadStatus.value = "Download failed: ${res.reason}"
                }
            }
        }
    }

    fun exportBackup() {
        scope.launch {
            val prefs = com.apollo.music.data.prefs.ApolloUserPreferences(
                themeMode = _themeMode.value,
                outputConfig = _outputConfig.value,
                crossfadeConfig = playbackState.value.crossfadeConfig,
                trackLengthToleranceSec = _trackLengthToleranceSec.value
            )
            val saved = preferencesStore.saveBackupToFile(prefs, savedSources.value)
            _backupStatus.value = saved?.let { "Backup saved to ${it.absolutePath}" }
                ?: "Unable to write backup file."
        }
    }

    fun convertTrackAndPlay(
        track: Track,
        format: com.apollo.music.data.converter.ConversionFormat,
        quality: com.apollo.music.data.converter.ConversionQuality
    ) {
        scope.launch {
            _conversionStatus.value = "Converting \"${track.title}\" to ${format.label} (${quality.label})..."
            val file = com.apollo.music.data.converter.AudioConverter.resolveLocalFile(track.uri)
            if (file == null) {
                _conversionStatus.value = "Select a local audio file on disk to convert."
                return@launch
            }
            val outDir = java.io.File(file.parentFile, "Apollo_Converted")
            when (val res = com.apollo.music.data.converter.AudioConverter.convert(
                com.apollo.music.data.converter.ConversionRequest(file, outDir, format, quality)
            )) {
                is com.apollo.music.data.converter.ConversionResult.Success -> {
                    _conversionStatus.value = "Converted & ready: ${res.outputFile.name}"
                    engine.playQueue(listOf(res.playableTrack), 0)
                }
                is com.apollo.music.data.converter.ConversionResult.Failure -> {
                    _conversionStatus.value = res.reason
                }
            }
        }
    }

    fun setNowPlayingExpanded(expanded: Boolean) {
        _isNowPlayingExpanded.value = expanded
    }

    fun toggleInspector(tab: InspectorTab) {
        _inspectorTab.value = if (_inspectorTab.value == tab) InspectorTab.NONE else tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        onlineSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _onlineSearchResults.value = emptyList()
            _isSearchingOnline.value = false
            return
        }
        onlineSearchJob = scope.launch {
            _isSearchingOnline.value = true
            kotlinx.coroutines.delay(350L)
            val found = runCatching { onlineCatalog.searchOnline(trimmed) }.getOrDefault(emptyList())
            _onlineSearchResults.value = found
            _isSearchingOnline.value = false
        }
    }

    fun loadExploreCategory(title: String, query: String) {
        _activeExploreCategory.value = title
        exploreLoadJob?.cancel()
        exploreLoadJob = scope.launch {
            _isLoadingExplore.value = true
            val found = runCatching { onlineCatalog.fetchCategory(query) }.getOrDefault(emptyList())
            _exploreTracks.value = found
            _isLoadingExplore.value = false
        }
    }

    fun updateTrackLengthTolerance(seconds: Int) {
        _trackLengthToleranceSec.value = seconds.coerceIn(1, 15)
    }

    fun addRemoteSource(config: com.apollo.music.data.source.SavedSourceConfig) {
        scope.launch { library.addRemoteSource(config) }
    }

    fun toggleRemoteSource(config: com.apollo.music.data.source.SavedSourceConfig, enabled: Boolean) {
        scope.launch { library.addRemoteSource(config.copy(enabled = enabled)) }
    }

    fun removeRemoteSource(config: com.apollo.music.data.source.SavedSourceConfig) {
        scope.launch { library.removeRemoteSource(config) }
    }

    fun moveRemoteSource(fromIndex: Int, toIndex: Int) {
        val current = savedSources.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        scope.launch { library.saveSourceOrder(current) }
    }

    fun rescanLibrary() {
        scope.launch {
            _isScanning.value = true
            runCatching { library.scanAllSources() }
            _isScanning.value = false
        }
        refreshOnlineHome()
    }

    fun triggerAddFolder() {
        onPickFolder?.invoke() ?: rescanLibrary()
    }

    fun playTrackFromList(list: List<Track>, index: Int) {
        val target = list.getOrNull(index) ?: return
        val nextTrack = list.getOrNull(index + 1)
        if (!com.apollo.music.data.source.OnlineCatalogService.needsStreamResolution(target)) {
            engine.playQueue(list, index)
            preResolveInBackground(nextTrack)
            return
        }
        scope.launch {
            val resolvedTarget = runCatching { onlineCatalog.resolvePlayableTrack(target) }.getOrDefault(target)
            val updatedQueue = list.toMutableList().apply { this[index] = resolvedTarget }
            engine.playQueue(updatedQueue, index)
            preResolveInBackground(nextTrack)
        }
    }

    private fun preResolveInBackground(track: Track?) {
        if (track == null || !com.apollo.music.data.source.OnlineCatalogService.needsStreamResolution(track)) return
        scope.launch {
            runCatching { onlineCatalog.resolvePlayableTrack(track) }
        }
    }

    fun playNext(track: Track) {
        scope.launch {
            val resolved = runCatching { onlineCatalog.resolvePlayableTrack(track) }.getOrDefault(track)
            engine.enqueueNext(resolved)
        }
    }

    fun addToQueue(track: Track) {
        scope.launch {
            val resolved = runCatching { onlineCatalog.resolvePlayableTrack(track) }.getOrDefault(track)
            engine.enqueueLast(resolved)
        }
    }

    fun removeFromQueue(index: Int) {
        engine.removeQueueItem(index)
    }

    fun playPlaylist(playlist: Playlist) {
        val byId = tracks.value.associateBy { it.id }
        val resolved = playlist.trackIds.mapNotNull { byId[it] }
        if (resolved.isNotEmpty()) {
            engine.playQueue(resolved, 0)
        }
    }

    fun toggleLike(trackId: String) {
        scope.launch { library.toggleLike(trackId) }
    }

    fun togglePinTrack(track: Track) {
        scope.launch {
            library.togglePin(
                type = PinType.TRACK,
                targetId = track.id,
                title = track.title,
                subtitle = track.artist,
                artworkUri = track.artworkUri
            )
        }
    }

    fun updateEqProfile(profile: EqProfile) {
        engine.applyEqProfile(profile)
        scope.launch { library.saveEqProfile(profile) }
    }

    fun updateCrossfade(config: CrossfadeConfig) {
        engine.setCrossfade(config)
    }

    private fun sampleShowcaseTracks(): List<Track> = listOf(
        Track(
            id = "demo:1",
            title = "Wings of Wax",
            artist = "Solaris Collective",
            album = "Too Close to the Sun",
            durationMs = 234_000L,
            uri = "demo://wings_of_wax",
            quality = AudioQualityInfo("FLAC", bitDepth = 24, sampleRateHz = 96000, isLossless = true),
            folderPath = "Music/Lossless",
            dateAddedEpochMs = System.currentTimeMillis() - 10_000L,
            isLiked = true
        ),
        Track(
            id = "demo:2",
            title = "Aegean Horizon",
            artist = "Kestrel & Drift",
            album = "Nocturne Glass",
            durationMs = 212_000L,
            uri = "demo://aegean_horizon",
            quality = AudioQualityInfo("FLAC", bitDepth = 16, sampleRateHz = 44100, isLossless = true),
            folderPath = "Music/Lossless",
            dateAddedEpochMs = System.currentTimeMillis() - 20_000L
        ),
        Track(
            id = "demo:3",
            title = "Obsidian Rain",
            artist = "Nyx Architecture",
            album = "Midnight DSP",
            durationMs = 198_000L,
            uri = "demo://obsidian_rain",
            quality = AudioQualityInfo("OPUS", bitrateKbps = 320, isLossless = false),
            folderPath = "Music/Electronic",
            dateAddedEpochMs = System.currentTimeMillis() - 30_000L
        )
    )
}
