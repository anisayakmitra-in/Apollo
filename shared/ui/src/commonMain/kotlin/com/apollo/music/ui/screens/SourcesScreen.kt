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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.apollo.music.data.source.RemoteSourceType
import com.apollo.music.data.source.SavedSourceConfig
import com.apollo.music.ui.theme.ApolloColors
import kotlin.math.roundToInt

/**
 * BitChord-inspired Sources screen:
 * - Numbered priority waterfall (tried in order; lossless replaces lossy)
 * - Quick add for HTTP Addons, WebDAV, SMB2/3 NAS, Subsonic, and opt-in JioSaavn
 * - Track length tolerance slider (1s-15s, default 5s)
 */
@Composable
fun SourcesScreen(
    sources: List<SavedSourceConfig>,
    trackLengthToleranceSec: Int,
    onAddSource: (SavedSourceConfig) -> Unit,
    onToggleSource: (SavedSourceConfig, Boolean) -> Unit,
    onRemoveSource: (SavedSourceConfig) -> Unit,
    onMoveSource: (Int, Int) -> Unit,
    onToleranceChange: (Int) -> Unit,
    onRescan: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 140.dp)
) {
    var showAddForm by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf(RemoteSourceType.HTTP_ADDON) }
    var nameInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var userInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                text = "Sources",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = ApolloColors.TextPrimary
            )
        }

        // SOURCES, TRIED IN THIS ORDER
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SOURCES, TRIED IN THIS ORDER",
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Bold,
                    color = ApolloColors.TextSecondary
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ApolloColors.SurfaceDark)
                        .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(18.dp))
                ) {
                    if (sources.isEmpty()) {
                        Text(
                            text = "Local Storage & YouTube Music active. Add lossless addons, Subsonic, WebDAV, or SMB shares below.",
                            fontSize = 12.sp,
                            color = ApolloColors.TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        sources.forEachIndexed { idx, src ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = ApolloColors.TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(src.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(
                                        text = "${src.type.displayName} · ${src.baseUrl.ifBlank { "Built-in" }}",
                                        color = ApolloColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                                if (idx > 0) {
                                    IconButton(onClick = { onMoveSource(idx, idx - 1) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", tint = ApolloColors.TextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (idx < sources.lastIndex) {
                                    IconButton(onClick = { onMoveSource(idx, idx + 1) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", tint = ApolloColors.TextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Switch(
                                    checked = src.enabled,
                                    onCheckedChange = { onToggleSource(src, it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = ApolloColors.LosslessMint)
                                )
                                IconButton(onClick = { onRemoveSource(src) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = ApolloColors.TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAddForm = !showAddForm }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
                        Column {
                            Text("Add an addon or source", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("Point Apollo at an HTTP addon, Subsonic, WebDAV, SMB NAS, or JioSaavn", color = ApolloColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }

                Text(
                    text = "If a source does not have a track or cannot be reached, Apollo tries the next one. Higher-priority lossless sources automatically upgrade lossy streams.",
                    fontSize = 12.sp,
                    color = ApolloColors.TextSecondary
                )
            }
        }

        // Expandable Add Source Form
        if (showAddForm) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ApolloColors.SurfaceDark)
                        .border(1.dp, ApolloColors.SolarGold.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Connect Source", fontWeight = FontWeight.Bold, color = Color.White)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RemoteSourceType.entries) { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { selectedType = type },
                                label = { Text(type.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ApolloColors.SolarGold,
                                    selectedLabelColor = Color.Black
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (selectedType != RemoteSourceType.JIOSAAVN && selectedType != RemoteSourceType.YOUTUBE_MUSIC) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = {
                                Text(
                                    when (selectedType) {
                                        RemoteSourceType.SMB -> "smb://192.168.1.10/Music"
                                        RemoteSourceType.WEBDAV -> "https://cloud.example.com/dav/Music/"
                                        RemoteSourceType.SUBSONIC -> "https://navidrome.example.com"
                                        else -> "https://addon.example.com/tracks.json"
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = userInput,
                            onValueChange = { userInput = it },
                            label = { Text("Username (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = passInput,
                            onValueChange = { passInput = it },
                            label = { Text("Password / Token (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = {
                            val cleanName = nameInput.trim().ifBlank { selectedType.displayName }
                            onAddSource(
                                SavedSourceConfig(
                                    id = "src_${System.currentTimeMillis()}",
                                    name = cleanName,
                                    type = selectedType,
                                    baseUrl = urlInput.trim(),
                                    username = userInput.trim(),
                                    password = passInput.trim(),
                                    enabled = true,
                                    priorityOrder = sources.size
                                )
                            )
                            nameInput = ""
                            urlInput = ""
                            userInput = ""
                            passInput = ""
                            showAddForm = false
                            onRescan()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save & Scan Source")
                    }
                }
            }
        }

        // WEBDAV & SMB Quick Connect Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CLOUD & NAS SHARES", fontSize = 11.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold, color = ApolloColors.TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ApolloColors.SurfaceDark)
                        .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(16.dp))
                        .clickable {
                            selectedType = RemoteSourceType.WEBDAV
                            showAddForm = true
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Color.White)
                    Column {
                        Text("WebDAV", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Connect Nextcloud or any WebDAV music directory", color = ApolloColors.TextSecondary, fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ApolloColors.SurfaceDark)
                        .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(16.dp))
                        .clickable {
                            selectedType = RemoteSourceType.SMB
                            showAddForm = true
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Dns, contentDescription = null, tint = Color.White)
                    Column {
                        Text("SMB2 / SMB3", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Connect a NAS or Windows shared music folder", color = ApolloColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        // SOURCE MATCHING — Track Length Tolerance
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SOURCE MATCHING", fontSize = 11.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold, color = ApolloColors.TextSecondary)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ApolloColors.SurfaceDark)
                        .border(1.dp, ApolloColors.GlassBorder, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Track length tolerance", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("$trackLengthToleranceSec s", color = ApolloColors.SolarGold, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Maximum duration difference allowed for a lossless replacement stream",
                        fontSize = 12.sp,
                        color = ApolloColors.TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Slider(
                        value = trackLengthToleranceSec.toFloat(),
                        onValueChange = { onToleranceChange(it.roundToInt().coerceIn(1, 15)) },
                        valueRange = 1f..15f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        )
                    )
                }
            }
        }
    }
}
