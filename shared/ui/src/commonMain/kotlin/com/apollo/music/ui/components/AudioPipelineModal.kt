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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.OutputDeviceType
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.core.model.PreferredCodec
import com.apollo.music.core.model.TargetSampleRate
import com.apollo.music.ui.theme.ApolloColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Audiophile 4-Card Live Audio Pipeline Inspector & Dual-Deck Visualizer:
 * 1. Source & Stream Metadata
 * 2. Decoder Engine + Live Dual-Deck A/B
 * 3. Apollo DSP & Effects Chain
 * 4. Audio Output Sink + Signal Verdict + Quick Codec/768 kHz Switcher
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
        isDsd -> Color(0xFF22D3EE)
        effectiveRateHz >= 352800 -> Color(0xFFC084FC)
        effectiveRateHz >= 88200 -> ApolloColors.SolarGold
        else -> Color(0xFF38BDF8)
    }
    val qualityPill = when {
        isDsd -> "DSD MASTER"
        track.quality.isLossless -> "LOSSLESS"
        else -> "HIGH QUALITY"
    }
    val khzLabel = if (effectiveRateHz % 1000 == 0) "${effectiveRateHz / 1000}.0 kHz" else "${effectiveRateHz / 1000}.${(effectiveRateHz % 1000) / 100} kHz"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF0A0A0E))
                .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(26.dp))
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Audio Pipeline", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        text = qualityPill,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = ledColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ledColor.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.8f))
                }
            }

            // Live Dual-Deck A/B Strip
            DualDeckStatusCard(
                activeDeckLabel = state.activeDeckLabel,
                isPlaying = state.isPlaying,
                crossfadeProgress = state.crossfadeProgress,
                crossfadeEnabled = state.crossfadeConfig.enabled,
                crossfadeSec = (state.crossfadeConfig.durationMs / 1000L).toInt(),
                meterPhase = meterPhase,
                accentColor = ledColor
            )

            // Card 1: Source & Stream Metadata
            PipelineSectionCard(
                icon = Icons.Rounded.GraphicEq,
                iconTint = Color(0xFF38BDF8),
                title = "Source & Stream Metadata"
            ) {
                val providerLabel = when {
                    track.sourceId.startsWith("jiosaavn") -> "JioSaavn HD"
                    track.sourceId == "ytmusic_innertube" -> "YouTube Music"
                    track.sourceId == "local" -> "Local Storage"
                    else -> track.sourceId
                }
                PipelineRow("Provider Source", providerLabel)
                PipelineRow("Codec Format", track.quality.codec.uppercase())
                PipelineRow("Bit Depth", if (track.quality.isLossless) "${track.quality.bitDepth}-bit Lossless" else "Lossy (Compressed Stream)")
                PipelineRow("Sample Rate", "${track.quality.sampleRateHz / 1000}.${(track.quality.sampleRateHz % 1000) / 100} kHz")
                PipelineRow("Container Bitrate", if (track.quality.bitrateKbps > 0) "${track.quality.bitrateKbps} kbps" else "Variable / Lossless")
                PipelineRow("Channel Layout", "Stereo (2.0 ch)")
            }

            // Card 2: Decoder Engine
            PipelineSectionCard(
                icon = Icons.Rounded.Memory,
                iconTint = Color(0xFF60A5FA),
                title = "Decoder Engine"
            ) {
                PipelineRow("Decoder Engine", "Media3 / Hardware ${track.quality.codec.uppercase()} Decoder")
                PipelineRow("Target Sample Rate", "${outputConfig.targetSampleRate.label} ($khzLabel)")
                PipelineRow(
                    "Internal Precision",
                    if (state.isBitExactBypass) "Direct Native PCM (Zero-Copy)" else "32-bit Float Precision"
                )
                PipelineRow("Processing Pipeline", outputConfig.pipelineMode.label)
            }

            // Card 3: Apollo DSP & Effects Chain
            val eq = state.activeEqProfile
            PipelineSectionCard(
                icon = Icons.Rounded.Tune,
                iconTint = ApolloColors.SolarGold,
                title = "Apollo DSP & Effects Chain"
            ) {
                PipelineRow(
                    "Master DSP",
                    if (state.isBitExactBypass) "Bypassed (Bit-Perfect)" else "Active (Float32 SVF)",
                    valueColor = if (state.isBitExactBypass) ApolloColors.LosslessMint else ApolloColors.SolarGold
                )
                PipelineRow("15-Band ISO EQ", if (eq.enabled) "Active (Preamp ${eq.preampDb.roundToInt()} dB)" else "Bypassed")
                PipelineRow("Bass Boost (75 Hz)", if (eq.bassBoostDb >= 0.1f) "+${eq.bassBoostDb.roundToInt()} dB Low-Shelf" else "Disabled")
                PipelineRow("Spatial Room", if (eq.spatialRoomEnabled) "Active (Haas Crossfeed)" else "Bypassed (Bit-Perfect)")
                PipelineRow("Stereo Width", if (abs(eq.stereoWidthPct - 100f) > 0.5f) "${eq.stereoWidthPct.roundToInt()}%" else "100% (Neutral)")
                PipelineRow("Soft-Knee Limiter", if (eq.limiterEnabled) "Armed (-1 dBFS)" else "Disabled")
                PipelineRow("AutoMix Crossfade", if (state.crossfadeConfig.enabled) "${state.crossfadeConfig.durationMs / 1000}s Equal-Power" else "Disabled")
                PipelineRow(
                    "DSP Bit-Exactness",
                    if (state.isBitExactBypass) "100% Bit-Exact Passthrough" else "Enhanced (32-bit Float Apollo DSP)",
                    valueColor = if (state.isBitExactBypass) ApolloColors.LosslessMint else Color.White
                )
            }

            // Card 4: Audio Output Sink
            val dev = state.activeDevice
            PipelineSectionCard(
                icon = Icons.Rounded.Speaker,
                iconTint = ApolloColors.LosslessMint,
                title = "Audio Output Sink"
            ) {
                val routeLabel = when (dev.type) {
                    OutputDeviceType.USB_DAC -> "USB DAC (${dev.name})"
                    OutputDeviceType.BLUETOOTH -> "Bluetooth (${dev.name})"
                    OutputDeviceType.WIRED_HEADSET -> "Wired (${dev.name})"
                    else -> dev.name
                }
                PipelineRow("Output Route", routeLabel, valueColor = ApolloColors.LosslessMint)
                PipelineRow("Sink Capability", dev.specSummary())
                PipelineRow(
                    "Mixer Mode",
                    if (dev.supportsBitPerfectUsb) "Android 14+ Bit-Perfect USB Direct" else "App Bit-Exact PCM (OS Mixer)"
                )
                PipelineRow("Sink Sample Rate", khzLabel)
                PipelineRow(
                    "Signal Verdict",
                    when {
                        dev.supportsBitPerfectUsb && state.isBitExactBypass -> "True Bit-Perfect USB DAC Direct"
                        state.isBitExactBypass -> "Bit-Exact App Pipeline"
                        else -> "32-bit Float Studio DSP"
                    },
                    valueColor = ledColor
                )
            }

            // Quick Codec & Sample Rate Switcher
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("QUICK CODEC & SAMPLE RATE (UP TO 768 kHz)", fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, color = ApolloColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PreferredCodec.entries) { codec ->
                        val selected = outputConfig.preferredCodec == codec
                        Text(
                            text = codec.name.replace("_", " "),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) ApolloColors.SolarGold else Color.White.copy(alpha = 0.09f))
                                .clickable { onUpdateOutputConfig(outputConfig.copy(preferredCodec = codec)) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TargetSampleRate.entries) { rate ->
                        val selected = outputConfig.targetSampleRate == rate
                        Text(
                            text = if (rate.hz == 0) "Native" else "${rate.hz / 1000}k",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) ledColor else Color.White.copy(alpha = 0.09f))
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
private fun PipelineSectionCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF14141A))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        content()
    }
}

@Composable
private fun PipelineRow(
    label: String,
    value: String,
    valueColor: Color = Color.White
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.sp, color = ApolloColors.TextSecondary, modifier = Modifier.padding(end = 10.dp))
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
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
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF14141A))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
            .border(1.dp, if (active) accentColor.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (active) Color.White else ApolloColors.TextSecondary)
            Text(subtitle, fontSize = 9.sp, letterSpacing = 1.sp, color = if (active) accentColor else ApolloColors.TextSecondary)
        }
        Canvas(modifier = Modifier.width(22.dp).height(16.dp)) {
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
