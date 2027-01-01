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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.core.model.PreferredCodec
import com.apollo.music.core.model.TargetSampleRate
import com.apollo.music.ui.theme.ApolloColors
import kotlin.math.PI
import kotlin.math.sin

/**
 * Live Audio Pipeline & Dual-Deck Visualizer modal:
 * - Proportionally aligned 4-stage animated signal rail (Source -> Decoder -> DSP -> Output)
 * - Live Dual-Deck A/B active deck glow, animated audio bars, and equal-power crossfade meter
 * - Hi-Res DAC sample-rate RGB LED indicator (Standard / 96-192k / 352-768k / DSD)
 * - Quick Codec & Target Sample Rate switcher right beside the live signal path
 */
@Composable
fun AudioPipelineModal(
    state: PlaybackState,
    outputConfig: AudioOutputConfig = state.outputConfig,
    onUpdateOutputConfig: (AudioOutputConfig) -> Unit = {},
    onDismiss: () -> Unit
) {
    val track = state.currentTrack ?: return
    val transition = rememberInfiniteTransition()
    val sparkProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )
    val meterPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    val effectiveRateHz = outputConfig.targetSampleRate.hz.takeIf { it > 0 }
        ?: maxOf(track.quality.sampleRateHz, 44100)
    val isDsd = outputConfig.preferredCodec == PreferredCodec.DSD_DOP ||
        track.quality.codec.contains("DSD", ignoreCase = true)
    val ledColor = when {
        isDsd -> Color(0xFF22D3EE) // Cyan for DSD64-512
        effectiveRateHz >= 352800 -> Color(0xFFC084FC) // Violet for 352.8 / 384 / 768 kHz
        effectiveRateHz >= 88200 -> ApolloColors.SolarGold // Gold for 96 / 192 kHz Hi-Res
        else -> Color(0xFF38BDF8) // Blue for 44.1 / 48 kHz
    }
    val ledLabel = when {
        isDsd -> "DSD MASTER"
        effectiveRateHz >= 352800 -> "ULTRA HI-RES · ${effectiveRateHz / 1000} kHz"
        effectiveRateHz >= 88200 -> "HI-RES · ${effectiveRateHz / 1000} kHz"
        else -> "STANDARD · ${effectiveRateHz / 1000}.${(effectiveRateHz % 1000) / 100} kHz"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 18.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF101014))
                .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(26.dp))
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Hi-Res LED pill
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Audio Pipeline & Dual-Deck", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(ledColor.copy(alpha = 0.14f))
                        .border(1.dp, ledColor.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(ledColor)
                    )
                    Text(ledLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = ledColor)
                }
            }

            // Live Dual-Deck A/B Visualizer
            DualDeckStatusCard(
                activeDeckLabel = state.activeDeckLabel,
                isPlaying = state.isPlaying,
                crossfadeProgress = state.crossfadeProgress,
                crossfadeEnabled = state.crossfadeConfig.enabled,
                crossfadeSec = (state.crossfadeConfig.durationMs / 1000L).toInt(),
                meterPhase = meterPhase,
                accentColor = ledColor
            )

            // 4-Stage Proportionally Aligned Signal Path
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Canvas(modifier = Modifier.width(26.dp).height(216.dp)) {
                    val cx = size.width / 2f
                    val topY = size.height * 0.10f
                    val botY = size.height * 0.90f
                    drawLine(
                        color = Color.White.copy(alpha = 0.18f),
                        start = Offset(cx, topY),
                        end = Offset(cx, botY),
                        strokeWidth = 2.dp.toPx()
                    )
                    if (state.isPlaying) {
                        val sparkY = topY + (botY - topY) * sparkProgress
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, ledColor, Color.Transparent),
                                center = Offset(cx, sparkY),
                                radius = 13.dp.toPx()
                            ),
                            radius = 13.dp.toPx(),
                            center = Offset(cx, sparkY)
                        )
                    }
                    val nodeFractions = listOf(0.10f, 0.37f, 0.63f, 0.90f)
                    val nodeColors = listOf(
                        Color.White,
                        ledColor,
                        if (state.isBitExactBypass) ApolloColors.LosslessMint else ApolloColors.SolarGold,
                        ApolloColors.LosslessMint
                    )
                    nodeFractions.forEachIndexed { idx, frac ->
                        val ny = size.height * frac
                        drawCircle(color = Color(0xFF101014), radius = 6.dp.toPx(), center = Offset(cx, ny))
                        drawCircle(color = nodeColors[idx], radius = 4.dp.toPx(), center = Offset(cx, ny))
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PipelineStage(
                        label = "SOURCE STREAM",
                        detail = "${track.quality.badgeLabel()} · ${track.sourceId}"
                    )
                    PipelineStage(
                        label = "DECODER & PIPELINE",
                        detail = "${outputConfig.pipelineMode.label} · ${outputConfig.targetSampleRate.label}",
                        accent = ledColor
                    )
                    val dspSummary = if (state.isBitExactBypass) {
                        "Bit-Exact Bypass (Zero DSP modification)"
                    } else {
                        val parts = mutableListOf("Float32 SVF")
                        if (state.activeEqProfile.enabled) parts += "15-Band EQ"
                        if (state.activeEqProfile.bassBoostDb >= 0.1f) parts += "Bass +${state.activeEqProfile.bassBoostDb.toInt()}dB"
                        if (state.activeEqProfile.spatialRoomEnabled) parts += "Spatial"
                        parts.joinToString(" · ")
                    }
                    PipelineStage(
                        label = "DSP ENGINE",
                        detail = dspSummary,
                        accent = if (state.isBitExactBypass) ApolloColors.LosslessMint else ApolloColors.SolarGold
                    )
                    PipelineStage(
                        label = "OUTPUT HARDWARE",
                        detail = "${state.activeDevice.name} · ${state.activeDevice.specSummary()}",
                        accent = ApolloColors.LosslessMint
                    )
                }
            }

            // Quick Codec & Sample Rate Switcher
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("QUICK CODEC PREFERENCE", fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold, color = ApolloColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PreferredCodec.entries) { codec ->
                        val selected = outputConfig.preferredCodec == codec
                        Text(
                            text = codec.name.replace("_", " "),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) ApolloColors.SolarGold else Color.White.copy(alpha = 0.10f))
                                .clickable { onUpdateOutputConfig(outputConfig.copy(preferredCodec = codec)) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))
                Text("TARGET SAMPLE RATE (UP TO 768 kHz)", fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold, color = ApolloColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TargetSampleRate.entries) { rate ->
                        val selected = outputConfig.targetSampleRate == rate
                        Text(
                            text = if (rate.hz == 0) "Native" else "${rate.hz / 1000}k",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) ledColor else Color.White.copy(alpha = 0.10f))
                                .clickable { onUpdateOutputConfig(outputConfig.copy(targetSampleRate = rate)) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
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
private fun DualDeckStatusCard(
    activeDeckLabel: String,
    isPlaying: Boolean,
    crossfadeProgress: Float,
    crossfadeEnabled: Boolean,
    crossfadeSec: Int,
    meterPhase: Float,
    accentColor: Color
) {
    val deckAActive = activeDeckLabel == "Deck A"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DeckBadge(
                title = "DECK A",
                subtitle = if (deckAActive && isPlaying) "LIVE" else if (deckAActive) "READY" else "STANDBY",
                active = deckAActive,
                isPlaying = deckAActive && isPlaying,
                meterPhase = meterPhase,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            )
            DeckBadge(
                title = "DECK B",
                subtitle = if (!deckAActive && isPlaying) "LIVE" else if (!deckAActive) "READY" else "STANDBY",
                active = !deckAActive,
                isPlaying = !deckAActive && isPlaying,
                meterPhase = meterPhase + 1.2f,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            )
        }
        val cfText = when {
            crossfadeProgress > 0f -> "Equal-Power Crossfading ${(crossfadeProgress * 100).toInt()}%"
            crossfadeEnabled -> "Equal-Power Crossfade Armed (${crossfadeSec}s)"
            else -> "Gapless Direct Switching"
        }
        Text(
            text = cfText,
            fontSize = 10.sp,
            color = if (crossfadeProgress > 0f) ApolloColors.SolarGold else ApolloColors.TextSecondary,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun DeckBadge(
    title: String,
    subtitle: String,
    active: Boolean,
    isPlaying: Boolean,
    meterPhase: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) accentColor.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
            .border(1.dp, if (active) accentColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (active) Color.White else ApolloColors.TextSecondary)
            Text(subtitle, fontSize = 9.sp, letterSpacing = 1.sp, color = if (active) accentColor else ApolloColors.TextSecondary)
        }
        Canvas(modifier = Modifier.width(24.dp).height(18.dp)) {
            val barCount = 4
            val barW = size.width / (barCount * 2f - 1f)
            for (i in 0 until barCount) {
                val amp = if (isPlaying) {
                    (0.28f + 0.72f * ((sin(meterPhase + i * 1.15f) + 1f) * 0.5f))
                } else if (active) {
                    0.22f
                } else {
                    0.12f
                }
                val h = size.height * amp
                drawRoundRect(
                    color = if (active) accentColor else Color.White.copy(alpha = 0.25f),
                    topLeft = Offset(i * barW * 2f, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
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
