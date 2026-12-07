package com.torn.efficient.feature.status

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.torn.efficient.core.model.JobInfo
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.components.SectionHeader
import com.torn.efficient.ui.theme.BankColor
import com.torn.efficient.ui.theme.FactionColor
import com.torn.efficient.ui.theme.JobColor
import com.torn.efficient.ui.theme.TimerColor
import com.torn.efficient.ui.theme.TravelColor
import kotlin.math.abs
import kotlinx.coroutines.launch

private val GlanceCardWidth = 300.dp
private val GlanceCardShape = RoundedCornerShape(24.dp)

/** Distance between two card centres: slightly less than the card width, so
 *  neighbouring cards tuck behind the current one instead of sitting apart. */
private val GlanceCardStep = 272.dp

/** How far the tucked-away edge of a neighbour card fades into the card in
 *  front of it, so cards never cut off with a hard line. */
private val GlanceEdgeFade = 64.dp

private const val GlanceCardCount = 5

/**
 * The secondary-status boxes: Travel, Cooldowns, Faction, City bank and the
 * job. They are stacked as an overlapping deck: the current card sits in front,
 * its neighbours peek out from both sides, dimmed and slightly scaled down.
 * Dragging (or the arrow controls) slides the deck while the cards fade
 * between foreground and background.
 */
@Composable
fun SecondaryCards(
    status: UserStatus,
    nowMs: Long,
    onFactionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var targetPage by remember { mutableIntStateOf(page) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var animating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val stepPx = with(LocalDensity.current) { GlanceCardStep.toPx() }
    val edgeFadePx = with(LocalDensity.current) { GlanceEdgeFade.toPx() }
    val lastPage = GlanceCardCount - 1

    suspend fun settleOn(target: Int) {
        if (animating) return
        targetPage = target
        animating = true
        animate(
            initialValue = dragOffset,
            targetValue = (page - targetPage) * stepPx,
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        ) { value, _ -> dragOffset = value }
        dragOffset = 0f
        page = targetPage
        animating = false
    }

    val dragState = rememberDraggableState { delta ->
        if (!animating) {
            val pastStart = page == 0 && delta > 0f
            val pastEnd = page == lastPage && delta < 0f
            val next = dragOffset + if (pastStart || pastEnd) delta * 0.3f else delta
            dragOffset = next.coerceIn(-stepPx, stepPx)
        }
    }

    Column(modifier) {
        SectionHeader(
            title = "At a glance",
            modifier = Modifier.padding(horizontal = 16.dp),
            trailing = {
                Row {
                    IconButton(
                        onClick = { scope.launch { settleOn(page - 1) } },
                        enabled = !animating && page > 0,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous card",
                        )
                    }
                    IconButton(
                        onClick = { scope.launch { settleOn(page + 1) } },
                        enabled = !animating && page < lastPage,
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStopped = { velocity ->
                        val projected = dragOffset + velocity * 0.12f
                        val target = when {
                            projected <= -stepPx * 0.35f -> (page + 1).coerceAtMost(lastPage)
                            projected >= stepPx * 0.35f -> (page - 1).coerceAtLeast(0)
                            else -> page
                        }
                        settleOn(target)
                    },
                ),
        ) {
            // The page that will end up in front: the animation target while
            // settling, or the neighbour in the drag direction while a finger
            // is down (the target is only decided on release).
            val leadPage = if (targetPage != page) {
                targetPage
            } else {
                when {
                    dragOffset < 0f -> (page + 1).coerceAtMost(lastPage)
                    dragOffset > 0f -> (page - 1).coerceAtLeast(0)
                    else -> page
                }
            }
            // Compose the neighbours of both the current and the leading page:
            // `page` only advances after the slide finishes, and the drag target
            // is unknown until release, so the card that should slide in next to
            // the leading one must already exist while the deck is moving.
            val firstIndex = (minOf(page, targetPage, leadPage) - 1).coerceAtLeast(0)
            val lastIndex = (maxOf(page, targetPage, leadPage) + 1).coerceAtMost(lastPage)
            for (index in firstIndex..lastIndex) {
                val distance = index - page
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .zIndex(
                            when {
                                index == page -> 2f
                                index == leadPage -> 1f
                                else -> 0f
                            },
                        )
                        .graphicsLayer {
                            val offsetX = distance * stepPx + dragOffset
                            val fraction = (abs(offsetX) / stepPx).coerceIn(0f, 1f)
                            translationX = offsetX
                            val scale = 1f - 0.06f * fraction
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - 0.5f * fraction
                            compositingStrategy = if (distance == 0) {
                                CompositingStrategy.Auto
                            } else {
                                CompositingStrategy.Offscreen
                            }
                        }
                        .drawWithContent {
                            drawContent()
                            if (distance != 0) {
                                val offsetX = distance * stepPx + dragOffset
                                val fraction = (abs(offsetX) / stepPx).coerceIn(0f, 1f)
                                val fade = edgeFadePx * fraction
                                if (fade > 0.5f) {
                                    val stop = (fade / size.width).coerceIn(0f, 1f)
                                    val brush = if (distance > 0) {
                                        Brush.horizontalGradient(
                                            0f to Color.Transparent,
                                            stop to Color.Black,
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            1f - stop to Color.Black,
                                            1f to Color.Transparent,
                                        )
                                    }
                                    drawRect(brush = brush, blendMode = BlendMode.DstIn)
                                }
                            }
                        },
                ) {
                    GlanceCard(index, status, nowMs, onFactionClick)
                }
            }
        }
    }
}

@Composable
private fun GlanceCard(
    index: Int,
    status: UserStatus,
    nowMs: Long,
    onFactionClick: () -> Unit,
) {
    when (index) {
        0 -> TravelCard(status, nowMs)
        1 -> CooldownsCard(status, nowMs)
        2 -> FactionCard(status, nowMs, onFactionClick)
        3 -> BankCard(status, nowMs)
        else -> JobCard(status.job)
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
private fun FactionCard(status: UserStatus, nowMs: Long, onClick: () -> Unit) {
    val faction = status.faction
    StatusCard(
        title = "Faction",
        icon = Icons.Filled.Person,
        tint = FactionColor,
        onClick = if (faction != null) onClick else null,
        trailing = if (faction != null) {
            {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open faction war window",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
    ) {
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
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardModifier = modifier
        .width(GlanceCardWidth)
        .heightIn(min = 268.dp)
    val colors = CardDefaults.cardColors(
        // Solid equivalent of surfaceVariant at 30% over the background, so
        // the cards behind never show through the card in front.
        containerColor = lerp(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceVariant,
            0.30f,
        ),
    )
    val elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)

    if (onClick != null) {
        // Material3's clickable Card clips the ripple to the card shape, so the
        // press highlight follows the rounded corners instead of a square rect.
        Card(
            onClick = onClick,
            modifier = cardModifier,
            shape = GlanceCardShape,
            colors = colors,
            elevation = elevation,
        ) {
            StatusCardBody(title, icon, tint, trailing, content)
        }
    } else {
        Card(
            modifier = cardModifier,
            shape = GlanceCardShape,
            colors = colors,
            elevation = elevation,
        ) {
            StatusCardBody(title, icon, tint, trailing, content)
        }
    }
}

@Composable
private fun StatusCardBody(
    title: String,
    icon: ImageVector,
    tint: Color,
    trailing: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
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
            if (trailing != null) {
                Spacer(Modifier.weight(1f))
                trailing()
            }
        }
        Spacer(Modifier.height(14.dp))
        content()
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
