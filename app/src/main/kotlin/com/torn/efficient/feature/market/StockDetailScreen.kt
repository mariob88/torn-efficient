package com.torn.efficient.feature.market

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.torn.efficient.core.model.AlertDirection
import com.torn.efficient.core.model.PortfolioPosition
import com.torn.efficient.core.model.PriceAlert
import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockRange
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.browser.LocalGameLinks
import com.torn.efficient.ui.components.EmptyState
import com.torn.efficient.ui.components.KeyValueRow
import com.torn.efficient.ui.components.SectionCard
import com.torn.efficient.ui.theme.gainColor
import com.torn.efficient.ui.theme.lossColor
import java.util.Locale

/** What the alert bottom sheet is editing (new alert or an existing one). */
data class AlertEditor(
    val stock: Stock,
    val alert: PriceAlert? = null,
)

/** Opens the system notification settings for this app. */
fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        // App notification settings screens only exist on Android 8+; older
        // devices land on the app details page instead.
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        )
    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    runCatching { context.startActivity(intent) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockDetailScreen(
    stockId: Int,
    state: MarketUiState,
    onBack: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onSelectRange: (StockRange) -> Unit,
    onRetry: () -> Unit,
    onAddAlert: (Stock) -> Unit,
    onEditAlert: (Stock, PriceAlert) -> Unit,
    onToggleAlert: (Long, Boolean) -> Unit,
    onDeleteAlert: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val links = LocalGameLinks.current

    val stock = state.stockById(stockId) ?: state.detail?.stock
    val detail = state.detail?.takeIf { state.detailStockId == stockId }
    val range = state.detailRange

    if (stock == null) {
        Box(
            modifier = modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (state.detailError != null) {
                EmptyState(
                    icon = Icons.Filled.Notifications,
                    title = "Couldn't load stock",
                    text = state.detailError,
                    action = { Button(onClick = onRetry) { Text("Retry") } },
                )
            } else {
                CircularProgressIndicator()
            }
        }
        return
    }

    val watched = stock.id in state.watchlist
    val alerts = state.alerts.filter { it.stockId == stockId }
    val position = state.portfolio.positions.firstOrNull { it.stockId == stockId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp),
    ) {
        // Top action row
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to market")
            }
            Spacer(Modifier.weight(1f))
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
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(onClick = { onAddAlert(stock) }) {
                Icon(Icons.Filled.Notifications, contentDescription = "Add price alert")
            }
        }

        // Instrument header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StockLogo(stock = stock, size = 56.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stock.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stock.acronym,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        val displayedPrice = detail?.stock?.price ?: stock.price
        val performance = detail?.performance(range)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = MarketFormatting.price(displayedPrice),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (performance != null) {
                    Text(
                        text = "${MarketFormatting.signedPrice(performance.change)} since " +
                            MarketFormatting.rangeLabel(range),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (performance != null) {
                ChangeChip(changePercent = performance.changePercentage)
            }
        }

        // Range pills: 1H 1D 1W 1M 1Y ALL (default 1W = StockRange.WEEK)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StockRange.entries.forEach { item ->
                FilterChip(
                    selected = item == range,
                    onClick = { onSelectRange(item) },
                    label = { Text(MarketFormatting.rangeLabel(item)) },
                )
            }
        }

        // Chart card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(Modifier.padding(12.dp)) {
                if (state.detailError != null && detail != null) {
                    ErrorBanner(
                        message = state.detailError,
                        onRetry = onRetry,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                when {
                    detail != null -> {
                        StockPriceChart(
                            history = detail.history,
                            range = range,
                        )
                        val perf = detail.performance(range)
                        if (perf != null) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                PerfStat("Start", MarketFormatting.price(perf.start))
                                PerfStat("End", MarketFormatting.price(perf.end))
                                PerfStat("High", MarketFormatting.price(perf.high))
                                PerfStat("Low", MarketFormatting.price(perf.low))
                            }
                        }
                    }
                    state.detailError != null -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = state.detailError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Button(onClick = onRetry) { Text("Retry") }
                        }
                    }
                    else -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(220.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }

        // Position card (only when held)
        if (position != null) {
            PositionCard(position = position)
        }

        // Bonus / dividend card
        if (stock.bonus.isMeaningful) {
            BonusCard(
                stock = stock,
                position = position,
            )
        }

        // Market stats
        SectionCard(
            title = "Market stats",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            KeyValueRow("Market cap", MarketFormatting.compactMoney(stock.marketCap), Modifier.fillMaxWidth())
            KeyValueRow("Total shares", MarketFormatting.shares(stock.shares), Modifier.fillMaxWidth())
            KeyValueRow("Investors", MarketFormatting.compactCount(stock.investors.toLong()), Modifier.fillMaxWidth())
        }

        // Price alerts for this stock
        SectionCard(
            title = "Price alerts",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            if (alerts.isEmpty()) {
                Text(
                    text = "Local alerts check on refresh and every 15 minutes in the background.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                alerts.forEach { alert ->
                    AlertRow(
                        alert = alert,
                        stock = stock,
                        onToggle = { enabled -> onToggleAlert(alert.id, enabled) },
                        onEdit = { onEditAlert(stock, alert) },
                        onDelete = { onDeleteAlert(alert.id) },
                    )
                }
            }
            OutlinedButton(
                onClick = { onAddAlert(stock) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Add price alert")
            }
        }

        Button(
            onClick = { links.open(GameTarget.StockMarket) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text("Open in Torn")
        }
    }
}

