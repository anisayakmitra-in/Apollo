package com.apollo.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.model.CrossfadeConfig
import com.apollo.music.core.model.EqProfile
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.ui.theme.ApolloColors
import kotlin.math.roundToInt

/**
 * Poweramp-inspired Audio & DSP screen:
 * - Shows active output device & auto-linked EQ profile
 * - Displays Bit-Exact Bypass badge when DSP is off
 * - 10-band Float32 SVF EQ + Preamp + ReplayGain + Limiter + Crossfade controls
 */
@Composable
fun EqualizerScreen(
    state: PlaybackState,
    onUpdateEq: (EqProfile) -> Unit,
    onUpdateCrossfade: (CrossfadeConfig) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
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
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Audio & DSP",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = ApolloColors.TextPrimary
                    )
                    Text(
                        text = "Output: ${state.activeDevice.name} (${state.activeDevice.type.name})",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApolloColors.SolarGold
                    )
                }
                Text(
                    text = if (state.isBitExactBypass) "BIT-EXACT BYPASS" else "FLOAT32 DSP",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (state.isBitExactBypass) ApolloColors.LosslessMint else ApolloColors.SolarGold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ApolloColors.GlassTint)
                        .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Master EQ toggle + Presets
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ApolloColors.GlassTint)
                    .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("10-Band Parametric EQ", fontWeight = FontWeight.SemiBold, color = ApolloColors.TextPrimary)
                        Text("Saved automatically per output device", fontSize = 12.sp, color = ApolloColors.TextSecondary)
                    }
                    Switch(
                        checked = eq.enabled,
                        onCheckedChange = { onUpdateEq(eq.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = ApolloColors.SolarGold)
                    )
                }

                com.apollo.music.ui.components.EqResponseCurveCanvas(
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
                                selectedContainerColor = ApolloColors.SolarGold,
                                selectedLabelColor = Color.Black
                            )
                        )
                    }
                }

                // Preamp
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Preamp", color = ApolloColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(end = 12.dp))
                    Slider(
                        value = eq.preampDb,
                        onValueChange = { onUpdateEq(eq.copy(preampDb = it)) },
                        valueRange = -12f..12f,
                        enabled = eq.enabled,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(activeTrackColor = ApolloColors.SolarGold, thumbColor = ApolloColors.SolarGold)
                    )
                    Text("${eq.preampDb.roundToInt()} dB", color = ApolloColors.TextPrimary, fontSize = 12.sp)
                }

                // 10 Bands
                EqProfile.BAND_FREQUENCIES_HZ.forEachIndexed { idx, hz ->
                    val label = if (hz >= 1000f) "${(hz / 1000f).roundToInt()}kHz" else "${hz.roundToInt()}Hz"
                    val gain = eq.bandGainsDb.getOrElse(idx) { 0f }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = ApolloColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
                        Slider(
                            value = gain,
                            onValueChange = { v ->
                                val updated = eq.bandGainsDb.toMutableList()
                                updated[idx] = v
                                onUpdateEq(eq.copy(bandGainsDb = updated))
                            },
                            valueRange = -12f..12f,
                            enabled = eq.enabled,
                            modifier = Modifier.weight(1f).height(26.dp),
                            colors = SliderDefaults.colors(activeTrackColor = ApolloColors.SolarGold, thumbColor = Color.White)
                        )
                        Text("${gain.roundToInt()} dB", color = ApolloColors.TextPrimary, fontSize = 11.sp)
                    }
                }
            }
        }

        // Crossfade & Protection Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ApolloColors.GlassTint)
                    .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Transitions & Dynamics", fontWeight = FontWeight.SemiBold, color = ApolloColors.TextPrimary)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Dual-Deck Equal-Power Crossfade (${cf.durationMs / 1000}s)", fontSize = 13.sp, color = ApolloColors.TextSecondary)
                    Switch(
                        checked = cf.enabled,
                        onCheckedChange = { onUpdateCrossfade(cf.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = ApolloColors.SolarGold)
                    )
                }
                Slider(
                    value = (cf.durationMs / 1000f),
                    onValueChange = { sec -> onUpdateCrossfade(cf.copy(durationMs = sec.roundToInt() * 1000L)) },
                    valueRange = 0f..12f,
                    enabled = cf.enabled,
                    colors = SliderDefaults.colors(activeTrackColor = ApolloColors.SolarGold, thumbColor = ApolloColors.SolarGold)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Peak Limiter (Anti-Clipping)", fontSize = 13.sp, color = ApolloColors.TextSecondary)
                    Switch(
                        checked = eq.limiterEnabled,
                        onCheckedChange = { onUpdateEq(eq.copy(limiterEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = ApolloColors.SolarGold)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ReplayGain Loudness Normalization", fontSize = 13.sp, color = ApolloColors.TextSecondary)
                    Switch(
                        checked = eq.replayGainEnabled,
                        onCheckedChange = { onUpdateEq(eq.copy(replayGainEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = ApolloColors.SolarGold)
                    )
                }
            }
        }

        // Poweramp-style AutoEQ Bank & Community Share / Import Card
        item {
            var importInput by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
            var statusMessage by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }

            val currentShareCode = androidx.compose.runtime.remember(eq) {
                val preset = com.apollo.music.core.dsp.ShareableEqPreset(
                    name = "${eq.deviceName} EQ",
                    targetDevice = eq.deviceName,
                    preampDb = eq.preampDb,
                    limiterEnabled = eq.limiterEnabled,
                    bands = EqProfile.BAND_FREQUENCIES_HZ.mapIndexed { idx, hz ->
                        com.apollo.music.core.dsp.ParametricBand(
                            freqHz = hz,
                            gainDb = eq.bandGainsDb.getOrElse(idx) { 0f }
                        )
                    }
                )
                com.apollo.music.core.dsp.EqPresetCodec.encodeShareCode(preset)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ApolloColors.GlassTint)
                    .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("AutoEQ & Community Sharing", fontWeight = FontWeight.SemiBold, color = ApolloColors.TextPrimary)
                Text(
                    "Pick a headphone AutoEQ curve, share your Apollo EQ code, or paste Poweramp JSON / Squiglink AutoEQ text.",
                    fontSize = 12.sp,
                    color = ApolloColors.TextSecondary
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(com.apollo.music.core.dsp.EqPresetCodec.AUTO_EQ_BANK) { autoPreset ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val mapped = EqProfile.BAND_FREQUENCIES_HZ.map { hz ->
                                    autoPreset.bands.minByOrNull { kotlin.math.abs(it.freqHz - hz) }?.gainDb ?: 0f
                                }
                                onUpdateEq(eq.copy(enabled = true, preampDb = autoPreset.preampDb, bandGainsDb = mapped))
                                statusMessage = "Applied AutoEQ: ${autoPreset.name}"
                            },
                            label = { Text(autoPreset.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ApolloColors.SurfaceElevated,
                                labelColor = ApolloColors.TextPrimary
                            )
                        )
                    }
                }

                Text(
                    text = "Share Code: ${currentShareCode.take(56)}...",
                    fontSize = 11.sp,
                    color = ApolloColors.SolarGold
                )

                androidx.compose.material3.OutlinedTextField(
                    value = importInput,
                    onValueChange = { importInput = it },
                    placeholder = { Text("Paste apollo://eq/..., Poweramp JSON, or AutoEQ text") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                androidx.compose.material3.Button(
                    onClick = {
                        val imported = com.apollo.music.core.dsp.EqPresetCodec.importAny(importInput)
                        if (imported != null) {
                            val mapped = EqProfile.BAND_FREQUENCIES_HZ.map { hz ->
                                imported.bands.minByOrNull { kotlin.math.abs(it.freqHz - hz) }?.gainDb ?: 0f
                            }
                            onUpdateEq(eq.copy(enabled = true, preampDb = imported.preampDb, bandGainsDb = mapped))
                            statusMessage = "Imported \"${imported.name}\" (${imported.bands.size} bands)"
                            importInput = ""
                        } else {
                            statusMessage = "Could not parse EQ preset — check format"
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
