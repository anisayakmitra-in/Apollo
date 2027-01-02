package com.apollo.music.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.dsp.AbSlot
import com.apollo.music.core.dsp.AbTrialState
import com.apollo.music.core.dsp.AudioTelemetrySnapshot
import com.apollo.music.core.dsp.EqPresetCodec
import com.apollo.music.core.dsp.ParametricBand
import com.apollo.music.core.dsp.ShareableEqPreset
import com.apollo.music.core.model.ApolloAppearance
import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.AudioPipelineMode
import com.apollo.music.core.model.CrossfadeConfig
import com.apollo.music.core.model.CrossfeedMode
import com.apollo.music.core.model.EqProfile
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.core.model.PreferredCodec
import com.apollo.music.core.model.TargetSampleRate
import com.apollo.music.core.model.Track
import com.apollo.music.data.converter.ConversionFormat
import com.apollo.music.data.converter.ConversionQuality
import com.apollo.music.ui.components.AbTestModal
import com.apollo.music.ui.components.EqResponseCurveCanvas
import com.apollo.music.ui.components.SpectrumMeterCard
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.LocalApolloTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class AudioLabTab(val label: String) {
    EQ("Equalizer"),
    DYNAMICS("Dynamics & DAC"),
    AUTO_EQ("AutoEQ & Share")
}

private enum class PresetFilter(val label: String) {
    ALL("All"),
    AUTO_EQ("AutoEQ"),
    BUILT_IN("Built-in")
}

/**
 * Apollo Audio Lab & Studio — 3 Dedicated Sub-Pages:
 * 1. Equalizer: 64-Band FFT Telemetry + 15-Band ISO Precision EQ + Bass Boost + Spatial Room
 * 2. Dynamics & DAC: Rotary Volume/Balance/Width Knobs + Binaural Crossfeed + Per-Device Auto-Bind + Blind A/B + 32-bit/768 kHz Output
 * 3. AutoEQ & Share: Hardware Auto-Match + Searchable AutoEQ Bank with Mini Curve Previews + 1-Tap Copy/Import
 */