@Composable
private fun PerfStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
        )
    }
}

@Composable
private fun PositionCard(position: PortfolioPosition) {
    val ret = position.estimatedReturn
    val retPercent = position.estimatedReturnPercent
    val returnColor = when {
        ret != null && ret > 0.0 -> gainColor()
        ret != null && ret < 0.0 -> lossColor()
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    SectionCard(
        title = "Your position",
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        KeyValueRow("Shares", MarketFormatting.shares(position.shares), Modifier.fillMaxWidth())
        KeyValueRow(
            "Est. avg cost",
            position.averageCost?.let { MarketFormatting.price(it) } ?: "Unavailable",
            Modifier.fillMaxWidth(),
        )
        KeyValueRow("Market value", MarketFormatting.price(position.marketValue), Modifier.fillMaxWidth())
        if (ret != null && retPercent != null) {
            KeyValueRow(
                "Est. return",
                "${MarketFormatting.signedPrice(ret)} (${MarketFormatting.signedPercent(retPercent)})",
                Modifier.fillMaxWidth(),
            )
            Text(
                text = "Estimated from purchase transactions; sells and realized P/L are not available.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        KeyValueRow(
            "Portfolio share",
            String.format(Locale.US, "%.1f%%", position.allocationPercent),
            Modifier.fillMaxWidth(),
        )
        val bonus = position.bonus
        if (bonus != null) {
            if (bonus.available) {
                Text(
                    text = "Bonus available",
                    style = MaterialTheme.typography.bodyMedium,
                    color = gainColor(),
                )
            } else if (bonus.frequency > 0) {
                Text(
                    text = "Bonus progress ${bonus.progress}/${bonus.frequency}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = {
                        (bonus.progress.toFloat() / bonus.frequency.toFloat()).coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (bonus.progress > 0) {
                Text(
                    text = "Bonus progress ${bonus.progress}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (returnColor == MaterialTheme.colorScheme.onSurfaceVariant && ret != null) {
            // Keep returnColor referenced in a neutral case for clarity; the
            // key/value row above already carries the signed text.
        }
    }
}

@Composable
private fun BonusCard(stock: Stock, position: PortfolioPosition?) {
    val bonus = stock.bonus
    SectionCard(
        title = "Shareholder bonus",
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        if (!bonus.description.isNullOrBlank()) {
            Text(
                text = bonus.description,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        KeyValueRow("Type", if (bonus.passive) "Passive" else "Active", Modifier.fillMaxWidth())
        if (bonus.requirement > 0L) {
            KeyValueRow("Requirement", "${MarketFormatting.shares(bonus.requirement)} shares", Modifier.fillMaxWidth())
            val unlockCost = bonus.requirement.toDouble() * stock.price
            KeyValueRow("Est. unlock cost", MarketFormatting.compactMoney(unlockCost), Modifier.fillMaxWidth())
        }
        if (bonus.frequency > 0) {
            KeyValueRow("Frequency", "Every ${bonus.frequency} days", Modifier.fillMaxWidth())
        }
        val userBonus = position?.bonus
        if (userBonus != null) {
            if (userBonus.available) {
                Text(
                    text = "Available",
                    style = MaterialTheme.typography.bodyMedium,
                    color = gainColor(),
                )
            } else if (userBonus.frequency > 0) {
                Text(
                    text = "Progress ${userBonus.progress}/${userBonus.frequency}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = {
                        (userBonus.progress.toFloat() / userBonus.frequency.toFloat())
                            .coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (userBonus.progress > 0) {
                Text(
                    text = "Progress ${userBonus.progress}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Alert create/edit bottom sheet with direction, threshold and delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertEditorSheet(
    editor: AlertEditor,
    notificationsEnabled: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (AlertDirection, Double) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var direction by remember(editor) {
        mutableStateOf(editor.alert?.direction ?: AlertDirection.ABOVE)
    }
    var thresholdText by remember(editor) {
        mutableStateOf(
            String.format(Locale.US, "%.2f", editor.alert?.threshold ?: editor.stock.price),
        )
    }
    val parsed = thresholdText.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (editor.alert == null) "New price alert" else "Edit price alert",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "${editor.stock.name} (${editor.stock.acronym}) · now " +
                    MarketFormatting.price(editor.stock.price),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AlertDirection.entries.forEach { option ->
                    FilterChip(
                        selected = direction == option,
                        onClick = { direction = option },
                        label = { Text(option.label) },
                    )
                }
            }
            OutlinedTextField(
                value = thresholdText,
                onValueChange = { thresholdText = it },
                label = { Text("Threshold ($)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            if (!notificationsEnabled) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Notifications are off for this app. Alerts are still saved, but " +
                                "you won't be notified until notifications are enabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onRequestPermission) {
                                Text("Ask permission")
                            }
                            TextButton(onClick = onOpenSettings) {
                                Text("Open settings")
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onDelete != null) {
                    OutlinedButton(onClick = onDelete) { Text("Delete") }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    enabled = parsed != null,
                    onClick = { if (parsed != null) onSave(direction, parsed) },
                ) {
                    Text("Save")
                }
            }
        }
    }
}

/** Inline error / stale-cache banner with a retry action. */
@Composable
fun ErrorBanner(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Retry")
                }
            }
        }
    }
}
