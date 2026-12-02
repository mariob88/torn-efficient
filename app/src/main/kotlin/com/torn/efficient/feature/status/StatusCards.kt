package com.torn.efficient.feature.status

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.JobInfo
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.components.SectionHeader
import com.torn.efficient.ui.theme.BankColor
import com.torn.efficient.ui.theme.FactionColor
import com.torn.efficient.ui.theme.JobColor
import com.torn.efficient.ui.theme.TimerColor
import com.torn.efficient.ui.theme.TravelColor
import kotlinx.coroutines.launch

/**
 * The sliding secondary-status boxes: Travel, Cooldowns, Faction, City bank and
 * the job. A snap fling gives the carousel its Jetcaster feel; the arrow
 * controls keep it usable with a mouse, where Android does not drag-scroll.
 */
@Composable
fun SecondaryCards(
    status: UserStatus,
    nowMs: Long,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Column(modifier) {
        SectionHeader(
            title = "At a glance",
            modifier = Modifier.padding(horizontal = 16.dp),
            trailing = {
                Row {
                    IconButton(
                        onClick = {
                            scope.launch {
                                listState.animateScrollToItem(
                                    (listState.firstVisibleItemIndex - 1).coerceAtLeast(0),
                                )
                            }
                        },
                        enabled = listState.canScrollBackward,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous card",
                        )
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                val lastIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                listState.animateScrollToItem(
                                    (listState.firstVisibleItemIndex + 1).coerceAtMost(lastIndex),
                                )
                            }
                        },
                        enabled = listState.canScrollForward,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next card",
                        )
                    }
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            flingBehavior = rememberSnapFlingBehavior(listState),
        ) {
            item { TravelCard(status, nowMs) }
            item { CooldownsCard(status, nowMs) }
            item { FactionCard(status, nowMs) }
            item { BankCard(status, nowMs) }
            item { JobCard(status.job) }
        }
    }
}