@Composable
fun EqualizerScreen(
    state: PlaybackState,
    appearance: ApolloAppearance,
    outputConfig: AudioOutputConfig,
    conversionStatus: String?,
    telemetry: AudioTelemetrySnapshot = AudioTelemetrySnapshot(),
    abState: AbTrialState = AbTrialState(),
    boundDeviceMessage: String? = null,
    onSelectAppearance: (ApolloAppearance) -> Unit,
    onUpdateOutputConfig: (AudioOutputConfig) -> Unit,
    onUpdateEq: (EqProfile) -> Unit,
    onUpdateCrossfade: (CrossfadeConfig) -> Unit,
    onVolumeChange: (Float) -> Unit = {},
    onConvertTrack: (Track, ConversionFormat, ConversionQuality) -> Unit,
    onBindCurrentDevice: () -> Unit = {},
    onStartAbTrial: () -> Unit = {},
    onSwitchAbSlot: (AbSlot) -> Unit = {},
    onVoteAbSlot: (AbSlot) -> Unit = {},
    onStopAbTrial: () -> Unit = {},
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    val tokens = LocalApolloTokens.current
    val eq = state.activeEqProfile
    val cf = state.crossfadeConfig
    var activeTab by remember { mutableStateOf(AudioLabTab.EQ) }

    if (abState.isActive) {
        AbTestModal(
            state = abState,
            onSwitchSlot = onSwitchAbSlot,
            onVote = onVoteAbSlot,
            onNextTrial = onStartAbTrial,
            onDismiss = onStopAbTrial
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 18.dp,
            bottom = bottomPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Live Detected Hardware Spec Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Audio Lab",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(14.dp))
                            Text(
                                text = "${state.activeDevice.name} · ${state.activeDevice.specSummary()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = if (state.isBitExactBypass) "BIT-EXACT" else "FLOAT32 DSP",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isBitExactBypass) ApolloColors.LosslessMint else tokens.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.surface)
                            .border(1.dp, tokens.border, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                // 3-Tab Dedicated Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(tokens.surface)
                        .border(1.dp, tokens.border, RoundedCornerShape(16.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AudioLabTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) tokens.accent else Color.Transparent)
                                .clickable { activeTab = tab }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) tokens.onAccent else tokens.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        when (activeTab) {
            AudioLabTab.EQ -> {
                item {
                    SpectrumMeterCard(telemetry = telemetry, isPlaying = state.isPlaying)
                }
                // Tab 1: 15-Band ISO Precision EQ + Quick DSP Pills + Bass Boost + Spatial Room
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardRadius))
                            .background(tokens.surface)
                            .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("15-Band ISO Precision EQ", fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                                Text("Auto-saved for ${state.activeDevice.name}", fontSize = 11.sp, color = tokens.textSecondary)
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

                        // Quick DSP Toggle Pills
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = eq.limiterEnabled,
                                    onClick = { onUpdateEq(eq.copy(limiterEnabled = !eq.limiterEnabled)) },
                                    label = { Text("Limiter") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = tokens.accent,
                                        selectedLabelColor = tokens.onAccent
                                    )
                                )
                            }
                            item {
                                FilterChip(
                                    selected = eq.spatialRoomEnabled,
                                    onClick = { onUpdateEq(eq.copy(spatialRoomEnabled = !eq.spatialRoomEnabled)) },
                                    label = { Text("Spatial Room") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = tokens.accent,
                                        selectedLabelColor = tokens.onAccent
                                    )
                                )
                            }
                            item {
                                FilterChip(
                                    selected = eq.replayGainEnabled,
                                    onClick = { onUpdateEq(eq.copy(replayGainEnabled = !eq.replayGainEnabled)) },
                                    label = { Text("ReplayGain") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = tokens.accent,
                                        selectedLabelColor = tokens.onAccent
                                    )
                                )
                            }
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

                        // Preamp & Bass Boost
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Preamp", color = tokens.textSecondary, fontSize = 12.sp, modifier = Modifier.width(68.dp))
                            Slider(
                                value = eq.preampDb,
                                onValueChange = { onUpdateEq(eq.copy(preampDb = it)) },
                                valueRange = -12f..12f,
                                enabled = eq.enabled,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(activeTrackColor = tokens.accent, thumbColor = tokens.accent)
                            )
                            Text("${eq.preampDb.roundToInt()} dB", color = tokens.textPrimary, fontSize = 12.sp, modifier = Modifier.width(46.dp))
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Bass Boost", color = tokens.textSecondary, fontSize = 12.sp, modifier = Modifier.width(68.dp))
                            Slider(
                                value = eq.bassBoostDb,
                                onValueChange = { onUpdateEq(eq.copy(bassBoostDb = it)) },
                                valueRange = 0f..12f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(activeTrackColor = tokens.accent, thumbColor = tokens.accent)
                            )
                            Text(
                                text = if (eq.bassBoostDb < 0.1f) "Off" else "+${eq.bassBoostDb.roundToInt()}dB",
                                color = if (eq.bassBoostDb >= 0.1f) tokens.accent else tokens.textPrimary,
                                fontSize = 12.sp,
                                modifier = Modifier.width(46.dp)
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
                                Text(label, color = tokens.textSecondary, fontSize = 11.sp, modifier = Modifier.width(44.dp))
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
                                Text("${gain.roundToInt()} dB", color = tokens.textPrimary, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                            }
                        }
                    }
                }
            }

            AudioLabTab.DYNAMICS -> {
                // Tab 2: Tactile Rotary Dials (Volume, Balance, Stereo Width) + Ear-Safe DAC Guard + 32-bit/768 kHz Output + Converter
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardRadius))
                            .background(tokens.surface)
                            .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Dynamics & Rotary Controls", fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                            OutlinedButton(
                                onClick = {
                                    onUpdateEq(eq.copy(balance = 0f, stereoWidthPct = 100f, bassBoostDb = 0f, spatialRoomEnabled = false))
                                    onVolumeChange(0.8f)
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("Reset", fontSize = 11.sp)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Apollo3DRotaryKnob(
                                label = "Volume",
                                valueLabel = "${(state.volume * 100).roundToInt()}%",
                                fraction = state.volume,
                                accent = ApolloColors.LosslessMint,
                                onFractionChange = { onVolumeChange(it) }
                            )
                            Apollo3DRotaryKnob(
                                label = "Balance",
                                valueLabel = when {
                                    eq.balance < -0.05f -> "L ${(abs(eq.balance) * 100).roundToInt()}"
                                    eq.balance > 0.05f -> "R ${(eq.balance * 100).roundToInt()}"
                                    else -> "0.00"
                                },
                                fraction = (eq.balance + 1f) / 2f,
                                accent = tokens.accent,
                                onFractionChange = { f -> onUpdateEq(eq.copy(balance = (f * 2f - 1f).coerceIn(-1f, 1f))) }
                            )
                            Apollo3DRotaryKnob(
                                label = "Width",
                                valueLabel = "${eq.stereoWidthPct.roundToInt()}%",
                                fraction = (eq.stereoWidthPct / 200f).coerceIn(0f, 1f),
                                accent = Color(0xFF38BDF8),
                                onFractionChange = { f -> onUpdateEq(eq.copy(stereoWidthPct = (f * 200f).coerceIn(0f, 200f))) }
                            )
                        }
                        Text(
                            text = "Drag any 3D dial up or down to rotate with tactile haptic detents",
                            fontSize = 10.sp,
                            color = tokens.textSecondary
                        )

                        // Precision Sliders backing the Rotary Gauges
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Volume", color = tokens.textSecondary, fontSize = 12.sp, modifier = Modifier.width(64.dp))
                            Slider(
                                value = state.volume,
                                onValueChange = onVolumeChange,
                                valueRange = 0f..1f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(activeTrackColor = ApolloColors.LosslessMint, thumbColor = ApolloColors.LosslessMint)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Balance", color = tokens.textSecondary, fontSize = 12.sp, modifier = Modifier.width(64.dp))
                            Slider(
                                value = eq.balance,
                                onValueChange = { onUpdateEq(eq.copy(balance = it)) },
                                valueRange = -1f..1f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(activeTrackColor = tokens.accent, thumbColor = tokens.accent)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Width", color = tokens.textSecondary, fontSize = 12.sp, modifier = Modifier.width(64.dp))
                            Slider(
                                value = eq.stereoWidthPct,
                                onValueChange = { onUpdateEq(eq.copy(stereoWidthPct = it)) },
                                valueRange = 0f..200f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(activeTrackColor = Color(0xFF38BDF8), thumbColor = Color(0xFF38BDF8))
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("USB DAC / IEM Ear-Safe Guard", fontSize = 13.sp, color = tokens.textPrimary)
                                Text("Prevents sudden full-volume blast on high-power DACs", fontSize = 11.sp, color = tokens.textSecondary)
                            }
                            Switch(
                                checked = outputConfig.safeVolumeGuardEnabled,
                                onCheckedChange = { onUpdateOutputConfig(outputConfig.copy(safeVolumeGuardEnabled = it)) },
                                colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent)
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Smart Digital Silence Trimmer", fontSize = 13.sp, color = tokens.textPrimary)
                                Text("Skips dead silence (< -60 dBFS) for instant track starts", fontSize = 11.sp, color = tokens.textSecondary)
                            }
                            Switch(
                                checked = outputConfig.skipSilenceEnabled,
                                onCheckedChange = { onUpdateOutputConfig(outputConfig.copy(skipSilenceEnabled = it)) },
                                colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent)
                            )
                        }

                        Text("Binaural Headphone Crossfeed", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CrossfeedMode.entries) { mode ->
                                FilterChip(
                                    selected = eq.crossfeedMode == mode,
                                    onClick = { onUpdateEq(eq.copy(crossfeedMode = mode)) },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = tokens.accent,
                                        selectedLabelColor = tokens.onAccent
                                    )
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onBindCurrentDevice,
                                modifier = Modifier.weight(1f),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent)
                            ) {
                                Text("Bind to ${state.activeDevice.name.take(14)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onStartAbTrial,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Blind A/B Test", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                            }
                        }
                        if (!boundDeviceMessage.isNullOrBlank()) {
                            Text(boundDeviceMessage, fontSize = 11.sp, color = ApolloColors.LosslessMint, fontWeight = FontWeight.SemiBold)
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Dual-Deck Crossfade (${cf.durationMs / 1000}s)", fontSize = 13.sp, color = tokens.textSecondary)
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
                    }
                }

                // Master Hi-Res 32-bit / 768 kHz & DSD Output Switcher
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
                        Text("Hi-Res DAC & Codec Engine (Up to 32-bit / 768 kHz)", fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                        Text(outputConfig.preferredCodec.detail, fontSize = 12.sp, color = tokens.textSecondary)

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

                        Text("Target Sample Rate (44.1 kHz – 768 kHz)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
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

                // Built-In Ad-Free Audio Converter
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
                        Text("Convert Audio (Free · No Ads)", fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                        Text(
                            text = if (currentTrack != null) "Selected: ${currentTrack.title} (${currentTrack.quality.codec})" else "Play or select any local track to convert",
                            fontSize = 12.sp,
                            color = tokens.textSecondary
                        )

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
            }

            AudioLabTab.AUTO_EQ -> {
                // Tab 3: Dedicated Searchable AutoEQ Browser + Hardware Auto-Match + 1-Tap Copy/Import Preset Sharing
                item {
                    val clipboard = LocalClipboardManager.current
                    var searchQuery by remember { mutableStateOf("") }
                    var filter by remember { mutableStateOf(PresetFilter.ALL) }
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

                    // Hardware Auto-Match for connected IEM / Headphone / DAC
                    val matchedPreset = remember(state.activeDevice.name) {
                        val devLower = state.activeDevice.name.lowercase()
                        EqPresetCodec.AUTO_EQ_BANK.firstOrNull { p ->
                            val words = p.name.lowercase().split(" ", "-", "(", ")").filter { it.length >= 3 }
                            words.any { w -> devLower.contains(w) }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Auto-Detected Device Card
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(tokens.cardRadius))
                                .background(tokens.surface)
                                .border(1.dp, tokens.accent.copy(alpha = 0.35f), RoundedCornerShape(tokens.cardRadius))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                                Text("Connected Hardware Auto-Detect", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = tokens.textPrimary)
                            }
                            Text(
                                text = "${state.activeDevice.name} · ${state.activeDevice.specSummary()}",
                                fontSize = 12.sp,
                                color = ApolloColors.LosslessMint
                            )
                            if (matchedPreset != null) {
                                Button(
                                    onClick = {
                                        val mapped = EqProfile.BAND_FREQUENCIES_HZ.map { hz ->
                                            matchedPreset.bands.minByOrNull { abs(it.freqHz - hz) }?.gainDb ?: 0f
                                        }
                                        onUpdateEq(eq.copy(enabled = true, preampDb = matchedPreset.preampDb, bandGainsDb = mapped))
                                        statusMessage = "Auto-matched & applied: ${matchedPreset.name}"
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Apply Matched AutoEQ: ${matchedPreset.name}")
                                }
                            } else {
                                Text(
                                    text = "Search below or paste any AutoEQ / Parametric JSON profile to assign to this device.",
                                    fontSize = 11.sp,
                                    color = tokens.textSecondary
                                )
                            }
                        }

                        // Searchable Preset Library with Mini EQ Curve Previews
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(tokens.cardRadius))
                                .background(tokens.surface)
                                .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                placeholder = { Text("Search AutoEQ, IEMs, Built-in presets...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PresetFilter.entries) { f ->
                                    FilterChip(
                                        selected = filter == f,
                                        onClick = { filter = f },
                                        label = { Text(f.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = tokens.accent,
                                            selectedLabelColor = tokens.onAccent
                                        )
                                    )
                                }
                            }

                            val q = searchQuery.trim().lowercase()
                            if (filter != PresetFilter.BUILT_IN) {
                                val autoList = EqPresetCodec.AUTO_EQ_BANK.filter {
                                    q.isEmpty() || it.name.lowercase().contains(q) || it.targetDevice.lowercase().contains(q)
                                }
                                autoList.forEach { preset ->
                                    val mapped = remember(preset) {
                                        EqProfile.BAND_FREQUENCIES_HZ.map { hz ->
                                            preset.bands.minByOrNull { abs(it.freqHz - hz) }?.gainDb ?: 0f
                                        }
                                    }
                                    PresetPreviewRow(
                                        title = preset.name,
                                        subtitle = "AutoEQ Parametric · ${preset.bands.size} bands · Preamp ${preset.preampDb} dB",
                                        gains = mapped,
                                        accent = tokens.accent,
                                        onClick = {
                                            onUpdateEq(eq.copy(enabled = true, preampDb = preset.preampDb, bandGainsDb = mapped))
                                            statusMessage = "Applied AutoEQ: ${preset.name}"
                                        }
                                    )
                                }
                            }

                            if (filter != PresetFilter.AUTO_EQ) {
                                val builtInList = EqProfile.PRESETS.entries.filter {
                                    q.isEmpty() || it.key.lowercase().contains(q)
                                }
                                builtInList.forEach { (name, gains) ->
                                    PresetPreviewRow(
                                        title = name,
                                        subtitle = "Built-in 15-Band Graphic Curve",
                                        gains = gains,
                                        accent = ApolloColors.LosslessMint,
                                        onClick = {
                                            onUpdateEq(eq.copy(enabled = true, bandGainsDb = gains))
                                            statusMessage = "Applied Built-in: $name"
                                        }
                                    )
                                }
                            }
                        }

                        // 1-Tap Copy, My QR & Scan QR Community Sharing
                        var showMyQr by remember { mutableStateOf(false) }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(tokens.cardRadius))
                                .background(tokens.surface)
                                .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Share & Import EQ Presets (QR + Code)", fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showMyQr = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("My QR", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val clipText = clipboard.getText()?.text.orEmpty()
                                        if (clipText.isNotBlank()) {
                                            importInput = clipText
                                            statusMessage = "Loaded QR/Code from clipboard — tap Import below!"
                                        } else {
                                            statusMessage = "Scan friend's QR with camera or paste apollo://eq/... below"
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Scan / Paste QR", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(currentShareCode))
                                        statusMessage = "Share code copied to clipboard!"
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(14.dp))
                                }
                            }

                            if (showMyQr) {
                                com.apollo.music.ui.components.ApolloQrCodeBox(
                                    payload = currentShareCode,
                                    size = 200.dp,
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                )
                                Text(
                                    text = "Friends can scan this QR to apply your exact 15-band EQ!",
                                    fontSize = 11.sp,
                                    color = tokens.textSecondary
                                )
                            }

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
        }
    }
}

