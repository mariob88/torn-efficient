package com.torn.efficient.feature.market

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.StockHistoryPoint
import com.torn.efficient.core.model.StockRange
import kotlin.math.abs

/**
 * Custom Compose Canvas area chart for closing prices (Torn has no OHLC, so no
 * candlesticks). Draws a line + subtle gradient fill, high/low labels and a
 * drag/tap crosshair with price + timestamp tooltip. No chart dependency.
 */
@Composable
fun StockPriceChart(
    history: List<StockHistoryPoint>,
    range: StockRange,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var selectedIndex by remember(history, range) { mutableIntStateOf(-1) }
    LaunchedEffect(history, range) { selectedIndex = -1 }

    val density = LocalDensity.current
    val verticalPaddingPx = with(density) { 14.dp.toPx() }
    val touchSlopPx = with(density) { 8.dp.toPx() }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val geometry = remember(history, canvasSize, verticalPaddingPx) {
        StockChartGeometry.compute(
            history = history,
            width = canvasSize.width.toFloat(),
            height = canvasSize.height.toFloat(),
            verticalPadding = verticalPaddingPx,
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp),
    ) {
        val semanticRange = MarketFormatting.rangeLabel(range)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .semantics {
                    contentDescription = if (geometry != null) {
                        "Price chart over $semanticRange, high " +
                            "${MarketFormatting.price(geometry.maxPrice)}, low " +
                            "${MarketFormatting.price(geometry.minPrice)}"
                    } else {
                        "Price chart over $semanticRange"
                    }
                }
                .pointerInput(geometry, touchSlopPx) {
                    val chart = geometry ?: return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val origin = down.position
                        // Direction-aware gesture: a horizontal drag scrubs the
                        // chart, a vertical drag is left unconsumed so the
                        // detail screen's verticalScroll takes over instead.
                        var scrubbing = false
                        var vertical = false
                        var moved = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dx = abs(change.position.x - origin.x)
                            val dy = abs(change.position.y - origin.y)
                            if (!scrubbing && !vertical && dx + dy > touchSlopPx) {
                                if (dx > dy) scrubbing = true else vertical = true
                            }
                            if (scrubbing) {
                                moved = true
                                selectedIndex = StockChartGeometry.nearestIndex(chart, change.position.x)
                                change.consume()
                            } else if (vertical) {
                                moved = true
                            }
                        }
                        if (!moved) {
                            // Plain tap: jump the scrubber to the tapped point.
                            selectedIndex = StockChartGeometry.nearestIndex(chart, origin.x)
                        }
                    }
                },
        ) {
            val chart = geometry ?: return@Canvas
            val points = chart.points
            val line = lineColor
            val strokeWidth = 2.dp.toPx()

            if (points.size >= 2) {
                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        lineTo(points[i].x, points[i].y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(points.last().x, size.height)
                    lineTo(points.first().x, size.height)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(line.copy(alpha = 0.28f), line.copy(alpha = 0f)),
                        startY = 0f,
                        endY = size.height,
                    ),
                )
                drawPath(
                    path = linePath,
                    color = line,
                    style = Stroke(
                        width = strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            } else {
                val p = points.first()
                drawCircle(color = line, radius = 5.dp.toPx(), center = Offset(p.x, p.y))
            }

            val selected = selectedIndex.takeIf { it in points.indices }?.let { points[it] }
            if (selected != null) {
                drawLine(
                    color = line.copy(alpha = 0.45f),
                    start = Offset(selected.x, 0f),
                    end = Offset(selected.x, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
                drawCircle(
                    color = line,
                    radius = 5.dp.toPx(),
                    center = Offset(selected.x, selected.y),
                )
                drawCircle(
                    color = surfaceColor,
                    radius = 2.dp.toPx(),
                    center = Offset(selected.x, selected.y),
                )
            }
        }

        if (geometry == null) {
            Text(
                text = if (history.isEmpty()) "No chart data for this range" else "Loading chart…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            // High / low labels overlaid on the chart edges.
            Text(
                text = "H ${MarketFormatting.price(geometry.maxPrice)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 4.dp, top = 2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
            Text(
                text = "L ${MarketFormatting.price(geometry.minPrice)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 4.dp, bottom = 2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )

            val selected = geometry.points.getOrNull(selectedIndex)
            if (selected != null) {
                Text(
                    text = "${MarketFormatting.price(selected.price)} · " +
                        MarketFormatting.chartTimestamp(selected.timestamp, range),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}
