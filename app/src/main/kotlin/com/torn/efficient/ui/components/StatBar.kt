package com.torn.efficient.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.torn.efficient.ui.Formatting
import kotlin.math.PI
import kotlin.math.sin

/**
 * A large labelled meter (energy / nerve / health / happy).
 *
 * While the bar is still filling, a sine "wave" drifts through the filled part;
 * the animation group only exists in that state, so a full bar costs zero
 * frames. [fillAt] (epoch seconds) adds a local countdown and its wall-clock
 * conversion, both computed without any API call.
 */
@Composable
fun StatBar(
    label: String,
    value: Int,
    max: Int,
    color: Color,
    modifier: Modifier = Modifier,
    fillAt: Long? = null,
    nowMs: Long = 0L,
) {
    val ratio = if (max <= 0) 0f else (value.toFloat() / max).coerceIn(0f, 1f)
    val full = max > 0 && value >= max

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text(
                "${Formatting.number(value)} / ${Formatting.number(max)}",
                style = MaterialTheme.typography.titleMedium,
                color = if (full) color else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        WaveBar(ratio = ratio, color = color, animate = !full)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            when {
                full -> Text(
                    "Full",
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                )

                fillAt != null -> {
                    Text(
                        "Fills in ${Formatting.countdownFrom(fillAt, nowMs) ?: "moments"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "→ ${Formatting.clock(fillAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                    )
                }

                else -> Text(
                    "No passive regen",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WaveBar(ratio: Float, color: Color, animate: Boolean) {
    val animatedRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(durationMillis = 650),
        label = "barFill",
    )
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)

    // Conditional group: when the bar is full the transition leaves composition,
    // which stops the frame loop entirely.
    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "wave")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1700, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavePhase",
        )
        value
    } else {
        0f
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(RoundedCornerShape(percent = 50)),
    ) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(color = track, cornerRadius = radius)

        val fillWidth = size.width * animatedRatio
        if (fillWidth <= 0f) return@Canvas

        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(color.copy(alpha = 0.55f), color),
                endX = size.width,
            ),
            size = Size(fillWidth, size.height),
            cornerRadius = radius,
        )

        if (animate) {
            clipRect(right = fillWidth) {
                val amplitude = size.height * 0.16f
                val midY = size.height * 0.52f
                val wavelength = size.width * 0.55f
                val path = Path()
                var x = -wavelength + phase * wavelength
                path.moveTo(x, midY)
                while (x <= fillWidth + wavelength) {
                    path.lineTo(x, midY + amplitude * sin((x / wavelength) * 2.0 * PI).toFloat())
                    x += 3f
                }
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.28f),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
    }
}
