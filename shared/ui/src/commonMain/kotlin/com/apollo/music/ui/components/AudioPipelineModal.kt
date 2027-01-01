package com.apollo.music.ui.components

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.ui.theme.ApolloColors

/**
 * BitChord-inspired Live Audio Pipeline modal showing the real signal path from
 * Track -> Decoder -> Float32 DSP / Bit-Exact Bypass -> Output Device with a
 * glowing animated signal pulse travelling down the rail.
 */
@Composable
fun AudioPipelineModal(
    state: PlaybackState,
    onDismiss: () -> Unit
) {
    val track = state.currentTrack ?: return
    val transition = rememberInfiniteTransition()
    val sparkProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(ApolloColors.GlassTint)
                .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(26.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Audio Pipeline", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("Live signal path, decoder to output", fontSize = 12.sp, color = ApolloColors.TextSecondary)
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                // Animated Vertical Signal Rail + Travelling Light Spark
                Canvas(modifier = Modifier.width(24.dp).height(210.dp)) {
                    val cx = size.width / 2f
                    drawLine(
                        color = Color.White.copy(alpha = 0.16f),
                        start = Offset(cx, 12f),
                        end = Offset(cx, size.height - 12f),
                        strokeWidth = 2.dp.toPx()
                    )
                    val sparkY = 12f + (size.height - 24f) * sparkProgress
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, ApolloColors.SolarGold, Color.Transparent),
                            center = Offset(cx, sparkY),
                            radius = 12.dp.toPx()
                        ),
                        radius = 12.dp.toPx(),
                        center = Offset(cx, sparkY)
                    )
                    val nodeYs = listOf(16f, 76f, 136f, 196f)
                    val nodeColors = listOf(
                        Color.White,
                        Color.White.copy(alpha = 0.85f),
                        ApolloColors.SolarGold,
                        ApolloColors.LosslessMint
                    )
                    nodeYs.forEachIndexed { idx, ny ->
                        drawCircle(color = Color.Black, radius = 6.dp.toPx(), center = Offset(cx, ny))
                        drawCircle(color = nodeColors[idx], radius = 4.dp.toPx(), center = Offset(cx, ny))
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.weight(1f)) {
                    PipelineStage(
                        label = "TRACK INFO",
                        detail = "${track.quality.badgeLabel()} · Source: ${track.sourceId}"
                    )
                    PipelineStage(
                        label = "DECODER & RESAMPLER",
                        detail = "Native PCM · Passthrough (${track.quality.sampleRateHz} Hz)"
                    )
                    PipelineStage(
                        label = "DSP ENGINE",
                        detail = if (state.isBitExactBypass) {
                            "Bit-Exact Bypass (Raw PCM untouched)"
                        } else {
                            "Float32 SVF EQ · Preamp ${state.activeEqProfile.preampDb} dB"
                        },
                        accent = if (state.isBitExactBypass) ApolloColors.LosslessMint else ApolloColors.SolarGold
                    )
                    PipelineStage(
                        label = "OUTPUT DEVICE",
                        detail = "${state.activeDevice.name} (${state.activeDevice.type.name})"
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .springClickable(onClick = onDismiss)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Done", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun PipelineStage(
    label: String,
    detail: String,
    accent: Color = Color.White
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold, color = ApolloColors.TextSecondary)
        Text(detail, fontSize = 12.sp, color = accent, fontWeight = FontWeight.Medium)
    }
}
