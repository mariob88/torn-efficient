package com.torn.efficient.feature.market

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.torn.efficient.core.model.PortfolioPosition
import com.torn.efficient.core.model.PriceAlert
import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockDetail
import com.torn.efficient.core.model.StockHistoryPoint
import com.torn.efficient.core.model.StockRange
import com.torn.efficient.ui.theme.gainColor
import com.torn.efficient.ui.theme.lossColor

/**
 * Stock brand tile: Torn's SVG logo through Coil (with the monogram drawn
 * behind it as the loading/error/offline fallback). The name is rendered next
 * to the tile, so the image is decorative except for its content description.
 */
@Composable
fun StockLogo(
    stock: Stock,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stock.acronym.take(3).uppercase().ifBlank { "?" },
            style = if (size >= 48.dp) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.labelSmall
            },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        val logoUrl = stock.logoUrl
        if (!logoUrl.isNullOrBlank()) {
            val context = LocalPlatformContext.current
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(logoUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "${stock.name} logo",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                contentScale = ContentScale.Fit,
                loading = {},
                error = {},
            )
        }
    }
}

/** Signed percentage chip with arrow + sign (never color alone). */
@Composable
fun ChangeChip(
    changePercent: Double,
    modifier: Modifier = Modifier,
) {
    val positive = changePercent > 0.0
    val negative = changePercent < 0.0
    val color = when {
        positive -> gainColor()
        negative -> lossColor()
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val arrow = when {
        positive -> "▲"
        negative -> "▼"
        else -> "•"
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = "$arrow ${MarketFormatting.signedPercent(changePercent)}",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
        )
    }
}

/** Tiny inline sparkline from cached detail history (list rows never fetch). */
@Composable
fun Sparkline(
    history: List<StockHistoryPoint>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier) {
        val geometry = StockChartGeometry.compute(
            history = history,
            width = size.width,
            height = size.height,
            verticalPadding = 2f,
        ) ?: return@Canvas
        val points = geometry.points
        if (points.size < 2) return@Canvas
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                lineTo(points[i].x, points[i].y)
            }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

private val AllocationPalette = listOf(
    Color(0xFF5C9CE6),
    Color(0xFF4DB6AC),
    Color(0xFFE0A100),
    Color(0xFFAB47BC),
    Color(0xFFEF5350),
    Color(0xFF66BB6A),
    Color(0xFFF06292),
    Color(0xFF8E44AD),
)

/** Stacked allocation bar for the portfolio summary. */
@Composable
fun AllocationBar(
    positions: List<PortfolioPosition>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        positions.forEachIndexed { index, position ->
            val weight = position.allocationPercent.toFloat().coerceAtLeast(0.001f)
            Box(
                modifier = Modifier
                    .weight(weight)
                    .fillMaxHeight()
                    .background(AllocationPalette[index % AllocationPalette.size]),
            )
        }
    }
}

/** Market list row: logo, ticker/name, price/metadata, cached change + sparkline, watch star. */
@Composable
fun StockRow(
    stock: Stock,
    watched: Boolean,
    cachedDetail: StockDetail?,
    hasAlert: Boolean,
    onOpen: () -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cachedPerformance = cachedDetail?.performance(StockRange.WEEK)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StockLogo(stock = stock, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stock.acronym,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hasAlert) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = "Price alert set",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Text(
                text = stock.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Cap ${MarketFormatting.compactMoney(stock.marketCap)} · " +
                    "${MarketFormatting.compactCount(stock.investors.toLong())} investors",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = MarketFormatting.price(stock.price),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (cachedPerformance != null) {
                Spacer(Modifier.height(2.dp))
                ChangeChip(changePercent = cachedPerformance.changePercentage)
            }
            val history = cachedDetail?.history
            if (history != null && history.size >= 2) {
                Spacer(Modifier.height(2.dp))
                Sparkline(
                    history = history,
                    modifier = Modifier
                        .width(64.dp)
                        .height(20.dp),
                    color = when {
                        cachedPerformance != null && cachedPerformance.changePercentage > 0.0 -> gainColor()
                        cachedPerformance != null && cachedPerformance.changePercentage < 0.0 -> lossColor()
                        else -> MaterialTheme.colorScheme.primary
                    },
                )
            }
        }
        IconButton(onClick = onToggleWatchlist) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = if (watched) {
                    "Remove ${stock.acronym} from watchlist"
                } else {
                    "Add ${stock.acronym} to watchlist"
                },
                tint = if (watched) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                },
            )
        }
    }
}

/** Signed return text with arrow + sign; color is never the only cue. */
@Composable
fun ReturnText(
    amount: Double,
    percent: Double?,
    modifier: Modifier = Modifier,
) {
    val positive = amount > 0.0
    val negative = amount < 0.0
    val color = when {
        positive -> gainColor()
        negative -> lossColor()
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val arrow = when {
        positive -> "▲"
        negative -> "▼"
        else -> "•"
    }
    val text = buildString {
        append(arrow).append(' ').append(MarketFormatting.signedPrice(amount))
        if (percent != null) {
            append(" (").append(MarketFormatting.signedPercent(percent)).append(')')
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** One price-alert row used on the Portfolio alerts card and stock detail. */
@Composable
fun AlertRow(
    alert: PriceAlert,
    stock: Stock?,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${stock?.acronym ?: "Stock #${alert.stockId}"} " +
                    "${alert.direction.label.lowercase()} ${MarketFormatting.price(alert.threshold)}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val state = when {
                !alert.enabled -> "Paused"
                alert.conditionMet -> "Condition met"
                alert.lastTriggeredAt != null ->
                    "Last triggered at ${MarketFormatting.price(alert.lastTriggeredPrice ?: alert.threshold)}"
                else -> "Armed"
            }
            Text(
                text = state,
                style = MaterialTheme.typography.labelSmall,
                color = if (alert.conditionMet && alert.enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Switch(checked = alert.enabled, onCheckedChange = onToggle)
        IconButton(onClick = onEdit) {
            Icon(Icons.Filled.Create, contentDescription = "Edit alert")
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete alert")
        }
    }
}

/** The "no data" / empty chart placeholder used by detail range cards. */
@Composable
fun ChartPlaceholder(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Portfolio bonus progress bar/replacement text used on holdings rows. */
@Composable
fun BonusProgressText(
    available: Boolean,
    progress: Int,
    frequency: Int,
    modifier: Modifier = Modifier,
) {
    val text = when {
        available -> "Bonus available"
        frequency > 0 -> "Bonus progress $progress/$frequency"
        progress > 0 -> "Bonus progress $progress"
        else -> null
    }
    if (text != null) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (available) gainColor() else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
    }
}
