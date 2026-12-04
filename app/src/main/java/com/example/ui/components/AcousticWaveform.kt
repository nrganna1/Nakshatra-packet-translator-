package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun AcousticWaveform(
    isListening: Boolean,
    isSpeaking: Boolean,
    rmsDb: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val normalizedLevel = ((rmsDb.coerceIn(0f, 12f)) / 12f)
    val smoothLevel by animateFloatAsState(
        targetValue = when {
            isSpeaking -> 0.72f
            isListening -> 0.25f + (normalizedLevel * 0.75f)
            else -> 0.08f
        },
        animationSpec = tween(durationMillis = 140),
        label = "smoothRms"
    )

    val activeStartColor = when {
        isSpeaking -> MaterialTheme.colorScheme.tertiary
        isListening -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }
    val activeEndColor = when {
        isSpeaking -> MaterialTheme.colorScheme.primary
        isListening -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        val barCount = 28
        val totalWidth = size.width
        val maxHeight = size.height
        val slotWidth = totalWidth / barCount
        val barWidth = (slotWidth * 0.48f).coerceAtLeast(3.dp.toPx())
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        val brush = Brush.horizontalGradient(
            colors = listOf(activeStartColor, activeEndColor, activeStartColor)
        )

        for (i in 0 until barCount) {
            val centerFactor = 1f - kotlin.math.abs((i - (barCount - 1) / 2f) / ((barCount - 1) / 2f))
            val wave = if (isListening || isSpeaking) {
                0.5f + 0.5f * sin(phase + i * 0.45f)
            } else {
                0.3f
            }
            val heightFraction = (0.14f + smoothLevel * wave * (0.45f + 0.55f * centerFactor))
                .coerceIn(0.12f, 1f)
            val barHeight = maxHeight * heightFraction
            val left = i * slotWidth + (slotWidth - barWidth) / 2f
            val top = (maxHeight - barHeight) / 2f

            drawRoundRect(
                brush = brush,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = corner
            )
        }
    }
}
