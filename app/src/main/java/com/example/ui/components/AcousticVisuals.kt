package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.AnswerStatus
import java.util.Locale

@Composable
fun LiveVoiceWaveform(
    amplitudes: List<Float>,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val infiniteTransition = rememberInfiniteTransition(label = "voice_wave_idle")
    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_breath"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        val count = amplitudes.size.coerceAtLeast(1)
        val gap = size.width * 0.022f
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
        val centerY = size.height / 2f
        val brush = Brush.horizontalGradient(
            colors = listOf(primaryColor, secondaryColor, primaryColor)
        )

        amplitudes.forEachIndexed { index, rawLevel ->
            val centerBias = 1f - kotlin.math.abs((index.toFloat() / (count - 1).coerceAtLeast(1)) - 0.5f) * 0.7f
            val animatedLevel = (rawLevel + idleBreath * 0.08f * centerBias).coerceIn(0.12f, 1f)
            val barHeight = (size.height * animatedLevel * centerBias).coerceAtLeast(barWidth)
            val left = index * (barWidth + gap)
            val top = centerY - barHeight / 2f

            drawRoundRect(
                brush = brush,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun SpeedMeterBadge(
    elapsedMs: Long,
    status: AnswerStatus,
    modifier: Modifier = Modifier
) {
    val seconds = elapsedMs / 1000f
    val isUnderTarget = elapsedMs <= 3_000L
    val isLive = status is AnswerStatus.Thinking || status is AnswerStatus.Streaming

    val accentColor = when {
        status is AnswerStatus.Error -> MaterialTheme.colorScheme.error
        isUnderTarget -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }
    val containerColor = when {
        status is AnswerStatus.Error -> MaterialTheme.colorScheme.errorContainer
        isUnderTarget -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }

    val formattedTime = String.format(Locale.US, "%.1fs", seconds)
    val progressFraction = (elapsedMs / 3000f).coerceIn(0f, 1f)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor.copy(alpha = 0.85f))
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (isLive) {
            Box(
                modifier = Modifier.size(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = accentColor.copy(alpha = 0.25f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progressFraction,
                        useCenter = false,
                        style = stroke
                    )
                }
            }
        } else {
            Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
        }

        Text(
            text = formattedTime,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor
        )
    }
}

@Composable
fun ThinkingProgressTrack(
    elapsedMs: Long,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val infiniteTransition = rememberInfiniteTransition(label = "shimmer_track")
    val sweep by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )
    val fillFraction = (elapsedMs / 3000f).coerceIn(0.06f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
    ) {
        drawRoundRect(
            color = trackColor,
            size = size,
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
        val activeWidth = size.width * fillFraction
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(primary, if (elapsedMs <= 3000L) primary else secondary)
            ),
            size = Size(activeWidth, size.height),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
        val glintX = size.width * sweep
        drawRoundRect(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = Offset((glintX - 24f).coerceAtLeast(0f), 0f),
            size = Size(48f.coerceAtMost(size.width), size.height),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
    }
}
