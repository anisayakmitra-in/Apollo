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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
    val startColor: Color,
    val endColor: Color,
    val seed: String
)

private val DefaultExploreCategories = listOf(
    ExploreCategory("Chill & Relax", Color(0xFF0D9488), Color(0xFF134E4A), "chill"),
    ExploreCategory("Pure Energy", Color(0xFFEA580C), Color(0xFF7C2D12), "energy"),
    ExploreCategory("Love & Romance", Color(0xFFDB2777), Color(0xFF701A75), "romance"),
    ExploreCategory("Focus & Study", Color(0xFF4F46E5), Color(0xFF1E1B4B), "focus"),
    ExploreCategory("On The Road", Color(0xFF059669), Color(0xFF064E3B), "road"),
    ExploreCategory("Party & Dance", Color(0xFFD97706), Color(0xFF78350F), "party"),
    ExploreCategory("Gaming Beats", Color(0xFF7C3AED), Color(0xFF3B0764), "gaming"),
    ExploreCategory("Night & Sleep", Color(0xFF1E3A8A), Color(0xFF0F172A), "night")
)

@Composable
fun ExploreScreen(
    tracks: List<Track>,
    smartMixes: List<Playlist>,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onPlayMix: (Playlist) -> Unit,
    onOpenSettings: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    val tokens = LocalApolloTokens.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header with top-right Settings button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DISCOVER",
                        fontSize = 11.sp,
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accent
                    )
                    Text(
                        text = "Explore",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = ApolloColors.TextPrimary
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
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = ApolloColors.TextPrimary)
                }
            }
        }

        // 2-Column Vibrant Mood & Genre Categories Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Browse Categories",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ApolloColors.TextPrimary
                )
                DefaultExploreCategories.chunked(2).forEachIndexed { rowIdx, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEachIndexed { colIdx, cat ->
                            val trackIdx = if (tracks.isEmpty()) 0 else (rowIdx * 2 + colIdx) % tracks.size
                            val sampleArt = tracks.getOrNull(trackIdx)?.artworkUri
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(tokens.cardRadius))
                                    .background(Brush.linearGradient(listOf(cat.startColor, cat.endColor)))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(tokens.cardRadius))
                                    .springClickable {
                                        if (tracks.isNotEmpty()) onPlayTrack(tracks, trackIdx)
                                    }
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = cat.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .fillMaxWidth(0.72f)
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = 12.dp, y = 12.dp)
                                        .rotate(14f)
                                ) {
                                    ArtworkThumbnail(
                                        artworkUri = sampleArt,
                                        seed = cat.seed,
                                        size = 58.dp,
                                        cornerRadius = 10.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Curated Lossless & Smart Mixes Shelf
        if (smartMixes.isNotEmpty() || tracks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Curated Mixes",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ApolloColors.TextPrimary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(tracks.take(6), key = { "exp_${it.id}" }) { track ->
                            val idx = tracks.indexOf(track)
                            Column(
                                modifier = Modifier
                                    .width(146.dp)
                                    .clip(RoundedCornerShape(tokens.cardRadius))
                                    .background(tokens.surface)
                                    .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                                    .clickable { onPlayTrack(tracks, idx) }
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ArtworkThumbnail(track.artworkUri, track.album, size = 126.dp, cornerRadius = 12.dp)
                                Text(
                                    text = track.album,
                                    color = ApolloColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.quality.badgeLabel(),
                                    color = if (track.quality.isLossless) ApolloColors.LosslessMint else ApolloColors.TextSecondary,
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
    }
}
