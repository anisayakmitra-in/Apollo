package com.apollo.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.dsp.EqPresetCodec
import com.apollo.music.core.dsp.ParametricBand
import com.apollo.music.core.dsp.ShareableEqPreset
import com.apollo.music.core.model.ApolloAppearance
import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.AudioPipelineMode
import com.apollo.music.core.model.CrossfadeConfig
import com.apollo.music.core.model.EqProfile
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.core.model.PreferredCodec
import com.apollo.music.core.model.TargetSampleRate
import com.apollo.music.core.model.Track
import com.apollo.music.data.converter.ConversionFormat
import com.apollo.music.data.converter.ConversionQuality
import com.apollo.music.ui.components.EqResponseCurveCanvas
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.LocalApolloTokens
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Apollo Audio Lab & Studio Settings:
 * - Signature Solar Noir Appearance
 * - 15-Band ISO Parametric & Graphic EQ + Bass Boost + Spatial Room + Stereo Width + Balance + Limiter + ReplayGain
 * - Developer Audio Output & Codec Switcher (Codec, Sample Rate, Pipeline Mode)
 * - Built-in Ad-Free Audio Converter (MP3, M4A, WAV, FLAC, OPUS)
 * - Community Preset Sharing (Apollo Share Codes, Parametric JSON, AutoEQ Text)
 */
