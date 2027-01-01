package com.apollo.music.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlinx.coroutines.delay

/**
 * Standalone Wear OS entry point for Apollo.
 * Circular pure-OLED watch interface with outer sweeping progress ring,
 * spinning artwork disc, tactile transport controls, and quick EQ toggle.
 */
class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ApolloWearScreen()
        }
    }
}

@Composable
private fun ApolloWearScreen() {
    val tracks = remember {
        listOf(
            Track(id = "w1", title = "Golden Lyre", artist = "Solaris Collective", album = "Too Close to the Sun", durationMs = 234_000L, uri = "wear://1", quality = AudioQualityInfo("FLAC", 24, 96000, isLossless = true)),
            Track(id = "w2", title = "Aegean Horizon", artist = "Kestrel & Drift", album = "Nocturne Glass", durationMs = 212_000L, uri = "wear://2", quality = AudioQualityInfo("FLAC", 24, 48000, isLossless = true)),
            Track(id = "w3", title = "Obsidian Rain", artist = "Nyx Architecture", album = "Studio Master", durationMs = 198_000L, uri = "wear://3", quality = AudioQualityInfo("OPUS", bitrateKbps = 320, isLossless = false))
        )
    }

    var trackIdx by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var eqEnabled by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(42_000L) }

    val track = tracks[trackIdx]
    val progress = (positionMs.toFloat() / track.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val accent = Color(0xFFF5A623)

    LaunchedEffect(isPlaying, trackIdx) {
        while (isPlaying) {
            delay(500L)
            positionMs = (positionMs + 500L) % track.durationMs
        }
    }

    val infinite = rememberInfiniteTransition()
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        // Outer circular watch progress ring
        Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(
                text = "APOLLO WEAR",
                fontSize = 9.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )

            // Spinning vinyl/artwork emblem
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(accent, Color(0xFF7C2D12))))
                    .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    .graphicsLayer { rotationZ = if (isPlaying) angle else 0f },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = track.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    color = Color(0xFF9E9EB0),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Tactile watch transport controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        trackIdx = (trackIdx - 1 + tracks.size) % tracks.size
                        positionMs = 0L
                    },
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF18181F))
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .clickable { isPlaying = !isPlaying },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(
                    onClick = {
                        trackIdx = (trackIdx + 1) % tracks.size
                        positionMs = 0L
                    },
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF18181F))
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            // Quick EQ Bypass pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (eqEnabled) accent.copy(alpha = 0.2f) else Color(0xFF18181F))
                    .border(1.dp, if (eqEnabled) accent else Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                    .clickable { eqEnabled = !eqEnabled }
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = if (eqEnabled) accent else Color.Gray, modifier = Modifier.size(12.dp))
                Text(
                    text = if (eqEnabled) "EQ ON" else "BYPASS",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (eqEnabled) accent else Color.Gray
                )
            }
        }
    }
}
