package com.apollo.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.data.analytics.ListeningDnaReport
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.LocalApolloTokens

@Composable
fun ListeningStatsModal(
    report: ListeningDnaReport,
    onDismiss: () -> Unit
) {
    val tokens = LocalApolloTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF121218),
        title = {
            Text("Apollo Listening DNA", fontWeight = FontWeight.ExtraBold, color = tokens.textPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("MINUTES", "${report.totalMinutes}", tokens.accent, Modifier.weight(1f))
                    StatBox("HI-RES %", "${report.losslessPercentage}%", ApolloColors.LosslessMint, Modifier.weight(1f))
                    StatBox("CODEC", report.dominantFormat, Color(0xFF38BDF8), Modifier.weight(1f))
                }
                Text(
                    text = "TOP ARTISTS",
                    fontSize = 10.sp,
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textSecondary
                )
                if (report.topArtists.isEmpty()) {
                    Text("Play a few tracks to unlock your Listening DNA.", fontSize = 12.sp, color = tokens.textSecondary)
                } else {
                    report.topArtists.forEachIndexed { idx, (artist, plays) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${idx + 1}. $artist", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                            Text("$plays plays", fontSize = 12.sp, color = tokens.accent)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = tokens.accent)
            }
        }
    )
}

@Composable
private fun StatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(label, fontSize = 9.sp, letterSpacing = 1.2.sp, color = Color.White.copy(alpha = 0.6f))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}
