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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
    backupStatus: String? = null,
    updateResult: UpdateCheckResult,
    customization: com.apollo.music.core.model.PlayerCustomizationConfig = com.apollo.music.core.model.PlayerCustomizationConfig(),
    meshState: com.apollo.music.data.mesh.MeshUiState = com.apollo.music.data.mesh.MeshUiState(),
    onSelectAppearance: (ApolloAppearance) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onUpdateOutputConfig: (AudioOutputConfig) -> Unit,
    onUpdateCustomization: (com.apollo.music.core.model.PlayerCustomizationConfig) -> Unit = {},
    onSelectAppIcon: (com.apollo.music.core.model.ApolloAppIcon) -> Unit = {},
    onSetSurroundRole: (com.apollo.music.core.model.SurroundRole) -> Unit = {},
    onStartMeshHost: () -> Unit = {},
    onJoinMeshHost: (String) -> Unit = {},
    onStopMesh: () -> Unit = {},
    onSetMeshSyncOffset: (Int) -> Unit = {},
    onPassMonarchy: (String) -> Unit = {},
    onOpenSystemAudioSharing: () -> Unit = {},
    onPreviewLockScreen: () -> Unit = {},
    onAddSource: (SavedSourceConfig) -> Unit,
    onToggleSource: (SavedSourceConfig, Boolean) -> Unit,
    onRemoveSource: (SavedSourceConfig) -> Unit,
    onMoveSource: (Int, Int) -> Unit,
    onToleranceChange: (Int) -> Unit,
    onRescan: () -> Unit,
    onConvertTrack: (Track, ConversionFormat, ConversionQuality) -> Unit,
    onExportBackup: () -> Unit = {},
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

        // Theme Mode (Dark / Light / System) + Solar Noir Signature Theme
        if (matches("appearance theme light dark system solar noir")) {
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
                    Text(
                        text = "${appearance.label} · ${appearance.subtitle}",
                        color = tokens.textSecondary,
                        fontSize = 11.sp
                    )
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

        // Player Skins, Lyrics Style, Transitions & App Icon Switcher
        if (matches("player skin vinyl cd cassette lyrics transition icon appearance")) {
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
                        Text("PLAYER SKINS, LYRICS & APP ICON", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = tokens.accent)

                        Text("Player Style", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(com.apollo.music.core.model.PlayerStyle.entries) { style ->
                                FilterChip(
                                    selected = customization.playerStyle == style,
                                    onClick = { onUpdateCustomization(customization.copy(playerStyle = style)) },
                                    label = { Text(style.label) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = tokens.accent, selectedLabelColor = tokens.onAccent)
                                )
                            }
                        }

                        Text("Lyrics Style", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(com.apollo.music.core.model.LyricsStyle.entries) { ls ->
                                FilterChip(
                                    selected = customization.lyricsStyle == ls,
                                    onClick = { onUpdateCustomization(customization.copy(lyricsStyle = ls)) },
                                    label = { Text(ls.label) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = tokens.accent, selectedLabelColor = tokens.onAccent)
                                )
                            }
                        }

                        Text("Music Change Transition", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(com.apollo.music.core.model.TrackTransitionStyle.entries) { ts ->
                                FilterChip(
                                    selected = customization.transitionStyle == ts,
                                    onClick = { onUpdateCustomization(customization.copy(transitionStyle = ts)) },
                                    label = { Text(ts.label) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = tokens.accent, selectedLabelColor = tokens.onAccent)
                                )
                            }
                        }

                        Text("Apollo App Icon (Android Launcher)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(com.apollo.music.core.model.ApolloAppIcon.entries) { ic ->
                                FilterChip(
                                    selected = customization.appIcon == ic,
                                    onClick = { onSelectAppIcon(ic) },
                                    label = { Text(ic.label) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = tokens.accent, selectedLabelColor = tokens.onAccent)
                                )
                            }
                        }
                    }
                }
            }

            // Apollo Mesh Surround (Multi-Phone + Multi-Bluetooth LAN Sync + My QR & Scan QR)
            if (matches("mesh surround bluetooth multi device qr party sync auracast dual audio")) {
                item {
                    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                    var joinInput by remember { mutableStateOf("") }
                    var showMeshQr by remember { mutableStateOf(false) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardRadius))
                            .background(tokens.surface)
                            .border(1.dp, tokens.accent.copy(alpha = 0.35f), RoundedCornerShape(tokens.cardRadius))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("APOLLO MESH SURROUND & MULTI-BLUETOOTH", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                        Text(meshState.statusMessage, fontSize = 12.sp, color = ApolloColors.LosslessMint)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onStartMeshHost()
                                    showMeshQr = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Host + My QR", fontSize = 12.sp)
                            }
                            androidx.compose.material3.OutlinedButton(
                                onClick = {
                                    val clip = clipboard.getText()?.text.orEmpty()
                                    if (clip.isNotBlank()) {
                                        joinInput = clip
                                        onJoinMeshHost(clip)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Scan / Join QR", fontSize = 12.sp)
                            }
                        }

                        if (showMeshQr && meshState.qrUri.isNotBlank()) {
                            com.apollo.music.ui.components.ApolloQrCodeBox(
                                payload = meshState.qrUri,
                                size = 190.dp,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                            Text(
                                text = "Room QR: ${meshState.qrUri} (Each joined phone can drive 1–2 Bluetooth speakers!)",
                                fontSize = 11.sp,
                                color = tokens.textSecondary
                            )
                        }

                        OutlinedTextField(
                            value = joinInput,
                            onValueChange = { joinInput = it },
                            placeholder = { Text("Enter Host IP:7878 or paste apollo://mesh/...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onJoinMeshHost(joinInput) },
                                enabled = joinInput.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Join Room", fontSize = 12.sp)
                            }
                            if (meshState.mode != com.apollo.music.data.mesh.MeshMode.OFF) {
                                androidx.compose.material3.OutlinedButton(
                                    onClick = {
                                        showMeshQr = false
                                        onStopMesh()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Stop Mesh", fontSize = 12.sp)
                                }
                            }
                        }

                        SettingsToggleRow(
                            title = "Monarch Control (Current: ${meshState.monarchName})",
                            subtitle = "When ON, only the Monarch can switch tracks across the Mesh; OFF allows anyone to switch",
                            checked = customization.meshMonarchMode
                        ) {
                            onUpdateCustomization(customization.copy(meshMonarchMode = it))
                        }

                        var monarchTarget by remember { mutableStateOf("") }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = monarchTarget,
                                onValueChange = { monarchTarget = it },
                                placeholder = { Text("Give Monarchy to (name/ID)...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    onPassMonarchy(monarchTarget)
                                    monarchTarget = ""
                                },
                                enabled = monarchTarget.isNotBlank()
                            ) {
                                Text("Pass 👑", fontSize = 11.sp)
                            }
                        }

                        Text("Surround Channel Role (This Device)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(com.apollo.music.core.model.SurroundRole.entries) { role ->
                                FilterChip(
                                    selected = customization.surroundRole == role,
                                    onClick = { onSetSurroundRole(role) },
                                    label = { Text(role.label) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = tokens.accent, selectedLabelColor = tokens.onAccent)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("BT Sync Offset", fontSize = 12.sp, color = tokens.textSecondary, modifier = Modifier.padding(end = 8.dp))
                            androidx.compose.material3.Slider(
                                value = meshState.syncOffsetMs.toFloat(),
                                onValueChange = { onSetMeshSyncOffset(it.toInt()) },
                                valueRange = -300f..300f,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${meshState.syncOffsetMs}ms", fontSize = 11.sp, color = tokens.textPrimary)
                        }

                        SettingsActionRow(
                            title = "System Dual Audio / LE Audio Auracast",
                            subtitle = "Open Android Bluetooth settings to pair multiple speakers or enable Auracast",
                            badge = "BT",
                            onClick = onOpenSystemAudioSharing
                        )
                    }
                }
            }

            // Lock Screen Player, Performance & Player Behavior
            if (matches("lock screen clock flashlight performance volume status bar stats nerds queue history swipe home")) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardRadius))
                            .background(tokens.surface)
                            .border(1.dp, tokens.border, RoundedCornerShape(tokens.cardRadius))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("LOCK SCREEN, PERFORMANCE & BEHAVIOR", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = tokens.accent)

                        SettingsToggleRow("Full-Screen Lock Screen Player", "Shows over lock screen while playing (PIN stays active)", customization.lockScreenPlayerEnabled) {
                            onUpdateCustomization(customization.copy(lockScreenPlayerEnabled = it))
                        }
                        SettingsToggleRow("Large Lock Screen Clock", "Large clock above artwork vs compact clock", customization.lockScreenLargeClock) {
                            onUpdateCustomization(customization.copy(lockScreenLargeClock = it))
                        }
                        SettingsToggleRow("Tall 3:4 Lock Screen Artwork", "Expanded vertical cover frame on lock screen", customization.lockScreenTallArtwork) {
                            onUpdateCustomization(customization.copy(lockScreenTallArtwork = it))
                        }
                        SettingsActionRow(
                            title = "Launch Lock Screen Player Now",
                            subtitle = "Test full-screen lock player with Flashlight & Open Apollo buttons",
                            badge = "Open",
                            onClick = onPreviewLockScreen
                        )
                        SettingsToggleRow("High Performance Mode (120/144Hz)", "Full animations and maximum display refresh rate", customization.highPerformanceMode) {
                            onUpdateCustomization(customization.copy(highPerformanceMode = it))
                        }
                        SettingsToggleRow("Blur Unfocused Lyrics", "Soft depth-of-field blur on inactive lyric lines", customization.blurUnfocusedLyrics) {
                            onUpdateCustomization(customization.copy(blurUnfocusedLyrics = it))
                        }
                        SettingsToggleRow("Show Stats for Nerds", "Live codec, sample rate, bit depth & active deck pill", customization.showStatsForNerds) {
                            onUpdateCustomization(customization.copy(showStatsForNerds = it))
                        }
                        SettingsToggleRow("Hide Volume Bar in Player", "Removes inline volume slider from Now Playing", customization.hideVolumeBar) {
                            onUpdateCustomization(customization.copy(hideVolumeBar = it))
                        }
                        SettingsToggleRow("Keep Screen On in Player", "Prevents display timeout while Now Playing is open", customization.keepScreenOnInPlayer) {
                            onUpdateCustomization(customization.copy(keepScreenOnInPlayer = it))
                        }
                        SettingsToggleRow("Show Queue History", "Display previously played tracks above Now Playing", customization.showQueueHistory) {
                            onUpdateCustomization(customization.copy(showQueueHistory = it))
                        }
                        SettingsToggleRow("Stop Music on Close from Recents", "Stops background playback when swiped from Recents", customization.stopOnSwipeRecents) {
                            onUpdateCustomization(customization.copy(stopOnSwipeRecents = it))
                        }
                    }
                }
            }

            if (matches("library local rescan backup export about version license native jni")) {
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
                        text = "LIBRARY, BACKUP & ABOUT",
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
                        title = "Backup & Restore (JSON)",
                        subtitle = backupStatus ?: "Export preferences, codec settings & remote sources to JSON",
                        badge = "Export",
                        onClick = onExportBackup
                    )
                    SettingsActionRow(
                        title = "Audio Engine Backend",
                        subtitle = com.apollo.music.core.nativeaudio.NativeAudioBridge.capabilitiesSummary(),
                        badge = if (com.apollo.music.core.nativeaudio.NativeAudioBridge.isNativeBackendLoaded) "JNI" else "Float32",
                        onClick = {}
                    )
                    SettingsActionRow(
                        title = "About Apollo",
                        subtitle = "v0.0.15 · Apache License 2.0 · Android · Wear OS · Windows · Linux",
                        badge = "v0.0.15",
                        onClick = {}
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalApolloTokens.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = tokens.textPrimary)
            Text(subtitle, fontSize = 11.sp, color = tokens.textSecondary)
        }
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = tokens.accent)
        )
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
