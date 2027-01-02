package com.apollo.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.model.Track
import com.apollo.music.ui.theme.ApolloColors

private enum class LibraryFilter(val label: String) {
    ALL("All Songs"),
    DOWNLOADS("Downloads"),
    LOSSLESS("Hi-Res & Lossless"),
    LIKED("Liked"),
    FOLDERS("Folders")
}

@Composable
fun LibraryScreen(
    tracks: List<Track>,
    customSmartPlaylists: List<com.apollo.music.core.model.Playlist> = emptyList(),
    listeningDnaReport: com.apollo.music.data.analytics.ListeningDnaReport? = null,
    currentTrackId: String?,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onPlayPlaylist: (com.apollo.music.core.model.Playlist) -> Unit = {},
    onCreateSmartRulePlaylist: (com.apollo.music.data.mix.SmartPlaylistRule) -> Unit = {},
    onToggleLike: (String) -> Unit,
    onTogglePin: (Track) -> Unit,
    onOpenArtist: (String) -> Unit = {},
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    var showStatsModal by remember { mutableStateOf(false) }
    var showSmartBuilder by remember { mutableStateOf(false) }

    if (showStatsModal && listeningDnaReport != null) {
        com.apollo.music.ui.components.ListeningStatsModal(
            report = listeningDnaReport,
            onDismiss = { showStatsModal = false }
        )
    }
    if (showSmartBuilder) {
        com.apollo.music.ui.components.SmartPlaylistBuilderModal(
            onCreateRule = onCreateSmartRulePlaylist,
            onDismiss = { showSmartBuilder = false }
        )
    }

    val filtered = remember(tracks, filter) {
        when (filter) {
            LibraryFilter.ALL -> tracks
            LibraryFilter.DOWNLOADS -> tracks.filter { it.sourceId == "offline_download" || it.folderPath == "Downloads" }
            LibraryFilter.LOSSLESS -> tracks.filter { it.quality.isLossless }
            LibraryFilter.LIKED -> tracks.filter { it.isLiked }
            LibraryFilter.FOLDERS -> tracks.sortedBy { it.folderPath }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(
            text = "Library",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = ApolloColors.TextPrimary
        )
        // metallic Apollo Listener Experience card (tap for Listening DNA)
        val totalPlays = remember(tracks) { tracks.sumOf { it.playCount } }
        val totalMinutes = remember(tracks) { (tracks.sumOf { it.durationMs * it.playCount.coerceAtLeast(1) } / 60_000L).coerceAtLeast(1L) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF282014), Color(0xFF14110D), Color(0xFF0E0E13))
                    )
                )
                .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(18.dp))
                .clickable { showStatsModal = true }
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "YOUR LISTENING EXPERIENCE · TAP FOR DNA",
                    fontSize = 10.sp,
                    letterSpacing = 2.sp,
                    color = ApolloColors.TextSecondary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$totalMinutes MIN · ${tracks.size} TRACKS",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
                Text(
                    text = "APOLLO LISTENER · $totalPlays plays · Member since 01/27",
                    fontSize = 11.sp,
                    color = ApolloColors.SolarGold,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        LazyRow(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = false,
                    onClick = { showSmartBuilder = true },
                    label = { Text("+ Smart Rule Mix") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ApolloColors.SolarGold.copy(alpha = 0.16f),
                        labelColor = ApolloColors.SolarGold
                    )
                )
            }
            items(customSmartPlaylists) { pl ->
                FilterChip(
                    selected = false,
                    onClick = { onPlayPlaylist(pl) },
                    label = { Text("${pl.name} (${pl.trackIds.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ApolloColors.LosslessMint.copy(alpha = 0.16f),
                        labelColor = ApolloColors.LosslessMint
                    )
                )
            }
            items(LibraryFilter.entries) { item ->
                FilterChip(
                    selected = filter == item,
                    onClick = { filter = item },
                    label = { Text(item.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ApolloColors.SolarGold,
                        selectedLabelColor = Color.Black,
                        containerColor = ApolloColors.GlassTint,
                        labelColor = ApolloColors.TextPrimary
                    )
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = bottomPadding,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(filtered, key = { _, t -> t.id }) { idx, track ->
                TrackRow(
                    track = track,
                    isActive = track.id == currentTrackId,
                    onClick = { onPlayTrack(filtered, idx) },
                    onToggleLike = { onToggleLike(track.id) },
                    onTogglePin = { onTogglePin(track) },
                    onArtistClick = onOpenArtist
                )
            }
        }
    }
}

@Composable
fun SearchScreen(
    query: String,
    tracks: List<Track>,
    onlineResults: List<Track> = emptyList(),
    isSearchingOnline: Boolean = false,
    downloadStatus: String? = null,
    currentTrackId: String?,
    onQueryChange: (String) -> Unit,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onToggleLike: (String) -> Unit,
    onTogglePin: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    val tokens = com.apollo.music.ui.theme.LocalApolloTokens.current
    val localResults = remember(query, tracks) {
        if (query.isBlank()) tracks.take(12)
        else {
            val q = query.trim().lowercase()
            tracks.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q) ||
                    it.folderPath.lowercase().contains(q)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = tokens.textPrimary
        )
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search online & local songs, artists...", color = tokens.textSecondary) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = tokens.textSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = tokens.accent,
                unfocusedBorderColor = tokens.border,
                focusedContainerColor = tokens.surface,
                unfocusedContainerColor = tokens.surface,
                focusedTextColor = tokens.textPrimary,
                unfocusedTextColor = tokens.textPrimary
            ),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        )
        if (!downloadStatus.isNullOrBlank()) {
            Text(
                text = downloadStatus,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = ApolloColors.LosslessMint,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = bottomPadding,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isSearchingOnline) {
                item {
                    Text(
                        text = "Searching online (JioSaavn 320k + YouTube Music)...",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.accent,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
            if (onlineResults.isNotEmpty()) {
                item {
                    Text(
                        text = "ONLINE RESULTS (${onlineResults.size})",
                        fontSize = 11.sp,
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accent,
                        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                    )
                }
                itemsIndexed(onlineResults, key = { _, t -> "on_${t.id}" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isActive = track.id == currentTrackId,
                        onClick = { onPlayTrack(onlineResults, idx) },
                        onToggleLike = { onToggleLike(track.id) },
                        onTogglePin = { onTogglePin(track) },
                        onDownload = { onDownloadTrack(track) },
                        onArtistClick = onOpenArtist
                    )
                }
            }
            if (localResults.isNotEmpty()) {
                item {
                    Text(
                        text = if (query.isBlank()) "LOCAL LIBRARY" else "LOCAL MATCHES (${localResults.size})",
                        fontSize = 11.sp,
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textSecondary,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                itemsIndexed(localResults, key = { _, t -> "loc_${t.id}" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isActive = track.id == currentTrackId,
                        onClick = { onPlayTrack(localResults, idx) },
                        onToggleLike = { onToggleLike(track.id) },
                        onTogglePin = { onTogglePin(track) },
                        onArtistClick = onOpenArtist
                    )
                }
            }
        }
    }
}
