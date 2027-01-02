package com.apollo.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apollo.music.core.dsp.AudioTelemetrySnapshot
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.LocalApolloTokens
import kotlin.math.roundToInt

@Composable
fun SpectrumMeterCard(
    telemetry: AudioTelemetrySnapshot,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = LocalApolloTokens.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(tokens.surface)
            .border(1.dp, tokens.border, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "64-BAND FFT & TRUE-PEAK",
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.Bold,
                color = tokens.accent
            )
            Text(
                text = if (isPlaying) {
                    "LUFS ${telemetry.approxLufs.roundToInt()} · Φ ${(telemetry.correlation * 100).roundToInt()}%"
                } else {
                    "IDLE"
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textSecondary
            )
        }

        Canvas(modifier = Modifier.fillMaxWidth().height(56.dp)) {
            val bands = telemetry.bands64
            if (bands.isEmpty()) return@Canvas
            val barCount = bands.size
            val gap = 2.dp.toPx()
            val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1f)
            val brush = Brush.verticalGradient(
                listOf(ApolloColors.SolarGold, Color(0xFF4CD964).copy(alpha = 0.85f))
            )
            for (i in 0 until barCount) {
                val mag = bands[i].coerceIn(0.04f, 1f)
                val h = size.height * mag
                val x = i * (barW + gap)
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "L ${telemetry.peakDbLeft.roundToInt()} dBFS",
                fontSize = 10.sp,
                color = if (telemetry.peakDbLeft > -1f) Color(0xFFFF5252) else tokens.textSecondary
            )
            Text(
                text = "R ${telemetry.peakDbRight.roundToInt()} dBFS",
                fontSize = 10.sp,
                color = if (telemetry.peakDbRight > -1f) Color(0xFFFF5252) else tokens.textSecondary
            )
        }
    }
}
