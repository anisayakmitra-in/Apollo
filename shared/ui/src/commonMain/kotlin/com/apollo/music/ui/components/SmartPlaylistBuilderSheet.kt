package com.apollo.music.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.data.mix.SmartPlaylistRule
import com.apollo.music.ui.theme.LocalApolloTokens

@Composable
fun SmartPlaylistBuilderModal(
    onCreateRule: (SmartPlaylistRule) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalApolloTokens.current
    var name by remember { mutableStateOf("Hi-Res Favorites") }
    var artistFilter by remember { mutableStateOf("") }
    var losslessOnly by remember { mutableStateOf(true) }
    var likedOnly by remember { mutableStateOf(false) }
    var unplayedOnly by remember { mutableStateOf(false) }
    var minRateHz by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF121218),
        title = {
            Text("Smart Rule Playlist", fontWeight = FontWeight.ExtraBold, color = tokens.textPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = artistFilter,
                    onValueChange = { artistFilter = it },
                    label = { Text("Artist contains (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                RuleCheck("Lossless Only (FLAC / WAV / ALAC)", losslessOnly) { losslessOnly = it }
                RuleCheck("96 kHz+ Master Sample Rate", minRateHz >= 96000) { minRateHz = if (it) 96000 else 0 }
                RuleCheck("Liked Tracks Only", likedOnly) { likedOnly = it }
                RuleCheck("Unplayed Discovery Only", unplayedOnly) { unplayedOnly = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreateRule(
                        SmartPlaylistRule(
                            name = name.ifBlank { "Smart Rule Mix" },
                            losslessOnly = losslessOnly,
                            minSampleRateHz = minRateHz,
                            likedOnly = likedOnly,
                            artistContains = artistFilter,
                            unplayedOnly = unplayedOnly
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = Color.Black)
            ) {
                Text("Create Mix", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
private fun RuleCheck(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onToggle)
        Text(label, fontSize = 12.sp, color = Color.White)
    }
}
