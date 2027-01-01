package com.apollo.music.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.apollo.music.ui.theme.ApolloColors

/**
 * Tactile spring-physics press animation (Apple Music / BitChord feel).
 */
fun Modifier.springClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    onClick: () -> Unit
): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        )
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled, onClick) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onPress = {
                    pressed = true
                    val released = tryAwaitRelease()
                    pressed = false
                    if (released) onClick()
                }
            )
        }
}

/**
 * Live animated 3-bar audio equalizer indicator for the currently playing track.
 */
@Composable
fun AudioWaveformBars(
    isPlaying: Boolean,
    color: Color = ApolloColors.SolarGold,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition()
    val b1 by transition.animateFloat(
        initialValue = 0.25f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse)
    )
    val b2 by transition.animateFloat(
        initialValue = 0.95f, targetValue = 0.22f,
        animationSpec = infiniteRepeatable(tween(560, easing = FastOutSlowInEasing), RepeatMode.Reverse)
    )
    val b3 by transition.animateFloat(
        initialValue = 0.35f, targetValue = 0.88f,
        animationSpec = infiniteRepeatable(tween(370, easing = FastOutSlowInEasing), RepeatMode.Reverse)
    )

    val heights = if (isPlaying) listOf(b1, b2, b3) else listOf(0.25f, 0.35f, 0.25f)

    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * frac).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

/**
 * Apple Music / BitChord sleek pill scrubber that expands slightly while dragging.
 */
@Composable
fun SleekPillScrubber(
    progress: Float,
    onSeekFraction: (Float) -> Unit,
    accentColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    val barHeight by animateFloatAsState(
        targetValue = if (dragging) 9f else 5f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekFraction(f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekFraction(f)
                    }
                )
            }
    ) {
        val hPx = barHeight.dp.toPx()
        val y = (size.height - hPx) / 2f
        val radius = CornerRadius(hPx / 2f, hPx / 2f)

        drawRoundRect(
            color = Color.White.copy(alpha = 0.22f),
            topLeft = Offset(0f, y),
            size = Size(size.width, hPx),
            cornerRadius = radius
        )
        val fillW = (size.width * progress.coerceIn(0f, 1f)).coerceAtLeast(hPx)
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(0f, y),
            size = Size(fillW, hPx),
            cornerRadius = radius
        )
    }
}

/**
 * Poweramp / FabFilter Pro-Q inspired smooth Bezier 10-band EQ frequency response curve.
 */
@Composable
fun EqResponseCurveCanvas(
    bandGainsDb: List<Float>,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val lineColor = if (enabled) ApolloColors.SolarGold else ApolloColors.TextSecondary.copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x5508080C))
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Subtle grid lines (+6dB, 0dB, -6dB)
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            drawLine(
                color = Color.White.copy(alpha = if (frac == 0.5f) 0.18f else 0.07f),
                start = Offset(0f, h * frac),
                end = Offset(w, h * frac),
                strokeWidth = 1.dp.toPx()
            )
        }

        if (bandGainsDb.isEmpty()) return@Canvas
        val padX = 16.dp.toPx()
        val stepX = (w - padX * 2f) / (bandGainsDb.size - 1).coerceAtLeast(1)
        val points = bandGainsDb.mapIndexed { i, db ->
            val x = padX + i * stepX
            val norm = (db.coerceIn(-12f, 12f) / 12f)
            val y = midY - norm * (h * 0.38f)
            Offset(x, y)
        }

        val curvePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(points.last().x, midY)
            lineTo(points.first().x, midY)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.32f), Color.Transparent)
            )
        )
        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        points.forEach { pt ->
            drawCircle(color = Color.Black, radius = 5.dp.toPx(), center = pt)
            drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = pt)
        }
    }
}
