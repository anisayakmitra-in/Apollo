package com.apollo.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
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
import com.apollo.music.core.model.Playlist
import com.apollo.music.core.model.Track
import com.apollo.music.ui.components.ArtworkThumbnail
import com.apollo.music.ui.components.springClickable
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.LocalApolloTokens

private data class ExploreCategory(
    val title: String,
    val subtitle: String,
    val query: String,
    val accent: Color,
    val deep: Color
)

private val DefaultExploreCategories = listOf(
    ExploreCategory("Chill", "Coffee Shop & Lo-Fi", "chill lofi acoustic relax", Color(0xFF60A5FA), Color(0xFF172554)),
    ExploreCategory("Commute", "Feel-Good Drive", "road trip feel good hits", Color(0xFFF59E0B), Color(0xFF451A03)),
    ExploreCategory("Energize", "Pump-Up Pop", "workout gym energy hits", Color(0xFFEAB308), Color(0xFF422006)),
    ExploreCategory("Feel Good", "Sunshine Indie", "indie happy feel good", Color(0xFF4ADE80), Color(0xFF052E16)),
    ExploreCategory("Focus", "Deep Work & Piano", "instrumental focus piano study", Color(0xFF94A3B8), Color(0xFF0F172A)),
    ExploreCategory("Gaming", "Phonk & Electronic", "phonk edm gaming electronic", Color(0xFF818CF8), Color(0xFF1E1B4B)),
    ExploreCategory("Party", "Bollywood Dance", "bollywood dance club party", Color(0xFFC084FC), Color(0xFF3B0764)),
    ExploreCategory("Romance", "Acoustic & Love", "hindi bengali romantic hits", Color(0xFFEF4444), Color(0xFF450A0A)),
    ExploreCategory("Sad", "Melancholy & Soul", "arijit singh sad romantic", Color(0xFF64748B), Color(0xFF111827)),
    ExploreCategory("Sleep", "Late Night Calm", "late night peaceful melodies", Color(0xFF8B5CF6), Color(0xFF1E103C)),
    ExploreCategory("Desi Hip-Hop", "Gully & Rap", "desi hip hop rap india", Color(0xFFF97316), Color(0xFF431407)),
    ExploreCategory("Hindi Hits", "90s & Latest", "hindi top hits bollywood", Color(0xFFFACC15), Color(0xFF3F2E05)),
    ExploreCategory("Bengali", "Romantic & Indie", "bengali romantic modern hits", Color(0xFF10B981), Color(0xFF022C22)),
    ExploreCategory("Punjabi", "Bhangra & Beats", "punjabi top trending hits", Color(0xFFEA580C), Color(0xFF431407)),
    ExploreCategory("Tamil & Telugu", "Mass & Melodies", "tamil telugu top party hits", Color(0xFFDC2626), Color(0xFF3F0B0B)),
    ExploreCategory("Rock & Metal", "Classic & Alt", "classic rock alternative hits", Color(0xFFE11D48), Color(0xFF3B0719))
)

@Composable
fun ExploreScreen(
    tracks: List<Track>,
    onlineTracks: List<Track> = emptyList(),
    exploreTracks: List<Track> = emptyList(),
    activeCategory: String? = null,
    isLoadingCategory: Boolean = false,
    currentTrackId: String? = null,
    smartMixes: List<Playlist>,
    onSelectCategory: (String, String) -> Unit = { _, _ -> },
    onPlayTrack: (List<Track>, Int) -> Unit,
    onPlayMix: (Playlist) -> Unit,
    onToggleLike: (String) -> Unit = {},
    onTogglePin: (Track) -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    onOpenSettings: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    val tokens = LocalApolloTokens.current
    val featuredPool = onlineTracks.ifEmpty { tracks }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 18.dp,
            bottom = bottomPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Explore",
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "Moods, Languages & Global Charts",
                        fontSize = 12.sp,
                        color = tokens.textSecondary
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(tokens.surface)
                        .border(1.dp, tokens.border, CircleShape)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = tokens.textPrimary)
                }
            }
        }

        // Active Category Live Results (when user taps a Mood/Language card)
        if (activeCategory != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(tokens.surface)
                        .border(1.dp, tokens.accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(activeCategory, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                        if (isLoadingCategory) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = tokens.accent)
                        }
                    }
                    if (exploreTracks.isNotEmpty()) {
                        exploreTracks.take(8).forEachIndexed { idx, track ->
                            TrackRow(
                                track = track,
                                isActive = track.id == currentTrackId,
                                onClick = { onPlayTrack(exploreTracks, idx) },
                                onToggleLike = { onToggleLike(track.id) },
                                onTogglePin = { onTogglePin(track) },
                                onArtistClick = onOpenArtist
                            )
                        }
                    }
                }
            }
        }

        // Vibrant 2-Column Mood & Language Grid (16 rich tinted cards)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DefaultExploreCategories.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { cat ->
                            val selected = activeCategory == cat.title
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(82.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(cat.accent.copy(alpha = 0.72f), cat.deep.copy(alpha = 0.94f))
                                        )
                                    )
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) Color.White else cat.accent.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .springClickable { onSelectCategory(cat.title, cat.query) }
                            ) {
                                // Vivid left color bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(6.dp)
                                        .background(cat.accent)
                                        .align(Alignment.CenterStart)
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = cat.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = cat.subtitle,
                                        fontSize = 10.sp,
                                        color = Color.White.copy(alpha = 0.82f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Featured Editorial Shelf
        if (featuredPool.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "India's Biggest Hits",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(featuredPool.take(10)) { idx, track ->
                            Column(
                                modifier = Modifier
                                    .width(142.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(tokens.surface)
                                    .border(1.dp, tokens.border, RoundedCornerShape(16.dp))
                                    .clickable { onPlayTrack(featuredPool, idx) }
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ArtworkThumbnail(track.artworkUri, track.album, size = 122.dp, cornerRadius = 12.dp)
                                Text(
                                    text = track.title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    fontSize = 11.sp,
                                    color = ApolloColors.SolarGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { onOpenArtist(track.artist) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
