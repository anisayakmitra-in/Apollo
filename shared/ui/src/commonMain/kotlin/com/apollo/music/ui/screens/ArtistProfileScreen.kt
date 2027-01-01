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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import com.apollo.music.core.model.Track
import com.apollo.music.ui.components.ArtworkThumbnail
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.LocalApolloTokens
import com.apollo.music.ui.theme.trackAccentColors

/**
 * Dedicated Singer / Artist Profile screen opened by tapping any artist name across Apollo.
 * Displays Artist hero banner, Play All / Shuffle, Top Songs, and grouped Albums / Playlists.
 */
@Composable
fun ArtistProfileScreen(
    artistName: String,
    tracks: List<Track>,
    isLoading: Boolean,
    currentTrackId: String?,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onToggleLike: (String) -> Unit,
    onTogglePin: (Track) -> Unit,
    onBack: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    val tokens = LocalApolloTokens.current
    val (c1, c2) = trackAccentColors(artistName)
    val heroArt = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
    val albums = tracks.groupBy { it.album.ifBlank { "Singles" } }.entries.toList()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Back Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(tokens.surface)
                        .border(1.dp, tokens.border, CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = tokens.textPrimary)
                }
                Text("Artist Profile", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = tokens.textSecondary)
            }
        }

        // Vibrant Artist Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(c1.copy(alpha = 0.55f), c2.copy(alpha = 0.85f), Color(0xFF0E0E14))))
                    .border(1.dp, tokens.border, RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ArtworkThumbnail(
                            artworkUri = heroArt,
                            seed = artistName,
                            size = 76.dp,
                            cornerRadius = 38.dp,
                            modifier = Modifier.border(2.dp, ApolloColors.SolarGold.copy(alpha = 0.65f), CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ARTIST", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = ApolloColors.SolarGold)
                            Text(
                                text = artistName,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${tracks.size} tracks · ${albums.size} collections",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { if (tracks.isNotEmpty()) onPlayTrack(tracks, 0) },
                            enabled = tracks.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = ApolloColors.SolarGold, contentColor = Color.Black),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play All", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { if (tracks.isNotEmpty()) onShufflePlay(tracks) },
                            enabled = tracks.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Shuffle")
                        }
                    }
                }
            }
        }

        if (isLoading && tracks.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = tokens.accent)
                }
            }
        }

        // Albums & Essential Collections
        if (albums.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Albums & Playlists", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(albums) { (albumName, albumTracks) ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(tokens.surface)
                                    .border(1.dp, tokens.border, RoundedCornerShape(16.dp))
                                    .clickable { onPlayTrack(albumTracks, 0) }
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ArtworkThumbnail(
                                    artworkUri = albumTracks.firstOrNull()?.artworkUri,
                                    seed = albumName,
                                    size = 116.dp,
                                    cornerRadius = 12.dp
                                )
                                Text(
                                    text = albumName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${albumTracks.size} track(s)",
                                    fontSize = 10.sp,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Songs
        if (tracks.isNotEmpty()) {
            item {
                Text("Top Songs by $artistName", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
            }
            itemsIndexed(tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                TrackRow(
                    track = track,
                    isActive = track.id == currentTrackId,
                    onClick = { onPlayTrack(tracks, idx) },
                    onToggleLike = { onToggleLike(track.id) },
                    onTogglePin = { onTogglePin(track) }
                )
            }
        }
    }
}
