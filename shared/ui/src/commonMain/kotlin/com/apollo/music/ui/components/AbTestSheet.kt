package com.apollo.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.dsp.AbSlot
import com.apollo.music.core.dsp.AbTrialState
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.LocalApolloTokens

@Composable
fun AbTestModal(
    state: AbTrialState,
    onSwitchSlot: (AbSlot) -> Unit,
    onVote: (AbSlot) -> Unit,
    onNextTrial: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalApolloTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF121218),
        title = {
            Text(
                text = "Blind A/B Audiophile Test",
                fontWeight = FontWeight.ExtraBold,
                color = tokens.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (!state.revealed) {
                        "Listen to A and B (randomized). Vote for the cleaner, better-balanced sound before revealing."
                    } else {
                        "Revealed! You preferred: ${state.lastChosenName}"
                    },
                    fontSize = 12.sp,
                    color = if (state.revealed) ApolloColors.LosslessMint else tokens.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(AbSlot.A to "Profile A", AbSlot.B to "Profile B").forEach { (slot, label) ->
                        val active = state.activeSlot == slot
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) tokens.accent else tokens.surface)
                                .border(1.dp, if (active) tokens.accent else tokens.border, RoundedCornerShape(14.dp))
                                .clickable { onSwitchSlot(slot) }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.Black else tokens.textPrimary
                            )
                        }
                    }
                }

                if (!state.revealed) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onVote(AbSlot.A) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = ApolloColors.LosslessMint, contentColor = Color.Black)
                        ) {
                            Text("Prefer A", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onVote(AbSlot.B) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = ApolloColors.LosslessMint, contentColor = Color.Black)
                        ) {
                            Text("Prefer B", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(
                        text = "Trials: ${state.totalTrials} · Preferred Custom DSP: ${state.preferredXCount}/${state.totalTrials}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.accent
                    )
                    OutlinedButton(onClick = onNextTrial, modifier = Modifier.fillMaxWidth()) {
                        Text("Run Another Blind Trial")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = tokens.accent)
            }
        }
    )
}
