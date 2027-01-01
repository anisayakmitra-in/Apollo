package com.apollo.music.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apollo.music.core.model.PlayerStyle
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.trackAccentColors

/**
 * 120fps animated Player Skin deck renderer for Now Playing:
 * - MODERN_VINYL: Translucent luminous frosted disc + spinning cover art + animated tonearm
 * - CLASSIC_VINYL: Matte black grooved vinyl + specular sheen + spinning label + tonearm
 * - CD_DECK: Translucent square jewel deck + spinning iridescent CD cover + spindle ring
 * - CASSETTE: Retro-modern translucent dark cassette shell + dual spinning reels + cover window
 */
@Composable
fun AnimatedPlayerSkinDeck(
    style: PlayerStyle,
    artworkUri: String?,
    seed: String?,
    isPlaying: Boolean,
    deckSize: Dp = 260.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition()
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (style == PlayerStyle.CASSETTE) 3200 else 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )
    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 24f else 4f,
        animationSpec = spring(dampingRatio = 0.78f)
    )
    val activeAngle = if (isPlaying) spinAngle else 0f
    val (c1, c2) = trackAccentColors(seed)

    when (style) {
        PlayerStyle.FULL_BLEED -> {
            // Full-bleed is rendered behind the entire NowPlayingOverlay
            Spacer(modifier = modifier.size(1.dp))
        }

        PlayerStyle.MODERN_VINYL, PlayerStyle.CLASSIC_VINYL -> {
            val isModern = style == PlayerStyle.MODERN_VINYL
            Box(
                modifier = modifier.size(deckSize),
                contentAlignment = Alignment.Center
            ) {
                // Vinyl disc + grooves
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .graphicsLayer { rotationZ = activeAngle }
                ) {
                    val r = size.minDimension / 2f
                    val discBrush = if (isModern) {
                        Brush.radialGradient(
                            colors = listOf(c1.copy(alpha = 0.55f), c2.copy(alpha = 0.85f), Color(0xFF0E1018))
                        )
                    } else {
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF1E1E22), Color(0xFF0A0A0D), Color(0xFF141418))
                        )
                    }
                    drawCircle(brush = discBrush, radius = r)
                    // Subtle grooves
                    for (step in 1..6) {
                        drawCircle(
                            color = Color.White.copy(alpha = if (isModern) 0.09f else 0.06f),
                            radius = r * (0.54f + step * 0.068f),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f),
                        radius = r,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                // Rotating center label artwork
                ArtworkThumbnail(
                    artworkUri = artworkUri,
                    seed = seed,
                    size = deckSize * 0.48f,
                    cornerRadius = deckSize * 0.24f,
                    modifier = Modifier
                        .graphicsLayer { rotationZ = activeAngle }
                        .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                )

                // Center spindle dot
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0A0D))
                        .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                )

                // Animated pivoting tonearm (top-right)
                Canvas(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(width = 56.dp, height = deckSize * 0.58f)
                        .graphicsLayer {
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.75f, 0.08f)
                            rotationZ = tonearmAngle
                        }
                ) {
                    val pivot = Offset(size.width * 0.75f, size.height * 0.08f)
                    val tip = Offset(size.width * 0.35f, size.height * 0.86f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.88f),
                        start = pivot,
                        end = tip,
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = pivot)
                    drawCircle(color = Color(0xFF141418), radius = 2.5.dp.toPx(), center = pivot)
                    drawRoundRect(
                        color = ApolloColors.SolarGold,
                        topLeft = Offset(tip.x - 4.dp.toPx(), tip.y - 2.dp.toPx()),
                        size = Size(8.dp.toPx(), 14.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx())
                    )
                }
            }
        }

        PlayerStyle.CD_DECK -> {
            Box(
                modifier = modifier
                    .size(deckSize)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(30.dp))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                ArtworkThumbnail(
                    artworkUri = artworkUri,
                    seed = seed,
                    size = deckSize - 40.dp,
                    cornerRadius = (deckSize - 40.dp) / 2f,
                    modifier = Modifier
                        .graphicsLayer { rotationZ = activeAngle }
                        .border(2.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                )
                // Metallic iridescent center CD ring
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.26f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A0A0E))
                    )
                }
            }
        }

        PlayerStyle.CASSETTE -> {
            Box(
                modifier = modifier
                    .width(deckSize * 1.08f)
                    .height(deckSize * 0.72f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF1A1A22).copy(alpha = 0.88f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
                    .padding(14.dp)
            ) {
                // Inner artwork label window
                ArtworkThumbnail(
                    artworkUri = artworkUri,
                    seed = seed,
                    size = deckSize * 0.96f,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(deckSize * 0.44f)
                        .align(Alignment.TopCenter)
                )
                // Dual spinning tape reels over window
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(52.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(2) {
                        CassetteReel(angle = activeAngle)
                    }
                }
                // Bottom trapezoid deck grip
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.72f)
                        .height(22.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
                        .background(Color.Black.copy(alpha = 0.52f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
                )
            }
        }
    }
}

@Composable
private fun CassetteReel(angle: Float) {
    Canvas(
        modifier = Modifier
            .size(38.dp)
            .graphicsLayer { rotationZ = angle }
    ) {
        val r = size.minDimension / 2f
        drawCircle(color = Color.Black.copy(alpha = 0.72f), radius = r)
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = r * 0.82f, style = Stroke(width = 2.dp.toPx()))
        for (i in 0 until 6) {
            val rad = Math.toRadians(i * 60.0)
            val x1 = center.x + (r * 0.3f * kotlin.math.cos(rad)).toFloat()
            val y1 = center.y + (r * 0.3f * kotlin.math.sin(rad)).toFloat()
            val x2 = center.x + (r * 0.78f * kotlin.math.cos(rad)).toFloat()
            val y2 = center.y + (r * 0.78f * kotlin.math.sin(rad)).toFloat()
            drawLine(Color.White.copy(alpha = 0.9f), Offset(x1, y1), Offset(x2, y2), strokeWidth = 2.dp.toPx())
        }
        drawCircle(color = Color(0xFF141418), radius = r * 0.32f)
    }
}