@Composable
private fun Apollo3DRotaryKnob(
    label: String,
    valueLabel: String,
    fraction: Float,
    accent: Color,
    onFractionChange: (Float) -> Unit
) {
    val tokens = LocalApolloTokens.current
    val haptics = LocalHapticFeedback.current
    var liveFraction by remember(fraction) { mutableStateOf(fraction.coerceIn(0f, 1f)) }
    var lastDetent by remember { mutableStateOf((fraction.coerceIn(0f, 1f) * 20).roundToInt()) }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount ->
                        val next = (liveFraction - dragAmount / 240f).coerceIn(0f, 1f)
                        liveFraction = next
                        val detent = (next * 20).roundToInt()
                        if (detent != lastDetent) {
                            lastDetent = detent
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onFractionChange(next)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 5.5.dp.toPx()
                val pad = 7.dp.toPx()
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)

                // Soft volumetric ambient 3D glow behind the floating dial
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(center.x, center.y + 4.dp.toPx()),
                        radius = size.minDimension * 0.48f
                    ),
                    radius = size.minDimension * 0.48f,
                    center = Offset(center.x, center.y + 4.dp.toPx())
                )

                // Soft spatial 3D drop shadow
                drawCircle(
                    color = Color.Black.copy(alpha = 0.65f),
                    radius = size.minDimension * 0.34f,
                    center = Offset(center.x, center.y + 5.dp.toPx())
                )

                // Clean modern floating obsidian glass disc (non-skeuomorphic)
                drawCircle(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF1E1E26), Color(0xFF0E0E14))
                    ),
                    radius = size.minDimension * 0.34f,
                    center = center
                )

                // Subtle top spatial highlight rim
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = size.minDimension * 0.34f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Track arc
                drawArc(
                    color = Color.White.copy(alpha = 0.12f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )

                // Luminous active arc
                drawArc(
                    color = accent,
                    startAngle = 135f,
                    sweepAngle = 270f * liveFraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )

                // Minimal glowing position dot
                val angleRad = (135.0 + 270.0 * liveFraction.coerceIn(0f, 1f)) * PI / 180.0
                val r = size.minDimension * 0.22f
                val nx = center.x + (r * cos(angleRad)).toFloat()
                val ny = center.y + (r * sin(angleRad)).toFloat()
                drawCircle(color = accent.copy(alpha = 0.38f), radius = 6.dp.toPx(), center = Offset(nx, ny))
                drawCircle(color = Color.White, radius = 2.8.dp.toPx(), center = Offset(nx, ny))
            }
        }
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
        Text(valueLabel, fontSize = 10.sp, color = accent, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PresetPreviewRow(
    title: String,
    subtitle: String,
    gains: List<Float>,
    accent: Color,
    onClick: () -> Unit
) {
    val tokens = LocalApolloTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(tokens.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mini EQ Curve Thumbnail
        Canvas(
            modifier = Modifier
                .width(56.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 3.dp, vertical = 3.dp)
        ) {
            val midY = size.height / 2f
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1f
            )
            if (gains.size >= 2) {
                val path = Path()
                val stepX = size.width / (gains.size - 1)
                gains.forEachIndexed { i, g ->
                    val x = i * stepX
                    val y = (midY - (g.coerceIn(-12f, 12f) / 12f) * (size.height * 0.45f))
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path = path, color = accent, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 10.sp, color = tokens.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