@Composable
private fun JobCard(job: JobInfo?) {
    StatusCard(title = "Job", icon = Icons.Filled.Build, tint = JobColor) {
        if (job?.name == null) {
            Text("No job", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Join a job to start earning work stats.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@StatusCard
        }
        Text(job.name, style = MaterialTheme.typography.headlineSmall)
        Text(
            job.position ?: "—",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        InfoLine("Job points", job.points?.let { Formatting.number(it) } ?: "—")
        val stats = job.workStats
        if (stats != null) {
            InfoLine("Endurance", Formatting.number(stats.endurance))
            InfoLine("Intelligence", Formatting.number(stats.intelligence))
            InfoLine("Manual labor", Formatting.number(stats.manualLabor))
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            Spacer(Modifier.height(8.dp))
            InfoLine(
                label = "Total",
                value = Formatting.number(stats.total),
                valueColor = JobColor,
                bold = true,
            )
        }
    }
}

@Composable
private fun TravelCard(status: UserStatus, nowMs: Long) {
    val travel = status.travel
    val arrival = travel?.arrived
    val travelling = arrival != null && arrival * 1000L > nowMs

    StatusCard(title = "Travel", icon = Icons.AutoMirrored.Filled.Send, tint = TravelColor) {
        if (!travelling) {
            Text("In Torn", style = MaterialTheme.typography.headlineSmall)
            Text(
                status.status?.takeIf { it.isNotBlank() } ?: "No active flight",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            travel?.destination?.let {
                Spacer(Modifier.height(14.dp))
                InfoLine("Last destination", it)
            }
            return@StatusCard
        }

        val destination = travel?.destination ?: "Unknown"
        val origin = if (destination.equals("Torn", ignoreCase = true)) "Abroad" else "Torn"
        Text("$origin → $destination", style = MaterialTheme.typography.headlineSmall)
        val leftMs = arrival * 1000L - nowMs
        Text(
            when {
                leftMs <= 0 -> "Landed"
                leftMs < 5 * 60_000L -> "Almost landed"
                else -> "In flight"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TravelColor,
        )
        Spacer(Modifier.height(14.dp))
        InfoLine("Time left", Formatting.duration(leftMs / 1000L))
        InfoLine("Arrives", Formatting.dateTime(arrival, nowMs))
    }
}

@Composable
private fun CooldownsCard(status: UserStatus, nowMs: Long) {
    val rows = buildList {
        status.cooldowns?.drugUntil?.takeIf { it * 1000L > nowMs }?.let {
            add(TimerRow("Drug", "Cooldown", it))
        }
        status.education?.let { education ->
            val until = education.until?.takeIf { it * 1000L > nowMs } ?: return@let
            val name = education.courseName ?: education.courseId?.let { "Course #$it" } ?: "In progress"
            add(TimerRow("Education", name, until))
        }
        status.organizedCrime?.let { crime ->
            val until = crime.readyAt?.takeIf { it * 1000L > nowMs }
                ?: crime.expiresAt?.takeIf { it * 1000L > nowMs }
                ?: return@let
            add(TimerRow("Organized crime", "${crime.name} · ${crime.status}", until))
        }
    }

    StatusCard(title = "Cooldowns", icon = Icons.Filled.DateRange, tint = TimerColor) {
        if (rows.isEmpty()) {
            Text("Nothing running", style = MaterialTheme.typography.headlineSmall)
            Text(
                "All cooldowns are clear.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@StatusCard
        }
        rows.forEachIndexed { index, row ->
            if (index > 0) Spacer(Modifier.height(12.dp))
            TimerLine(row, nowMs)
        }
    }
}

@Composable
private fun FactionCard(status: UserStatus, nowMs: Long) {
    StatusCard(title = "Faction", icon = Icons.Filled.Person, tint = FactionColor) {
        val faction = status.faction
        if (faction == null) {
            Text("No faction", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Join a faction to see war timers.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@StatusCard
        }

        Text(faction.name, style = MaterialTheme.typography.headlineSmall)
        Text(
            listOfNotNull(faction.tag, faction.position).joinToString(" · ").ifBlank { "Member" },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val war = status.war
        if (war == null) {
            Spacer(Modifier.height(14.dp))
            InfoLine("Ranked war", "None scheduled")
            return@StatusCard
        }

        Spacer(Modifier.height(14.dp))
        Text(
            "Ranked war" + (war.mode?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = FactionColor,
        )
        InfoLine("Opponent", war.opponentName ?: "—")
        val start = war.start
        when {
            war.end != null -> InfoLine("Status", "Finished")
            start != null && start * 1000L > nowMs -> {
                InfoLine("Starts in", Formatting.countdownFrom(start, nowMs) ?: "soon")
                InfoLine("Start", Formatting.dateTime(start, nowMs))
            }
            else -> {
                InfoLine(
                    "Score",
                    "${Formatting.number(war.ourScore)} – ${Formatting.number(war.theirScore)}",
                )
                war.target?.let { InfoLine("Target", Formatting.number(it)) }
            }
        }
    }
}

@Composable
private fun BankCard(status: UserStatus, nowMs: Long) {
    StatusCard(title = "City bank", icon = Icons.Filled.Lock, tint = BankColor) {
        val bank = status.bank
        if (bank == null) {
            Text("No investment", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Invest in the city bank to earn interest.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@StatusCard
        }

        Text(Formatting.money(bank.amount), style = MaterialTheme.typography.headlineSmall)
        Text(
            "Invested",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        InfoLine("Profit", Formatting.money(bank.profit), valueColor = BankColor)
        bank.interestRate?.let { InfoLine("Interest", "$it%") }
        bank.until?.let { until ->
            InfoLine("Matures in", Formatting.countdownFrom(until, nowMs) ?: "now")
            InfoLine("Matures at", Formatting.dateTime(until, nowMs))
        }
    }
}

// --- shared card scaffolding ----------------------------------------------

@Composable
private fun StatusCard(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier
            .width(300.dp)
            .heightIn(min = 268.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
        ),
    ) {
        Column(Modifier.fillMaxSize().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tint.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = tint)
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun InfoLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

private data class TimerRow(
    val title: String,
    val subtitle: String?,
    val until: Long,
)

@Composable
private fun TimerLine(row: TimerRow, nowMs: Long) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MaterialTheme.typography.bodyMedium)
            row.subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                Formatting.countdownFrom(row.until, nowMs) ?: "now",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = TimerColor,
            )
            Text(
                "→ ${Formatting.dateTime(row.until, nowMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
