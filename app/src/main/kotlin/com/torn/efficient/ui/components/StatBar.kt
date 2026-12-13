package com.torn.efficient.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 *
 * [onDoubleTap], when set, fires on a double tap anywhere on the bar (used to
 * arm a phone timer for the fill moment); a single tap is ignored.
 *
 * [onClick], when set, makes the whole bar a link to the in-app browser and
 * adds a chevron at the end of the label row (plan §4.7). It coexists with
 * [onDoubleTap] — they are on separate pointer inputs so neither blocks the other.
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
    onClick: (() -> Unit)? = null,
    onClickLabel: String = "",
    onDoubleTap: (() -> Unit)? = null,
) {
    val ratio = if (max <= 0) 0f else (value.toFloat() / max).coerceIn(0f, 1f)
    val full = max > 0 && value >= max

    // pointerInput(Unit) captures the lambda on first composition, so read the
    // latest handler through a remembered state to survive recompositions.
    val onDoubleTapState = rememberUpdatedState(onDoubleTap)
    val onClickState = rememberUpdatedState(onClick)
    val barModifier = modifier.fillMaxWidth().let { base ->
        var m = base
        if (onClick != null || onDoubleTap != null) {
            m = m
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .background(Color.Transparent)
                .clip(RoundedCornerShape(12.dp))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onClickState.value?.invoke() },
                        onDoubleTap = { onDoubleTapState.value?.invoke() },
                    )
                }
        }
        m
    }

    Column(modifier = barModifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            if (onClick != null) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.60f),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "${Formatting.number(value)} / ${Formatting.number(max)}",
                style = MaterialTheme.typography.titleMedium,
                color = if (full) color else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        WaveBar(ratio = ratio, color = color, animate = !full, fillAt = fillAt)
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
                        "→ ${Formatting.dateTime(fillAt, nowMs)}",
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
private fun WaveBar(ratio: Float, color: Color, animate: Boolean, fillAt: Long?) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)

    // Regen is linear, so grow the fill at a constant rate over the whole
    // time-to-full instead of easing a 650 ms jump at each regen tick. The
    // animation only restarts when the snapshot (fillAt / ratio) changes.
    val fill = remember { Animatable(ratio) }
    LaunchedEffect(fillAt, ratio) {
        val remainingMs = fillAt
            ?.let { (it * 1000L - System.currentTimeMillis()).coerceAtLeast(0L) }
            ?: 0L
        if (fillAt != null && ratio < 1f && remainingMs > 0L) {
            // A refresh can lower the value (e.g. energy spent): drop at once,
            // never display more than the server says.
            if (fill.value > ratio + 0.001f) fill.snapTo(ratio)
            fill.animateTo(1f, tween(durationMillis = remainingMs.toInt(), easing = LinearEasing))
        } else {
            fill.snapTo(ratio)
        }
    }

    // Conditional group: when the bar is full the transition leaves composition,
    // which stops the frame loop entirely. The phase is read inside the draw
    // scope so the wave invalidates drawing only, not composition, every frame.
    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "wave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1700, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavePhase",
        )
    } else {
        null
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(RoundedCornerShape(percent = 50)),
    ) {
        val animatedRatio = if (fillAt != null) fill.value else ratio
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
            val phaseValue = phase?.value ?: 0f
            clipRect(right = fillWidth) {
                val amplitude = size.height * 0.16f
                val midY = size.height * 0.52f
                val wavelength = size.width * 0.55f
                val path = Path()
                // Sample at fixed x positions and move the phase inside the
                // sine: shifting the whole path by one wavelength at the loop
                // boundary would land on a different 3 px grid and shimmer.
                var x = 0f
                path.moveTo(x, midY + amplitude * sin(phaseValue * 2.0 * PI).toFloat())
                while (x <= fillWidth) {
                    x += 3f
                    path.lineTo(
                        x,
                        midY + amplitude * sin((x / wavelength + phaseValue) * 2.0 * PI).toFloat(),
                    )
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