@Composable
fun EqualizerScreen(
    state: PlaybackState,
    appearance: ApolloAppearance,
    outputConfig: AudioOutputConfig,
    conversionStatus: String?,
    onSelectAppearance: (ApolloAppearance) -> Unit,
    onUpdateOutputConfig: (AudioOutputConfig) -> Unit,
    onUpdateEq: (EqProfile) -> Unit,
    onUpdateCrossfade: (CrossfadeConfig) -> Unit,
    onConvertTrack: (Track, ConversionFormat, ConversionQuality) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    val tokens = LocalApolloTokens.current
    val eq = state.activeEqProfile
    val cf = state.crossfadeConfig

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        text = "Audio Lab & Studio",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = ApolloColors.TextPrimary
                    )
                    Text(
                        text = "Output: ${state.activeDevice.name} (${state.activeDevice.type.name})",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.accent
                    )
                }
                Text(
                    text = if (state.isBitExactBypass) "BIT-EXACT BYPASS" else "FLOAT32 DSP",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (state.isBitExactBypass) ApolloColors.LosslessMint else tokens.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(tokens.cardRadius / 2))
                        .background(tokens.surface)
                        .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius / 2))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // 1. Appearance Theme Switcher
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.cardRadius))
                    .background(tokens.surface)
                    .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Appearance Style", fontWeight = FontWeight.SemiBold, color = ApolloColors.TextPrimary)
                Text(appearance.subtitle, fontSize = 12.sp, color = ApolloColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ApolloAppearance.entries) { style ->
                        FilterChip(
                            selected = appearance == style,
                            onClick = { onSelectAppearance(style) },
                            label = { Text(style.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.accent,
                                selectedLabelColor = tokens.onAccent
                            )
                        )
                    }
                }
            }
        }

        // 2. 15-Band ISO Parametric / Graphic EQ + Spatial Width + Balance
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.cardRadius))
                    .background(tokens.surface)
                    .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("15-Band ISO Precision EQ", fontWeight = FontWeight.SemiBold, color = ApolloColors.TextPrimary)
                        Text("Saved automatically per output device", fontSize = 12.sp, color = ApolloColors.TextSecondary)
                    }
                    Switch(
                        checked = eq.enabled,
                        onCheckedChange = { onUpdateEq(eq.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent)
                    )
                }

                EqResponseCurveCanvas(
                    bandGainsDb = eq.bandGainsDb,
                    enabled = eq.enabled
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EqProfile.PRESETS.entries.toList()) { (name, gains) ->
                        FilterChip(
                            selected = eq.bandGainsDb == gains && eq.enabled,
                            onClick = { onUpdateEq(eq.copy(enabled = true, bandGainsDb = gains)) },
                            label = { Text(name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.accent,
                                selectedLabelColor = tokens.onAccent
                            )
                        )
                    }
                }

                // Preamp, Stereo Width, Balance
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Preamp", color = ApolloColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
                    Slider(
                        value = eq.preampDb,
                        onValueChange = { onUpdateEq(eq.copy(preampDb = it)) },
                        valueRange = -12f..12f,
                        enabled = eq.enabled,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(activeTrackColor = tokens.accent, thumbColor = tokens.accent)
                    )
                    Text("${eq.preampDb.roundToInt()} dB", color = ApolloColors.TextPrimary, fontSize = 12.sp)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Stereo Width", color = ApolloColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
                    Slider(
                        value = eq.stereoWidthPct,
                        onValueChange = { onUpdateEq(eq.copy(stereoWidthPct = it)) },
                        valueRange = 0f..200f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(activeTrackColor = tokens.accent, thumbColor = tokens.accent)
                    )
                    Text("${eq.stereoWidthPct.roundToInt()}%", color = ApolloColors.TextPrimary, fontSize = 12.sp)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("L/R Balance", color = ApolloColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
                    Slider(
                        value = eq.balance,
                        onValueChange = { onUpdateEq(eq.copy(balance = it)) },
                        valueRange = -1f..1f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(activeTrackColor = tokens.accent, thumbColor = tokens.accent)
                    )
                    Text(
                        text = when {
                            eq.balance < -0.05f -> "L ${(abs(eq.balance) * 100).roundToInt()}"
                            eq.balance > 0.05f -> "R ${(eq.balance * 100).roundToInt()}"
                            else -> "Center"
                        },
                        color = ApolloColors.TextPrimary,
                        fontSize = 12.sp
                    )
                }

                // Bass Boost (75 Hz Low-Shelf) & Spatial Room Crossfeed
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bass Boost", color = ApolloColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
                    Slider(
                        value = eq.bassBoostDb,
                        onValueChange = { onUpdateEq(eq.copy(bassBoostDb = it)) },
                        valueRange = 0f..12f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(activeTrackColor = tokens.accent, thumbColor = tokens.accent)
                    )
                    Text(
                        text = if (eq.bassBoostDb < 0.1f) "Off" else "+${eq.bassBoostDb.roundToInt()} dB",
                        color = if (eq.bassBoostDb >= 0.1f) tokens.accent else ApolloColors.TextPrimary,
                        fontSize = 12.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Spatial Room", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ApolloColors.TextPrimary)
                        Text("Natural headphone crossfeed & room stage", fontSize = 11.sp, color = ApolloColors.TextSecondary)
                    }
                    Switch(
                        checked = eq.spatialRoomEnabled,
                        onCheckedChange = { onUpdateEq(eq.copy(spatialRoomEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent)
                    )
                }

                // 15 ISO Bands
                EqProfile.BAND_FREQUENCIES_HZ.forEachIndexed { idx, hz ->
                    val label = when {
                        hz >= 1000f && hz % 1000f == 0f -> "${(hz / 1000f).roundToInt()}kHz"
                        hz >= 1000f -> "${hz / 1000f}kHz"
                        else -> "${hz.roundToInt()}Hz"
                    }
                    val gain = eq.bandGainsDb.getOrElse(idx) { 0f }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = ApolloColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(end = 8.dp))
                        Slider(
                            value = gain,
                            onValueChange = { v ->
                                val updated = MutableList(15) { i -> eq.bandGainsDb.getOrElse(i) { 0f } }
                                updated[idx] = v
                                onUpdateEq(eq.copy(bandGainsDb = updated))
                            },
                            valueRange = -12f..12f,
                            enabled = eq.enabled,
                            modifier = Modifier.weight(1f).height(24.dp),
                            colors = SliderDefaults.colors(activeTrackColor = tokens.accent, thumbColor = Color.White)
                        )
                        Text("${gain.roundToInt()} dB", color = ApolloColors.TextPrimary, fontSize = 11.sp)
                    }
                }
            }
        }

        // 3. Developer Audio Output & Codec Switcher
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.cardRadius))
                    .background(tokens.surface)
                    .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Developer Audio & Codec Options", fontWeight = FontWeight.SemiBold, color = ApolloColors.TextPrimary)
                Text(outputConfig.preferredCodec.detail, fontSize = 12.sp, color = ApolloColors.TextSecondary)

                Text("Preferred Playback Codec", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PreferredCodec.entries) { codec ->
                        FilterChip(
                            selected = outputConfig.preferredCodec == codec,
                            onClick = { onUpdateOutputConfig(outputConfig.copy(preferredCodec = codec)) },
                            label = { Text(codec.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.accent,
                                selectedLabelColor = tokens.onAccent
                            )
                        )
                    }
                }

                Text("Target Sample Rate", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TargetSampleRate.entries) { rate ->
                        FilterChip(
                            selected = outputConfig.targetSampleRate == rate,
                            onClick = { onUpdateOutputConfig(outputConfig.copy(targetSampleRate = rate)) },
                            label = { Text(rate.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.accent,
                                selectedLabelColor = tokens.onAccent
                            )
                        )
                    }
                }

                Text("Audio Pipeline Mode", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AudioPipelineMode.entries) { mode ->
                        FilterChip(
                            selected = outputConfig.pipelineMode == mode,
                            onClick = { onUpdateOutputConfig(outputConfig.copy(pipelineMode = mode)) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.accent,
                                selectedLabelColor = tokens.onAccent
                            )
                        )
                    }
                }
            }
        }

        // 4. Built-In Ad-Free Audio Converter
        item {
            var targetFormat by remember { mutableStateOf(ConversionFormat.FLAC) }
            var targetQuality by remember { mutableStateOf(ConversionQuality.LOSSLESS_24) }
            val currentTrack = state.currentTrack

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.cardRadius))
                    .background(tokens.surface)
                    .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Convert Audio (Free · No Ads)", fontWeight = FontWeight.SemiBold, color = ApolloColors.TextPrimary)
                Text(
                    text = if (currentTrack != null) "Selected: ${currentTrack.title} (${currentTrack.quality.codec})" else "Play or select any local track to convert",
                    fontSize = 12.sp,
                    color = ApolloColors.TextSecondary
                )

                Text("Format", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ConversionFormat.entries) { fmt ->
                        FilterChip(
                            selected = targetFormat == fmt,
                            onClick = {
                                targetFormat = fmt
                                targetQuality = if (fmt.isLossless) ConversionQuality.LOSSLESS_16 else ConversionQuality.KBPS_320
                            },
                            label = { Text(fmt.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.accent,
                                selectedLabelColor = tokens.onAccent
                            )
                        )
                    }
                }

                Text("Quality", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                val availableQualities = if (targetFormat.isLossless) {
                    listOf(ConversionQuality.LOSSLESS_16, ConversionQuality.LOSSLESS_24)
                } else {
                    listOf(ConversionQuality.KBPS_128, ConversionQuality.KBPS_192, ConversionQuality.KBPS_320)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableQualities) { q ->
                        FilterChip(
                            selected = targetQuality == q,
                            onClick = { targetQuality = q },
                            label = { Text(q.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.accent,
                                selectedLabelColor = tokens.onAccent
                            )
                        )
                    }
                }

                Button(
                    onClick = { if (currentTrack != null) onConvertTrack(currentTrack, targetFormat, targetQuality) },
                    enabled = currentTrack != null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Convert & Play (${targetFormat.label})")
                }

                if (conversionStatus != null) {
                    Text(conversionStatus, fontSize = 12.sp, color = ApolloColors.LosslessMint)
                }
            }
        }

        // 5. Transitions, Limiter & ReplayGain
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.cardRadius))
                    .background(tokens.surface)
                    .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Transitions & Dynamics", fontWeight = FontWeight.SemiBold, color = ApolloColors.TextPrimary)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Dual-Deck Equal-Power Crossfade (${cf.durationMs / 1000}s)", fontSize = 13.sp, color = ApolloColors.TextSecondary)
                    Switch(
                        checked = cf.enabled,
                        onCheckedChange = { onUpdateCrossfade(cf.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent)
                    )
                }
                Slider(
                    value = (cf.durationMs / 1000f),
                    onValueChange = { sec -> onUpdateCrossfade(cf.copy(durationMs = sec.roundToInt() * 1000L)) },
                    valueRange = 0f..12f,
                    enabled = cf.enabled,
                    colors = SliderDefaults.colors(activeTrackColor = tokens.accent, thumbColor = tokens.accent)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Soft-Knee Peak Limiter", fontSize = 13.sp, color = ApolloColors.TextSecondary)
                    Switch(
                        checked = eq.limiterEnabled,
                        onCheckedChange = { onUpdateEq(eq.copy(limiterEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ReplayGain Loudness Normalization", fontSize = 13.sp, color = ApolloColors.TextSecondary)
                    Switch(
                        checked = eq.replayGainEnabled,
                        onCheckedChange = { onUpdateEq(eq.copy(replayGainEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent)
                    )
                }
            }
        }

        // 6. AutoEQ Bank & Community Preset Sharing
        item {
            var importInput by remember { mutableStateOf("") }
            var statusMessage by remember { mutableStateOf<String?>(null) }

            val currentShareCode = remember(eq) {
                val preset = ShareableEqPreset(
                    name = "${eq.deviceName} EQ",
                    targetDevice = eq.deviceName,
                    preampDb = eq.preampDb,
                    balance = eq.balance,
                    limiterEnabled = eq.limiterEnabled,
                    bands = EqProfile.BAND_FREQUENCIES_HZ.mapIndexed { idx, hz ->
                        ParametricBand(freqHz = hz, gainDb = eq.bandGainsDb.getOrElse(idx) { 0f })
                    }
                )
                EqPresetCodec.encodeShareCode(preset)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.cardRadius))
                    .background(tokens.surface)
                    .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("AutoEQ & Preset Sharing", fontWeight = FontWeight.SemiBold, color = ApolloColors.TextPrimary)
                Text(
                    "Load headphone AutoEQ curves, share your Apollo EQ code, or paste Parametric JSON / AutoEQ text.",
                    fontSize = 12.sp,
                    color = ApolloColors.TextSecondary
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EqPresetCodec.AUTO_EQ_BANK) { autoPreset ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val mapped = EqProfile.BAND_FREQUENCIES_HZ.map { hz ->
                                    autoPreset.bands.minByOrNull { abs(it.freqHz - hz) }?.gainDb ?: 0f
                                }
                                onUpdateEq(eq.copy(enabled = true, preampDb = autoPreset.preampDb, bandGainsDb = mapped))
                                statusMessage = "Applied AutoEQ: ${autoPreset.name}"
                            },
                            label = { Text(autoPreset.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = tokens.surfaceElevated,
                                labelColor = ApolloColors.TextPrimary
                            )
                        )
                    }
                }

                Text(
                    text = "Share Code: ${currentShareCode.take(56)}...",
                    fontSize = 11.sp,
                    color = tokens.accent
                )

                OutlinedTextField(
                    value = importInput,
                    onValueChange = { importInput = it },
                    placeholder = { Text("Paste apollo://eq/..., Parametric JSON, or AutoEQ text") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val imported = EqPresetCodec.importAny(importInput)
                        if (imported != null) {
                            val mapped = EqProfile.BAND_FREQUENCIES_HZ.map { hz ->
                                imported.bands.minByOrNull { abs(it.freqHz - hz) }?.gainDb ?: 0f
                            }
                            onUpdateEq(eq.copy(enabled = true, preampDb = imported.preampDb, bandGainsDb = mapped))
                            statusMessage = "Imported \"${imported.name}\" (${imported.bands.size} bands)"
                            importInput = ""
                        } else {
                            statusMessage = "Could not parse EQ preset — verify format"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import Shared EQ Preset")
                }

                if (statusMessage != null) {
                    Text(statusMessage!!, fontSize = 12.sp, color = ApolloColors.LosslessMint)
                }
            }
        }
    }
}
