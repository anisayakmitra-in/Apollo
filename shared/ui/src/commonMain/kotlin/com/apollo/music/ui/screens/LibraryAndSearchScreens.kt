package com.apollo.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
    LOSSLESS("Hi-Res & Lossless"),
    LIKED("Liked"),
    FOLDERS("Folders")
}

@Composable
fun LibraryScreen(
    tracks: List<Track>,
    currentTrackId: String?,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onToggleLike: (String) -> Unit,
    onTogglePin: (Track) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    val filtered = remember(tracks, filter) {
        when (filter) {
            LibraryFilter.ALL -> tracks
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
        // BitChord-inspired metallic Apollo Listener Experience card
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
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "YOUR LISTENING EXPERIENCE",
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
                    onTogglePin = { onTogglePin(track) }
                )
            }
        }
    }
}

@Composable
fun SearchScreen(
    query: String,
    tracks: List<Track>,
    currentTrackId: String?,
    onQueryChange: (String) -> Unit,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onToggleLike: (String) -> Unit,
    onTogglePin: (Track) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    val results = remember(query, tracks) {
        if (query.isBlank()) tracks.take(15)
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
            color = ApolloColors.TextPrimary
        )
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Songs, artists, albums, folders...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ApolloColors.SolarGold,
                unfocusedBorderColor = ApolloColors.GlassBorder,
                focusedContainerColor = ApolloColors.GlassTint,
                unfocusedContainerColor = ApolloColors.GlassTint,
                focusedTextColor = ApolloColors.TextPrimary,
                unfocusedTextColor = ApolloColors.TextPrimary
            ),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = bottomPadding,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(results, key = { _, t -> t.id }) { idx, track ->
                TrackRow(
                    track = track,
                    isActive = track.id == currentTrackId,
                    onClick = { onPlayTrack(results, idx) },
                    onToggleLike = { onToggleLike(track.id) },
                    onTogglePin = { onTogglePin(track) }
                )
            }
        }
    }
}
