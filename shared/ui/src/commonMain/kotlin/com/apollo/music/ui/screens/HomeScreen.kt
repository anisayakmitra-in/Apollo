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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.model.PinnedItem
import com.apollo.music.core.model.Playlist
import com.apollo.music.core.model.Track
import com.apollo.music.ui.components.ArtworkThumbnail
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.formatDuration
import com.apollo.music.ui.theme.trackAccentColors

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.apollo.music.ui.theme.LocalApolloTokens

private val HomeMoodFilters = listOf("All", "Hi-Res", "Chill", "Energy", "Focus", "Romance")

@Composable
fun HomeScreen(
    tracks: List<Track>,
    onlineTracks: List<Track> = emptyList(),
    isLoadingOnline: Boolean = false,
    pins: List<PinnedItem>,
    smartMixes: List<Playlist>,
    currentTrackId: String?,
    isScanning: Boolean,
    displayName: String = "",
    onPlayTrack: (List<Track>, Int) -> Unit,
    onPlayMix: (Playlist) -> Unit,
    onToggleLike: (String) -> Unit,
    onTogglePin: (Track) -> Unit,
    onOpenArtist: (String) -> Unit = {},
    onSelectMoodCategory: (String, String) -> Unit = { _, _ -> },
    onRescan: () -> Unit,
    onAddFolder: () -> Unit,
    onOpenSettings: () -> Unit = {},
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    val tokens = LocalApolloTokens.current
    var selectedMood by remember { mutableStateOf("All") }
    val filteredTracks = remember(tracks, selectedMood) {
        when (selectedMood) {
            "Hi-Res" -> tracks.filter { it.quality.isLossless }.ifEmpty { tracks }
            else -> tracks
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 18.dp,
            bottom = bottomPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Vibrant Find Your Mood colorful square cards right near the top
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (displayName.isNotBlank() && displayName != "Listener") "Hey, $displayName" else "Apollo",
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Tap any singer name to open Artist Profile",
                            fontSize = 11.sp,
                            color = tokens.accent
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onAddFolder,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(tokens.surface)
                                .border(1.dp, tokens.border, CircleShape)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = "Add Folder", tint = tokens.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onRescan,
                            enabled = !isScanning,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(tokens.surface)
                                .border(1.dp, tokens.border, CircleShape)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = tokens.accent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(tokens.surface)
                                .border(1.dp, tokens.border, CircleShape)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = tokens.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Text("Find Your Mood ›", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                val moodTiles = listOf(
                    Triple("Heartbreak", "arijit singh heartbreak sad", Color(0xFFEA3829) to Color(0xFF7F1D1D)),
                    Triple("Focus", "lofi focus instrumental study", Color(0xFFF59E0B) to Color(0xFF78350F)),
                    Triple("Love", "hindi bengali romantic love", Color(0xFFEC4899) to Color(0xFF831843)),
                    Triple("Party", "bollywood dance club party", Color(0xFF8B5CF6) to Color(0xFF3B0764)),
                    Triple("Chill", "acoustic chill indie", Color(0xFF0EA5E9) to Color(0xFF0C4A6E))
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(moodTiles) { (title, q, colors) ->
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Brush.linearGradient(listOf(colors.first, colors.second)))
                                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                                .clickable { onSelectMoodCategory(title, q) }
                                .padding(12.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(title, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                }
            }
        }

        // Mood Filter Pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HomeMoodFilters) { mood ->
                    val active = mood == selectedMood
                    Text(
                        text = mood,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) tokens.onAccent else tokens.textPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) tokens.accent else tokens.surface)
                            .border(1.dp, if (active) tokens.accent else tokens.border, RoundedCornerShape(999.dp))
                            .clickable { selectedMood = mood }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Live Online Trending Shelf (JioSaavn 320 kbps + YouTube Music)
        if (onlineTracks.isNotEmpty() || isLoadingOnline) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Trending Online",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Text(
                            text = if (isLoadingOnline) "Loading..." else "320k Stream",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accent
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(onlineTracks, key = { _, t -> "home_on_${t.id}" }) { idx, track ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clip(RoundedCornerShape(tokens.cardRadius))
                                    .background(tokens.surface)
                                    .border(
                                        1.dp,
                                        if (track.id == currentTrackId) tokens.accent else tokens.border,
                                        RoundedCornerShape(tokens.cardRadius)
                                    )
                                    .clickable { onPlayTrack(onlineTracks, idx) }
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ArtworkThumbnail(track.artworkUri, track.album, size = 116.dp, cornerRadius = 12.dp)
                                Text(
                                    text = track.title,
                                    color = if (track.id == currentTrackId) tokens.accent else tokens.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    color = tokens.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2-column Quick Resume Grid
        if (filteredTracks.isNotEmpty()) {
            item {
                val quickTracks = filteredTracks.take(4)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    quickTracks.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { track ->
                                val idx = tracks.indexOf(track)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ApolloColors.GlassTint)
                                        .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(12.dp))
                                        .clickable { onPlayTrack(tracks, idx) }
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkThumbnail(track.artworkUri, track.album, size = 46.dp, cornerRadius = 8.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (track.id == currentTrackId) ApolloColors.SolarGold else ApolloColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Pins Shelf
        if (pins.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.PushPin, contentDescription = null, tint = ApolloColors.SolarGold, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Pinned",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ApolloColors.TextPrimary
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(pins, key = { it.id }) { pin ->
                            Column(
                                modifier = Modifier
                                    .width(124.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ApolloColors.GlassTint)
                                    .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        val idx = tracks.indexOfFirst { it.id == pin.targetId }
                                        if (idx >= 0) onPlayTrack(tracks, idx)
                                    }
                                    .padding(10.dp)
                            ) {
                                ArtworkThumbnail(pin.artworkUri, pin.title, size = 104.dp, cornerRadius = 10.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(pin.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = ApolloColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(pin.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, color = ApolloColors.TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Symfonium-style Smart Mixes
        if (smartMixes.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ApolloColors.SolarGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Smart Mixes",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ApolloColors.TextPrimary
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(smartMixes, key = { it.id }) { mix ->
                            val (c1, c2) = trackAccentColors(mix.name)
                            Box(
                                modifier = Modifier
                                    .width(176.dp)
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(listOf(c1.copy(alpha = 0.7f), c2.copy(alpha = 0.9f))))
                                    .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(16.dp))
                                    .clickable { onPlayMix(mix) }
                                    .padding(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(mix.name, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp, maxLines = 1)
                                    Text(mix.description, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }

        // All / Recent Tracks
        item {
            Text(
                text = "Your Tracks (${tracks.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ApolloColors.TextPrimary
            )
        }
        itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
            TrackRow(
                track = track,
                isActive = track.id == currentTrackId,
                onClick = { onPlayTrack(tracks, idx) },
                onToggleLike = { onToggleLike(track.id) },
                onTogglePin = { onTogglePin(track) },
                onArtistClick = onOpenArtist
            )
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onTogglePin: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onArtistClick: ((String) -> Unit)? = null
) {
    val tokens = LocalApolloTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isActive) tokens.accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkThumbnail(track.artworkUri, track.album, size = 48.dp, cornerRadius = 10.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isActive) tokens.accent else tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (onArtistClick != null) "${track.artist} ›" else "${track.artist} · ${track.album}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (onArtistClick != null) ApolloColors.SolarGold.copy(alpha = 0.9f) else tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .let { if (onArtistClick != null) it.clickable { onArtistClick(track.artist) } else it }
                )
                if (track.quality.isLossless) {
                    Text(
                        text = track.quality.codec,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = ApolloColors.LosslessMint
                    )
                }
            }
        }
        if (isActive) {
            com.apollo.music.ui.components.AudioWaveformBars(
                isPlaying = true,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        } else {
            Text(
                text = formatDuration(track.durationMs),
                fontSize = 12.sp,
                color = tokens.textSecondary,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }
        if (onDownload != null) {
            IconButton(onClick = onDownload, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Rounded.Download,
                    contentDescription = "Download Offline",
                    tint = tokens.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        IconButton(onClick = onTogglePin, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.PushPin, contentDescription = "Pin", tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = onToggleLike, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Like",
                tint = if (track.isLiked) ApolloColors.SolarEmber else tokens.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
