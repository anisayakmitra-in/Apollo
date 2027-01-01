package com.apollo.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.model.ApolloAppearance
import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.AudioPipelineMode
import com.apollo.music.core.model.PreferredCodec
import com.apollo.music.core.model.TargetSampleRate
import com.apollo.music.core.model.Track
import com.apollo.music.data.converter.ConversionFormat
import com.apollo.music.data.converter.ConversionQuality
import com.apollo.music.data.source.SavedSourceConfig
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.LocalApolloTokens

import com.apollo.music.core.model.ThemeMode
import com.apollo.music.data.updater.UpdateCheckResult

private enum class SettingsSubPage {
    ROOT, SOURCES, CODEC, CONVERTER
}

/**
 * Dedicated searchable Settings hub for Apollo.
 * Houses Appearance (4 UI engines + Light/Dark/System mode), Sources & Priority,
 * Developer Codec & Sample Rate controls, Built-in Ad-Free Audio Converter,
 * Native GitHub Releases Updater, Playback, Local Music, and About Apollo.
 */
@Composable
fun SettingsScreen(
    appearance: ApolloAppearance,
    themeMode: ThemeMode,
    outputConfig: AudioOutputConfig,
    savedSources: List<SavedSourceConfig>,
    toleranceSec: Int,
    currentTrack: Track?,
    conversionStatus: String?,
    updateResult: UpdateCheckResult,
    onSelectAppearance: (ApolloAppearance) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onUpdateOutputConfig: (AudioOutputConfig) -> Unit,
    onAddSource: (SavedSourceConfig) -> Unit,
    onToggleSource: (SavedSourceConfig, Boolean) -> Unit,
    onRemoveSource: (SavedSourceConfig) -> Unit,
    onMoveSource: (Int, Int) -> Unit,
    onToleranceChange: (Int) -> Unit,
    onRescan: () -> Unit,
    onConvertTrack: (Track, ConversionFormat, ConversionQuality) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateUrl: (String) -> Unit,
    onOpenAudioLab: () -> Unit,
    onBack: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    val tokens = LocalApolloTokens.current
    var subPage by remember { mutableStateOf(SettingsSubPage.ROOT) }
    var query by remember { mutableStateOf("") }

    if (subPage == SettingsSubPage.SOURCES) {
        Column(modifier = Modifier.fillMaxSize().background(tokens.background)) {
            SettingsSubHeader("Sources & Priority", onBack = { subPage = SettingsSubPage.ROOT })
            SourcesScreen(
                sources = savedSources,
                trackLengthToleranceSec = toleranceSec,
                onAddSource = onAddSource,
                onToggleSource = onToggleSource,
                onRemoveSource = onRemoveSource,
                onMoveSource = onMoveSource,
                onToleranceChange = onToleranceChange,
                onRescan = onRescan,
                bottomPadding = bottomPadding
            )
        }
        return
    }

    if (subPage == SettingsSubPage.CODEC) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(tokens.background),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = bottomPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { SettingsSubHeader("Developer Codec & Output", onBack = { subPage = SettingsSubPage.ROOT }) }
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
                    Text("Preferred Audio Codec", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PreferredCodec.entries) { codec ->
                            val sel = codec == outputConfig.preferredCodec
                            SettingsChip(
                                label = codec.label,
                                selected = sel,
                                onClick = { onUpdateOutputConfig(outputConfig.copy(preferredCodec = codec)) }
                            )
                        }
                    }

                    Text("Target Sample Rate", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TargetSampleRate.entries) { sr ->
                            val sel = sr == outputConfig.targetSampleRate
                            SettingsChip(
                                label = sr.label,
                                selected = sel,
                                onClick = { onUpdateOutputConfig(outputConfig.copy(targetSampleRate = sr)) }
                            )
                        }
                    }

                    Text("Audio Pipeline Mode", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AudioPipelineMode.entries) { mode ->
                            val sel = mode == outputConfig.pipelineMode
                            SettingsChip(
                                label = mode.label,
                                selected = sel,
                                onClick = { onUpdateOutputConfig(outputConfig.copy(pipelineMode = mode)) }
                            )
                        }
                    }
                }
            }
        }
        return
    }

    if (subPage == SettingsSubPage.CONVERTER) {
        var selectedFormat by remember { mutableStateOf(ConversionFormat.FLAC) }
        var selectedQuality by remember { mutableStateOf(ConversionQuality.LOSSLESS_24) }

        LazyColumn(
            modifier = Modifier.fillMaxSize().background(tokens.background),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = bottomPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { SettingsSubHeader("Convert Audio (Free · 0 Ads)", onBack = { subPage = SettingsSubPage.ROOT }) }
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
                    Text(
                        text = currentTrack?.let { "Active track: ${it.title} (${it.quality.codec})" }
                            ?: "Start playing a local track to convert and play it.",
                        fontSize = 12.sp,
                        color = tokens.textSecondary
                    )
                    Text("Output Format", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ConversionFormat.entries.forEach { fmt ->
                            SettingsChip(
                                label = fmt.label,
                                selected = fmt == selectedFormat,
                                onClick = {
                                    selectedFormat = fmt
                                    selectedQuality = if (fmt.isLossless) ConversionQuality.LOSSLESS_24 else ConversionQuality.KBPS_320
                                }
                            )
                        }
                    }
                    Text("Quality / Bitrate", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                    val quals = if (selectedFormat.isLossless) {
                        listOf(ConversionQuality.LOSSLESS_16, ConversionQuality.LOSSLESS_24)
                    } else {
                        listOf(ConversionQuality.KBPS_128, ConversionQuality.KBPS_192, ConversionQuality.KBPS_320)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quals) { q ->
                            SettingsChip(label = q.label, selected = q == selectedQuality, onClick = { selectedQuality = q })
                        }
                    }
                    Button(
                        onClick = { currentTrack?.let { onConvertTrack(it, selectedFormat, selectedQuality) } },
                        enabled = currentTrack != null,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Convert & Play Now", fontWeight = FontWeight.Bold)
                    }
                    if (!conversionStatus.isNullOrBlank()) {
                        Text(conversionStatus, fontSize = 12.sp, color = ApolloColors.LosslessMint, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        return
    }

    // Root Searchable Settings Screen
    val q = query.trim().lowercase()
    fun matches(keywords: String) = q.isEmpty() || keywords.contains(q)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(tokens.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = bottomPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SettingsSubHeader("Settings", onBack = onBack)
        }

        // Search Settings Bar
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search settings...", color = ApolloColors.TextSecondary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ApolloColors.TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(tokens.cardRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = tokens.surface,
                    unfocusedContainerColor = tokens.surface,
                    focusedBorderColor = tokens.accent,
                    unfocusedBorderColor = tokens.border,
                    focusedTextColor = ApolloColors.TextPrimary,
                    unfocusedTextColor = ApolloColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 4 Appearance Engines + Light / Dark / System Mode
        if (matches("appearance theme light dark system obsidian liquid glass dot matrix material dynamic")) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tokens.cardRadius))
                        .background(tokens.surface)
                        .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("THEME MODE (LIGHT / DARK)", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { tm ->
                            val sel = tm == themeMode
                            Text(
                                text = tm.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (sel) tokens.onAccent else tokens.textPrimary,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) tokens.accent else tokens.surfaceElevated)
                                    .border(1.dp, if (sel) tokens.accent else tokens.border, RoundedCornerShape(12.dp))
                                    .clickable { onSelectThemeMode(tm) }
                                    .padding(vertical = 10.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("APPEARANCE (4 UI ENGINES)", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                    ApolloAppearance.entries.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { mode ->
                                val sel = mode == appearance
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (sel) tokens.accent else tokens.surfaceElevated)
                                        .border(1.dp, if (sel) tokens.accent else tokens.border, RoundedCornerShape(14.dp))
                                        .clickable { onSelectAppearance(mode) }
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = mode.label,
                                        color = if (sel) tokens.onAccent else tokens.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        color = if (sel) tokens.onAccent.copy(alpha = 0.8f) else tokens.textSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Native GitHub Releases Auto-Updater
        if (matches("update updater github release version download install software")) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tokens.cardRadius))
                        .background(tokens.surface)
                        .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("NATIVE SOFTWARE UPDATER", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                            Text(
                                text = "GitHub Releases · Current ${com.apollo.music.data.updater.GitHubReleaseUpdater.CURRENT_VERSION}",
                                color = tokens.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Button(
                            onClick = onCheckForUpdates,
                            enabled = updateResult !is UpdateCheckResult.Checking,
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (updateResult is UpdateCheckResult.Checking) "Checking..." else "Check Now",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    when (updateResult) {
                        is UpdateCheckResult.Idle -> Text(
                            text = "Checks GitHub Releases and installs the matching Android, Wear OS, Windows, or Linux package.",
                            color = tokens.textSecondary,
                            fontSize = 11.sp
                        )
                        is UpdateCheckResult.Checking -> Text(
                            text = "Contacting github.com/anisayakmitra-in/Apollo/releases...",
                            color = tokens.accent,
                            fontSize = 12.sp
                        )
                        is UpdateCheckResult.UpToDate -> Text(
                            text = "You are on the latest release (${updateResult.currentVersion}).",
                            color = ApolloColors.LosslessMint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        is UpdateCheckResult.UpdateAvailable -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "New version available: ${updateResult.latestVersion}",
                                    color = ApolloColors.LosslessMint,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (updateResult.releaseNotes.isNotBlank()) {
                                    Text(
                                        text = updateResult.releaseNotes,
                                        color = tokens.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val targetUrl = updateResult.assetDownloadUrl ?: updateResult.releasePageUrl
                                Button(
                                    onClick = { onOpenUpdateUrl(targetUrl) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ApolloColors.LosslessMint, contentColor = Color.Black),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = updateResult.assetName?.let { "Download & Install ($it)" } ?: "Open Release Page",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        is UpdateCheckResult.Error -> Text(
                            text = "Update check failed: ${updateResult.message}",
                            color = ApolloColors.SolarEmber,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Audio Quality, Sources & Converter Group
        if (matches("audio quality codec sample rate sources priority smb webdav jiosaavn youtube converter eq dsp")) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tokens.cardRadius))
                        .background(tokens.surface)
                        .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        text = "AUDIO QUALITY & SOURCES",
                        fontSize = 10.sp,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accent,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                    SettingsActionRow(
                        title = "Sources & Priority",
                        subtitle = "SMB NAS, WebDAV, Subsonic, JioSaavn, YouTube · ±${toleranceSec}s",
                        badge = "${savedSources.count { it.enabled }} active",
                        onClick = { subPage = SettingsSubPage.SOURCES }
                    )
                    SettingsActionRow(
                        title = "Developer Codec & Output",
                        subtitle = "${outputConfig.preferredCodec.label} · ${outputConfig.targetSampleRate.label}",
                        badge = outputConfig.pipelineMode.label.substringBefore(" "),
                        onClick = { subPage = SettingsSubPage.CODEC }
                    )
                    SettingsActionRow(
                        title = "Audio Lab & 15-Band EQ",
                        subtitle = "Cytomic SVF parametric EQ, AutoEQ presets, Stereo Width & Share Codes",
                        badge = "Studio",
                        onClick = onOpenAudioLab
                    )
                    SettingsActionRow(
                        title = "Convert Audio",
                        subtitle = "Convert MP3, M4A, WAV, FLAC & OPUS locally and play immediately",
                        badge = "Free · 0 Ads",
                        onClick = { subPage = SettingsSubPage.CONVERTER }
                    )
                }
            }
        }

        // Library & About Group
        if (matches("library local music rescan about apollo version license wear os windows linux android")) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tokens.cardRadius))
                        .background(tokens.surface)
                        .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        text = "LIBRARY & ABOUT",
                        fontSize = 10.sp,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accent,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                    SettingsActionRow(
                        title = "Rescan Local & Remote Music",
                        subtitle = "Refresh device MediaStore, Desktop folders, and enabled remote servers",
                        badge = "Scan",
                        onClick = onRescan
                    )
                    SettingsActionRow(
                        title = "About Apollo",
                        subtitle = "v0.0.9 · Apache License 2.0 · Android · Wear OS · Windows · Linux",
                        badge = "v0.0.9",
                        onClick = {}
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSubHeader(title: String, onBack: () -> Unit) {
    val tokens = LocalApolloTokens.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tokens.surface)
                .border(1.dp, tokens.border, CircleShape)
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ApolloColors.TextPrimary)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = ApolloColors.TextPrimary
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit
) {
    val tokens = LocalApolloTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = ApolloColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = ApolloColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = badge,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = tokens.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(tokens.accent.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = ApolloColors.TextSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SettingsChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val tokens = LocalApolloTokens.current
    Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (selected) tokens.onAccent else ApolloColors.TextPrimary,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) tokens.accent else tokens.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    )
}
