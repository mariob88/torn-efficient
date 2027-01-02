package com.torn.efficient.feature.status

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.torn.efficient.core.model.JobInfo
import com.torn.efficient.core.model.TravelInfo
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.timer.TimerService
import androidx.compose.ui.tooling.preview.Preview
import com.torn.efficient.ui.browser.GameLinkHandler
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.theme.TornEfficientTheme
import com.torn.efficient.ui.rememberAnimationsEnabled
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.components.SectionHeader
import com.torn.efficient.ui.theme.BankColor
import com.torn.efficient.ui.theme.FactionColor
import com.torn.efficient.ui.theme.JobColor
import com.torn.efficient.ui.theme.TimerColor
import com.torn.efficient.ui.theme.TravelColor
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.launch

private val GlanceCardWidth = 300.dp
private val GlanceCardMinHeight = 268.dp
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
    links: GameLinkHandler,
    modifier: Modifier = Modifier,
    scheduleTimer: (label: String, atEpochSeconds: Long, channel: String) -> Unit = { _, _, _ -> },
    onOpenWarMenu: () -> Unit = {},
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
                    GlanceCard(index, status, nowMs, active = page == index, links, scheduleTimer, onOpenWarMenu)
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
    active: Boolean,
    links: GameLinkHandler,
    scheduleTimer: (label: String, atEpochSeconds: Long, channel: String) -> Unit,
    onOpenWarMenu: () -> Unit,
) {
    when (index) {
        0 -> TravelCard(status, nowMs, active, links, scheduleTimer)
        1 -> CooldownsCard(status, nowMs, active, links, scheduleTimer)
        2 -> FactionCard(status, nowMs, active, links, onOpenWarMenu)
        3 -> BankCard(status, nowMs, active, links)
        else -> JobCard(status.job, active, links)
    }
}

@Composable
private fun JobCard(job: JobInfo?, active: Boolean, links: GameLinkHandler) {
    StatusCard(
        title = "Job",
        icon = Icons.Filled.Build,
        tint = JobColor,
        backdrop = { JobBriefcaseBackdrop(active = active) },
        onClick = { links.open(GameTarget.Jobs) },
    ) {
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
private fun TravelCard(
    status: UserStatus,
    nowMs: Long,
    active: Boolean,
    links: GameLinkHandler,
    scheduleTimer: (label: String, atEpochSeconds: Long, channel: String) -> Unit,
) {
    val travel = status.travel
    val arrival = travel?.arrived
    val travelling = arrival != null && arrival * 1000L > nowMs

    StatusCard(
        title = "Travel",
        icon = Icons.AutoMirrored.Filled.Send,
        tint = TravelColor,
        backdrop = {
            TravelFlightBackdrop(travelling = travelling, active = active)
        },
        // In Torn the card is the travel agency; abroad it opens the current
        // location's home page, whose shop is shown first.
        onClick = { links.open(travelTarget(status, nowMs)) },
        onDoubleTap = if (travelling) {
            {
                arrival?.let {
                    scheduleTimer(
                        "Landing at ${travel?.destination ?: "Unknown"}",
                        it,
                        TimerService.TRAVEL_CHANNEL,
                    )
                }
            }
        } else {
            null
        },
    ) {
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
        val departed = travel?.departed ?: 0L
        val totalMs = ((arrival - departed) * 1000L).coerceAtLeast(1L)
        val leftMs = (arrival * 1000L - nowMs).coerceAtLeast(0L)
        val progress = ((totalMs - leftMs).toFloat() / totalMs).coerceIn(0f, 1f)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                origin,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TravelColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                destination,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        FlightStatusPill(leftMs)
        Spacer(Modifier.height(14.dp))
        FlightProgress(progress)
        Spacer(Modifier.height(14.dp))
        InfoLine("Time left", Formatting.duration(leftMs / 1000L))
        InfoLine("Arrives", Formatting.dateTime(arrival, nowMs))
    }
}

@Composable
private fun CooldownsCard(
    status: UserStatus,
    nowMs: Long,
    active: Boolean,
    links: GameLinkHandler,
    scheduleTimer: (label: String, atEpochSeconds: Long, channel: String) -> Unit,
) {
    val rows = buildCooldownRows(status, nowMs)
    var expanded by rememberSaveable { mutableStateOf(false) }
    // Collapse when the user swipes away so the deck keeps its compact height
    // and the next visit starts with the first three rows only.
    LaunchedEffect(active) {
        if (!active) expanded = false
    }
    val canExpand = rows.size > CooldownCollapsedRowLimit
    val showAll = active && expanded && canExpand
    val shownRows = visibleCooldownRows(rows, expanded = showAll)
    val scale by animateFloatAsState(
        targetValue = if (showAll) CooldownExpandScale else 1f,
        animationSpec = tween(durationMillis = CooldownExpandMs, easing = FastOutSlowInEasing),
        label = "cooldowns-expand-scale",
    )

    StatusCard(
        title = "Cooldowns",
        icon = Icons.Filled.DateRange,
        tint = TimerColor,
        modifier = Modifier
            .animateContentSize(
                animationSpec = tween(durationMillis = CooldownExpandMs, easing = FastOutSlowInEasing),
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        backdrop = { CooldownsClockBackdrop(active = active) },
        trailing = if (canExpand) {
            {
                ShowMoreChip(
                    expanded = showAll,
                    hiddenCount = rows.size - CooldownCollapsedRowLimit,
                    onClick = { expanded = !showAll },
                )
            }
        } else {
            null
        },
    ) {
        if (rows.isEmpty()) {
            Text("Nothing running", style = MaterialTheme.typography.headlineSmall)
            Text(
                "All cooldowns are clear.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@StatusCard
        }
        shownRows.forEachIndexed { index, row ->
            if (index > 0) Spacer(Modifier.height(12.dp))
            TimerLine(
                row = row,
                nowMs = nowMs,
                links = links,
                onDoubleTap = {
                    scheduleTimer(
                        row.subtitle?.let { "${row.title} · $it" } ?: row.title,
                        row.until,
                        TimerService.STATUS_CHANNEL,
                    )
                },
            )
        }
    }
}

private const val CooldownExpandMs = 220
private const val CooldownExpandScale = 1.03f

@Composable
private fun ShowMoreChip(
    expanded: Boolean,
    hiddenCount: Int,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .background(TimerColor.copy(alpha = 0.16f))
            .clickable(
                role = Role.Button,
                onClickLabel = if (expanded) {
                    "Show fewer cooldowns"
                } else {
                    "Show $hiddenCount more ${if (hiddenCount == 1) "cooldown" else "cooldowns"}"
                },
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            if (expanded) "Show less" else "Show more",
            style = MaterialTheme.typography.labelSmall,
            color = TimerColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Spacer(Modifier.width(2.dp))
        Icon(
            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = TimerColor,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun FactionCard(
    status: UserStatus,
    nowMs: Long,
    active: Boolean,
    links: GameLinkHandler,
    onOpenWarMenu: () -> Unit,
) {
    val faction = status.faction
    // Single tap opens the in-app war window; double tap goes to the faction's
    // page in the browser — the same "My faction" page Torn's sidebar opens
    // (`factions.php?step=your&type=1`, issue #147).
    val factionClick: (() -> Unit)? = if (faction != null) { onOpenWarMenu } else null
    val factionDoubleTap: (() -> Unit)? =
        if (faction != null) { { links.open(GameTarget.Faction) } } else null
    StatusCard(
        title = "Faction",
        icon = Icons.Filled.Person,
        tint = FactionColor,
        backdrop = { FactionFistBackdrop(active = active) },
        backdropFillsCard = true,
        onClick = factionClick,
        onDoubleTap = factionDoubleTap,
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
private fun BankCard(status: UserStatus, nowMs: Long, active: Boolean, links: GameLinkHandler) {
    StatusCard(
        title = "City bank",
        icon = Icons.Filled.Lock,
        tint = BankColor,
        backdrop = { BankGraphBackdrop(active = active) },
        onClick = { links.open(GameTarget.Bank) },
    ) {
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
    backdrop: @Composable BoxScope.() -> Unit = {},
    /** Let the backdrop span the whole card instead of only the text block. */
    backdropFillsCard: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    onDoubleTap: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // pointerInput(Unit) captures the lambda on first composition, so read the
    // latest handler through a remembered state to survive recompositions.
    val onDoubleTapState = rememberUpdatedState(onDoubleTap)
    val onClickState = rememberUpdatedState(onClick)
    val onLongPressState = rememberUpdatedState(onLongPress)
    val cardModifier = modifier
        .width(GlanceCardWidth)
        .heightIn(min = GlanceCardMinHeight)
        .let { base ->
            var m = base
            if (onClick != null || onLongPress != null || onDoubleTap != null) {
                // One pointerInput for all gestures: a second stacked block would
                // sit on top and swallow the taps meant for the other.
                m = m.pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onClickState.value?.invoke() },
                        onLongPress = { onLongPressState.value?.invoke() },
                        onDoubleTap = { onDoubleTapState.value?.invoke() },
                    )
                }
            }
            m
        }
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

    Card(
        modifier = cardModifier,
        shape = GlanceCardShape,
        colors = colors,
        elevation = elevation,
    ) {
        StatusCardBody(
            title, icon, tint, trailing, content, backdrop, backdropFillsCard,
        )
    }
}

@Composable
private fun StatusCardBody(
    title: String,
    icon: ImageVector,
    tint: Color,
    trailing: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
    backdrop: @Composable BoxScope.() -> Unit = {},
    backdropFillsCard: Boolean = false,
) {
    Box(
        Modifier
            .fillMaxSize()
            // The Card only enforces a minimum height, so the content Box would
            // otherwise shrink to the text block and leave the rest of the card
            // without a backdrop.
            .then(
                if (backdropFillsCard) Modifier.heightIn(min = GlanceCardMinHeight) else Modifier,
            ),
    ) {
        // Backdrop layer. matchParentSize makes it fill the Box's final size
        // (driven by the content Column below). A plain fillMaxSize() collapses
        // to 0 height here: the Card only sets a min height, so inside the
        // LazyColumn the incoming max-height constraint is unbounded and
        // fillMaxSize() resolves to 0 for a child with no intrinsic height.
        Box(
            Modifier
                .matchParentSize()
                .clip(GlanceCardShape),
            content = backdrop,
        )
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
}

@Composable
private fun FlightStatusPill(leftMs: Long) {
    val label = when {
        leftMs <= 0L -> "Landed"
        leftMs < 5 * 60_000L -> "Almost landed"
        else -> "In flight"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(TravelColor.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(TravelColor))
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = TravelColor,
            fontWeight = FontWeight.SemiBold,
        )
        if (leftMs > 0L) {
            Text(
                "  ·  ${Formatting.duration(leftMs / 1000L)}",
                style = MaterialTheme.typography.labelMedium,
                color = TravelColor.copy(alpha = 0.75f),
            )
        }
    }
}

@Composable
private fun FlightProgress(progress: Float) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(track),
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(3.dp))
                .background(TravelColor),
        )
    }
}

/** Loop duration of one full flight pass. */
private const val FlightLoopMs = 6_500

@Composable
private fun TravelFlightBackdrop(travelling: Boolean, active: Boolean) {
    val animated = travelling && active && rememberAnimationsEnabled()
    if (animated) AnimatedFlightArc() else StaticFlightArc()
}

@Composable
private fun AnimatedFlightArc() {
    val transition = rememberInfiniteTransition(label = "travel-flight")
    val progress: State<Float> = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = FlightLoopMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "travel-flight-progress",
    )
    FlightCanvas(progress = progress)
}

@Composable
private fun StaticFlightArc() {
    FlightCanvas(progress = null)
}

@Composable
private fun FlightCanvas(progress: State<Float>?) {
    // The arc, plane and dash are built once per size and reused across frames,
    // so the per-frame draw allocates nothing. The holder rebuilds only when the
    // canvas is measured at a new size.
    val geometry = remember { FlightGeometry() }
    Canvas(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp)),
    ) {
        val geo = geometry.getOrBuild(size.width, size.height, this)
        drawPath(
            path = geo.arc,
            color = TravelColor.copy(alpha = 0.12f),
            style = Stroke(1.2.dp.toPx(), pathEffect = geo.dash, cap = StrokeCap.Round),
        )

        // Deferred read: reading the animation value here invalidates only the
        // draw, never composition, so a frame costs a single draw pass.
        val p = progress?.value
        if (p == null) return@Canvas

        val head = p * geo.length
        val tail = (head - 0.32f * geo.length).coerceAtLeast(0f)
        geo.segment.reset()
        geo.measure.getSegment(tail, head, geo.segment, true)
        drawPath(
            path = geo.segment,
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, TravelColor.copy(alpha = 0.55f)),
                start = geo.measure.getPosition(tail),
                end = geo.measure.getPosition(head),
            ),
            style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
        )

        val pos = geo.measure.getPosition(head)
        val tangent = geo.measure.getTangent(head)
        val angle = Math.toDegrees(atan2(tangent.y, tangent.x).toDouble()).toFloat()
        val fadeIn = (p / 0.10f).coerceAtMost(1f)
        val fadeOut = ((1f - p) / 0.22f).coerceAtMost(1f)
        val alpha = min(fadeIn, fadeOut) * 0.95f
        if (alpha > 0.01f) {
            withTransform({
                translate(pos.x, pos.y)
                rotate(angle, pivot = Offset.Zero)
            }) {
                drawPath(geo.plane, color = TravelColor.copy(alpha = alpha))
            }
        }
    }
}

/**
 * Flight arc geometry, built once per size and reused across frames so the
 * per-frame draw allocates nothing. [getOrBuild] rebuilds only when the canvas
 * is measured at a new size, mirroring what `drawWithCache` would do.
 */
private class FlightGeometry {
    private var width = -1f
    private var height = -1f
    lateinit var arc: Path
    lateinit var measure: PathMeasure
    var length = 0f
    lateinit var plane: Path
    lateinit var segment: Path
    lateinit var dash: PathEffect

    fun getOrBuild(w: Float, h: Float, density: Density): FlightGeometry {
        if (width != w || height != h) {
            width = w
            height = h
            arc = buildFlightArc(w, h)
            measure = PathMeasure().apply { setPath(arc, false) }
            length = measure.length
            plane = buildPlanePath(heightPx = with(density) { 13.dp.toPx() })
            segment = Path()
            dash = PathEffect.dashPathEffect(
                floatArrayOf(with(density) { 6.dp.toPx() }, with(density) { 9.dp.toPx() }),
            )
        }
        return this
    }
}

/** Gentle arc: enters just off the left edge low, exits the right edge higher. */
private fun buildFlightArc(w: Float, h: Float): Path = Path().apply {
    moveTo(-0.10f * w, 0.98f * h)
    cubicTo(
        0.30f * w, 0.86f * h,
        0.66f * w, 0.62f * h,
        1.12f * w, 0.46f * h,
    )
}

/** Plane silhouette pointing +x, centred on the origin; tuned for ~13 dp. */
private fun buildPlanePath(heightPx: Float): Path {
    val s = heightPx / 0.90f
    return Path().apply {
        moveTo(0.50f * s, 0f)
        lineTo(0.02f * s, -0.16f * s)
        lineTo(-0.28f * s, -0.45f * s)
        lineTo(-0.40f * s, -0.45f * s)
        lineTo(-0.22f * s, -0.12f * s)
        lineTo(-0.44f * s, -0.10f * s)
        lineTo(-0.50f * s, -0.20f * s)
        lineTo(-0.52f * s, -0.16f * s)
        lineTo(-0.46f * s, 0f)
        lineTo(-0.52f * s, 0.16f * s)
        lineTo(-0.50f * s, 0.20f * s)
        lineTo(-0.44f * s, 0.10f * s)
        lineTo(-0.22f * s, 0.12f * s)
        lineTo(-0.40f * s, 0.45f * s)
        lineTo(-0.28f * s, 0.45f * s)
        lineTo(0.02f * s, 0.16f * s)
        close()
    }
}

// --- cooldowns clock backdrop ----------------------------------------------

/** One full minute-hand rotation per loop: 60 ticks, one per second. */
private const val ClockLoopMs = 60_000

@Composable
private fun CooldownsClockBackdrop(active: Boolean) {
    val animated = active && rememberAnimationsEnabled()
    if (animated) {
        val transition = rememberInfiniteTransition(label = "cooldowns-clock")
        val progress: State<Float> = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = ClockLoopMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "cooldowns-clock-progress",
        )
        ClockCanvas(progress = progress)
    } else {
        ClockCanvas(progress = null)
    }
}

@Composable
private fun ClockCanvas(progress: State<Float>?) {
    // Face, ticks and hands are built once per size and reused across frames,
    // so the per-frame draw allocates nothing.
    val geometry = remember { ClockGeometry() }
    Canvas(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp)),
    ) {
        val geo = geometry.getOrBuild(size.width, size.height, this)

        // Deferred read: reading the animation value here invalidates only the
        // draw, never composition, so a frame costs a single draw pass.
        val p = progress?.value

        // Faint face and tick marks are always drawn, animated or not.
        drawCircle(color = TimerColor.copy(alpha = 0.06f), radius = geo.faceRadius, center = geo.center)
        drawCircle(
            color = TimerColor.copy(alpha = 0.10f),
            radius = geo.faceRadius,
            center = geo.center,
            style = Stroke(geo.faceStrokePx, cap = StrokeCap.Round),
        )
        for (i in 0 until 12) {
            val (dx, dy) = geo.tickDirections[i]
            val major = i % 3 == 0
            drawLine(
                color = TimerColor.copy(alpha = if (major) 0.22f else 0.14f),
                start = Offset(
                    geo.center.x + dx * (geo.faceRadius - geo.tickGapPx),
                    geo.center.y + dy * (geo.faceRadius - geo.tickGapPx),
                ),
                end = Offset(
                    geo.center.x + dx * (geo.faceRadius - geo.tickGapPx - geo.tickLengthPx),
                    geo.center.y + dy * (geo.faceRadius - geo.tickGapPx - geo.tickLengthPx),
                ),
                strokeWidth = geo.tickStrokePx,
                cap = StrokeCap.Round,
            )
        }

        val minuteAngle: Float
        val hourAngle: Float
        val secondAngle: Float
        if (p != null) {
            // One full minute-hand rotation per loop: 60 ticks, one per second.
            minuteAngle = p * 360f
            hourAngle = minuteAngle / 12f
            secondAngle = minuteAngle * 60f
        } else {
            // Fixed "10:09:30" watch position so inactive cards still read as a clock.
            minuteAngle = 57f
            hourAngle = 304.75f
            secondAngle = 180f
        }

        fun handAngleToVector(angleDeg: Float): Pair<Float, Float> {
            // Clockwise from 12 o'clock: 0° up, 90° right, 180° down.
            val rad = Math.toRadians(angleDeg.toDouble())
            return sin(rad).toFloat() to -cos(rad).toFloat()
        }

        // Hour hand.
        val (hdx, hdy) = handAngleToVector(hourAngle)
        drawLine(
            color = TimerColor.copy(alpha = 0.35f),
            start = geo.center,
            end = Offset(
                geo.center.x + hdx * geo.hourLength,
                geo.center.y + hdy * geo.hourLength,
            ),
            strokeWidth = geo.hourStrokePx,
            cap = StrokeCap.Round,
        )

        // Minute hand.
        val (mdx, mdy) = handAngleToVector(minuteAngle)
        drawLine(
            color = TimerColor.copy(alpha = 0.50f),
            start = geo.center,
            end = Offset(
                geo.center.x + mdx * geo.minuteLength,
                geo.center.y + mdy * geo.minuteLength,
            ),
            strokeWidth = geo.minuteStrokePx,
            cap = StrokeCap.Round,
        )

        // Second hand with a counterweight tail.
        val (sdx, sdy) = handAngleToVector(secondAngle)
        drawLine(
            color = TimerColor.copy(alpha = 0.45f),
            start = Offset(
                geo.center.x - sdx * geo.secondTail,
                geo.center.y - sdy * geo.secondTail,
            ),
            end = Offset(
                geo.center.x + sdx * geo.secondLength,
                geo.center.y + sdy * geo.secondLength,
            ),
            strokeWidth = geo.secondStrokePx,
            cap = StrokeCap.Round,
        )

        // Center cap.
        drawCircle(color = TimerColor.copy(alpha = 0.55f), radius = geo.capRadiusPx, center = geo.center)
    }
}

/**
 * Clock geometry, built once per size and reused across frames so the
 * per-frame draw allocates nothing. [getOrBuild] rebuilds only when the canvas
 * is measured at a new size, mirroring what `drawWithCache` would do.
 */
private class ClockGeometry {
    private var width = -1f
    private var height = -1f
    var center: Offset = Offset.Zero
    var faceRadius = 0f
    var faceStrokePx = 0f
    lateinit var tickDirections: Array<Offset>
    var tickGapPx = 0f
    var tickLengthPx = 0f
    var tickStrokePx = 0f
    var hourLength = 0f
    var hourStrokePx = 0f
    var minuteLength = 0f
    var minuteStrokePx = 0f
    var secondLength = 0f
    var secondTail = 0f
    var secondStrokePx = 0f
    var capRadiusPx = 0f

    fun getOrBuild(w: Float, h: Float, density: Density): ClockGeometry {
        if (width != w || height != h) {
            width = w
            height = h
            val d = density
            center = Offset(0.72f * w, 0.62f * h)
            // Radius limited by the two nearest edges (right and bottom) so the
            // face is never clipped, on any card aspect ratio.
            faceRadius = min(0.28f * w, 0.38f * h) - with(d) { 2.dp.toPx() }
            faceStrokePx = with(d) { 1.dp.toPx() }
            tickGapPx = with(d) { 4.dp.toPx() }
            tickLengthPx = with(d) { 6.dp.toPx() }
            tickStrokePx = with(d) { 1.5f.dp.toPx() }
            hourLength = faceRadius * 0.45f
            hourStrokePx = with(d) { 2.5f.dp.toPx() }
            minuteLength = faceRadius * 0.70f
            minuteStrokePx = with(d) { 2.dp.toPx() }
            secondLength = faceRadius * 0.85f
            secondTail = faceRadius * 0.18f
            secondStrokePx = with(d) { 1.dp.toPx() }
            capRadiusPx = with(d) { 2.5f.dp.toPx() }
            tickDirections = Array(12) { i ->
                val rad = Math.toRadians((i * 30f).toDouble())
                Offset(sin(rad).toFloat(), -cos(rad).toFloat())
            }
        }
        return this
    }
}

// --- city bank graph backdrop ----------------------------------------------

/** One loop: the line draws itself, the arrowhead rides it, then it fades. */
private const val BankGraphLoopMs = 6_000

/** Arrowhead pulse period: a gentle "heartbeat" on top of the draw loop. */
private const val BankGraphPulseMs = 1_200

@Composable
private fun BankGraphBackdrop(active: Boolean) {
    val animated = active && rememberAnimationsEnabled()
    if (animated) {
        val transition = rememberInfiniteTransition(label = "bank-graph")
        val progress: State<Float> = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = BankGraphLoopMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "bank-graph-progress",
        )
        val pulse: State<Float> = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = BankGraphPulseMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bank-graph-pulse",
        )
        BankGraphCanvas(progress = progress, pulse = pulse)
    } else {
        BankGraphCanvas(progress = null, pulse = null)
    }
}

@Composable
private fun BankGraphCanvas(progress: State<Float>?, pulse: State<Float>?) {
    // Line, arrowhead and pulse geometry are built once per size and reused
    // across frames, so the per-frame draw allocates nothing.
    val geometry = remember { BankGraphGeometry() }
    Canvas(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp)),
    ) {
        val geo = geometry.getOrBuild(size.width, size.height, this)

        // Deferred reads: invalidates only the draw, never composition.
        val p = progress?.value
        val pulseValue = pulse?.value ?: 0f

        // Faint static baseline so the card still reads as a graph when idle.
        drawPath(
            path = geo.line,
            color = BankColor.copy(alpha = 0.14f),
            style = Stroke(geo.lineStrokePx, cap = StrokeCap.Round),
        )

        if (p == null) {
            // Idle: a small, dim, static arrowhead at the line's end.
            drawArrowhead(geo, alpha = 0.30f, scale = 0.8f)
            return@Canvas
        }

        // The line draws itself from left to right over the first 80% of the
        // loop, then the whole graph fades out over the last 20% so the loop
        // restarts seamlessly.
        val drawFraction = (p / 0.80f).coerceIn(0f, 1f)
        val fade = ((1.0f - p) / 0.20f).coerceIn(0f, 1f)
        val head = drawFraction * geo.length
        geo.segment.reset()
        geo.measure.getSegment(0f, head, geo.segment, true)
        drawPath(
            path = geo.segment,
            color = BankColor.copy(alpha = 0.55f * fade),
            style = Stroke(geo.lineStrokePx, cap = StrokeCap.Round),
        )

        // Arrowhead riding the line's end, pulsing in size and alpha.
        val pos = geo.measure.getPosition(head)
        val tangent = geo.measure.getTangent(head)
        val angle = Math.toDegrees(atan2(tangent.y, tangent.x).toDouble()).toFloat()
        val pulseScale = 0.85f + 0.30f * pulseValue
        val pulseAlpha = (0.45f + 0.45f * pulseValue) * fade
        withTransform({
            translate(pos.x, pos.y)
            rotate(angle, pivot = Offset.Zero)
            scale(pulseScale, pulseScale, pivot = Offset.Zero)
        }) {
            drawPath(geo.arrow, color = BankColor.copy(alpha = pulseAlpha))
        }
    }
}

/**
 * Draws [geo.arrow] (built at unit scale, tip at the origin pointing +x) at
 * the line's end. Caller must not be inside a transform.
 */
private fun DrawScope.drawArrowhead(geo: BankGraphGeometry, alpha: Float, scale: Float) {
    val pos = geo.measure.getPosition(geo.length)
    val tangent = geo.measure.getTangent(geo.length)
    val angle = Math.toDegrees(atan2(tangent.y, tangent.x).toDouble()).toFloat()
    withTransform({
        translate(pos.x, pos.y)
        rotate(angle, pivot = Offset.Zero)
        scale(scale, scale, pivot = Offset.Zero)
    }) {
        drawPath(geo.arrow, color = BankColor.copy(alpha = alpha))
    }
}

/**
 * Bank graph geometry, built once per size and reused across frames so the
 * per-frame draw allocates nothing. [getOrBuild] rebuilds only when the canvas
 * is measured at a new size, mirroring what `drawWithCache` would do.
 */
private class BankGraphGeometry {
    private var width = -1f
    private var height = -1f
    lateinit var line: Path
    lateinit var measure: PathMeasure
    lateinit var arrow: Path
    lateinit var segment: Path
    var length = 0f
    var lineStrokePx = 0f

    fun getOrBuild(w: Float, h: Float, density: Density): BankGraphGeometry {
        if (width != w || height != h) {
            width = w
            height = h
            line = buildBankGraphLine(w, h)
            measure = PathMeasure().apply { setPath(line, false) }
            length = measure.length
            lineStrokePx = with(density) { 2.dp.toPx() }
            arrow = buildArrowheadPath(with(density) { 9.dp.toPx() })
            segment = Path()
        }
        return this
    }
}

/**
 * Minimalist rising line: a gentle upward trend with one small dip, ending at
 * the upper-right of the card.
 */
private fun buildBankGraphLine(w: Float, h: Float): Path = Path().apply {
    moveTo(0.10f * w, 0.78f * h)
    lineTo(0.30f * w, 0.66f * h)
    lineTo(0.46f * w, 0.72f * h)
    lineTo(0.66f * w, 0.48f * h)
    lineTo(0.82f * w, 0.54f * h)
    lineTo(0.92f * w, 0.30f * h)
}

/**
 * Small upward arrowhead, tip at the origin pointing +x, built at [size] px.
 * The caller rotates it to the line's tangent before drawing.
 */
private fun buildArrowheadPath(size: Float): Path = Path().apply {
    moveTo(0f, 0f)
    lineTo(-size, -size * 0.55f)
    lineTo(-size, size * 0.55f)
    close()
}

// --- job briefcase backdrop ------------------------------------------------

/** One pulse of the briefcase icon: grow and brighten, then ease back. */
private const val JobPulseMs = 1_200

/** Traced briefcase icon size in design units (potrace trace, y down). */
private const val BriefcaseIconWidth = 611.8f
private const val BriefcaseIconHeight = 464.0f

/** Lean of the briefcase: counter-clockwise, so the top tips right. */
private const val JobBriefcaseTiltDegrees = -14f

@Composable
private fun JobBriefcaseBackdrop(active: Boolean) {
    val animated = active && rememberAnimationsEnabled()
    if (animated) {
        val transition = rememberInfiniteTransition(label = "job-briefcase")
        val pulse: State<Float> = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = JobPulseMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "job-briefcase-pulse",
        )
        JobBriefcaseCanvas(pulse = pulse)
    } else {
        JobBriefcaseCanvas(pulse = null)
    }
}

@Composable
private fun JobBriefcaseCanvas(pulse: State<Float>?) {
    // The tilted briefcase is built once per size and reused across frames,
    // so the per-frame draw allocates nothing.
    val geometry = remember { JobBriefcaseGeometry() }
    Canvas(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp)),
    ) {
        val geo = geometry.getOrBuild(size.width, size.height)

        // Deferred read: invalidates only the draw, never composition.
        val pulseValue = pulse?.value

        // Faint static icon so the card still reads as a briefcase when idle.
        withTransform({ translate(geo.pivot.x, geo.pivot.y) }) {
            drawPath(
                path = geo.briefcase,
                color = JobColor.copy(alpha = 0.14f),
            )
        }
        if (pulseValue == null) return@Canvas

        // Pulsing icon: grows and brightens around the case's centre,
        // then eases back.
        val scale = 0.94f + 0.10f * pulseValue
        val alpha = 0.30f + 0.40f * pulseValue
        withTransform({
            translate(geo.pivot.x, geo.pivot.y)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            drawPath(
                path = geo.briefcase,
                color = JobColor.copy(alpha = alpha),
            )
        }
    }
}

/**
 * Briefcase geometry, built once per size and reused across frames so the
 * per-frame draw allocates nothing. [getOrBuild] rebuilds only when the canvas
 * is measured at a new size, mirroring what `drawWithCache` would do.
 */
private class JobBriefcaseGeometry {
    private var width = -1f
    private var height = -1f
    lateinit var briefcase: Path
    var pivot: Offset = Offset.Zero

    fun getOrBuild(w: Float, h: Float): JobBriefcaseGeometry {
        if (width != w || height != h) {
            width = w
            height = h
            pivot = Offset(0.76f * w, 0.40f * h)
            // The traced icon is centred on the origin in design units; fit
            // it into a box ~68% of the card wide so the tilted case covers
            // at least half the box while its top-right corner stays clipped
            // by the card edge.
            val boxW = 0.68f * w
            val boxH = boxW * 0.68f
            val scale = min(boxW / BriefcaseIconWidth, boxH / BriefcaseIconHeight)
            briefcase = Path().apply {
                addBriefcaseIcon()
                // The icon is centred on the origin, so the tilt is a plain
                // rotation about the origin. Baking it in once means the
                // per-frame pulse only needs a translate + scale.
                transform(
                    Matrix().apply {
                        rotateZ(JobBriefcaseTiltDegrees)
                        scale(scale, scale)
                    },
                )
            }
        }
        return this
    }
}

/**
 * Traced Torn briefcase icon (potrace trace of the reference art), centred
 * on the origin: a filled silhouette whose handle cutout, flap notch and
 * clasp are real holes.
 */
private fun Path.addBriefcaseIcon() {
    moveTo(-82.7f, -232f)
    cubicTo(-96.9f, -228.9f, -107.4f, -221.1f, -112.9f, -209.3f)
    cubicTo(-116.8f, -201.1f, -117.8f, -195.7f, -118.7f, -178.5f)
    lineTo(-119.4f, -164f)
    lineTo(-185.4f, -163.4f)
    cubicTo(-229.2f, -163f, -253.5f, -162.4f, -257.7f, -161.6f)
    cubicTo(-277.2f, -158f, -292f, -148.1f, -299.6f, -133.9f)
    cubicTo(-305.5f, -122.8f, -305.9f, -119.4f, -305.9f, -74.4f)
    lineTo(-305.9f, -33.7f)
    lineTo(-302.6f, -27.9f)
    lineTo(-299.4f, -22f)
    lineTo(-298.8f, 82.5f)
    cubicTo(-298.2f, 198.9f, -298.7f, 191.4f, -291.2f, 205.7f)
    cubicTo(-285f, 217.6f, -274.7f, 225.8f, -260.4f, 230.2f)
    cubicTo(-254.6f, 231.9f, -244.1f, 232f, 0.1f, 232f)
    lineTo(254.6f, 232f)
    lineTo(262.4f, 229.3f)
    cubicTo(277.7f, 224.1f, 286.7f, 216.3f, 293.7f, 202f)
    cubicTo(299.2f, 190.8f, 299.1f, 192.1f, 299.1f, 80f)
    lineTo(299.1f, -24.3f)
    lineTo(301.4f, -25.8f)
    cubicTo(305.9f, -28.7f, 306.3f, -33f, 305.9f, -77f)
    cubicTo(305.5f, -116.1f, 305.4f, -118.3f, 303.3f, -124.6f)
    cubicTo(297f, -143.6f, 280.1f, -158.4f, 261.5f, -161.4f)
    cubicTo(257.3f, -162f, 227.5f, -162.8f, 187.1f, -163.2f)
    lineTo(119.6f, -164f)
    lineTo(118.9f, -178.5f)
    cubicTo(118.2f, -195.2f, 117.1f, -200.6f, 113.1f, -209.1f)
    cubicTo(107.4f, -221f, 96.8f, -229f, 82.6f, -232f)
    cubicTo(72.7f, -234.1f, -73f, -234.1f, -82.7f, -232f)
    close()
    moveTo(-22.9f, -210.4f)
    cubicTo(-22.9f, -208.5f, -21.7f, -208.5f, 26.5f, -208.5f)
    cubicTo(85.5f, -208.5f, 85f, -208.6f, 90.8f, -196.7f)
    cubicTo(93.5f, -191.3f, 93.6f, -190.3f, 93.6f, -177f)
    lineTo(93.6f, -163f)
    lineTo(83.1f, -163f)
    lineTo(72.6f, -163f)
    lineTo(72.3f, -174.8f)
    lineTo(72f, -186.5f)
    lineTo(33.1f, -186.5f)
    cubicTo(7.8f, -186.5f, -5.9f, -186.1f, -5.9f, -185.5f)
    cubicTo(-5.9f, -184.9f, -10.7f, -184.5f, -18.4f, -184.5f)
    cubicTo(-26.1f, -184.5f, -30.9f, -184.9f, -30.9f, -185.5f)
    cubicTo(-30.9f, -186.1f, -38.4f, -186.5f, -51.4f, -186.5f)
    lineTo(-71.8f, -186.5f)
    lineTo(-72.1f, -174.8f)
    lineTo(-72.4f, -163f)
    lineTo(-82.6f, -162.7f)
    lineTo(-92.8f, -162.4f)
    lineTo(-93.5f, -165f)
    cubicTo(-94.7f, -170f, -93.3f, -191.7f, -91.5f, -196f)
    cubicTo(-86.6f, -207.5f, -83.4f, -208.5f, -51.1f, -208.5f)
    lineTo(-24.9f, -208.5f)
    lineTo(-24.9f, -211.1f)
    cubicTo(-24.9f, -212.5f, -24.5f, -213.4f, -23.9f, -213f)
    cubicTo(-23.3f, -212.7f, -22.9f, -211.5f, -22.9f, -210.4f)
    close()
    moveTo(47.5f, -168.2f)
    cubicTo(49f, -167.1f, 49.2f, -166.5f, 48.2f, -164.7f)
    lineTo(47f, -162.5f)
    lineTo(-0.4f, -162.5f)
    cubicTo(-47.6f, -162.5f, -47.8f, -162.5f, -48.4f, -164.6f)
    cubicTo(-48.8f, -165.8f, -48.7f, -167.1f, -48.2f, -167.6f)
    cubicTo(-46.3f, -169.5f, 45f, -170.1f, 47.5f, -168.2f)
    close()
    moveTo(262.6f, -136.3f)
    cubicTo(267.5f, -133.7f, 273.8f, -127f, 276.5f, -121.6f)
    cubicTo(280.5f, -113.9f, 281.2f, -105.7f, 280.9f, -73.7f)
    cubicTo(280.6f, -45.7f, 280.5f, -44.5f, 278.5f, -42.5f)
    cubicTo(277.1f, -41.1f, 257f, -33.8f, 221f, -21.5f)
    cubicTo(190.5f, -11.2f, 160.2f, -0.8f, 153.6f, 1.5f)
    cubicTo(147f, 3.8f, 129.5f, 9.9f, 114.6f, 15f)
    cubicTo(99.8f, 20.1f, 79.8f, 27.1f, 70.2f, 30.4f)
    cubicTo(60.6f, 33.8f, 52f, 36.3f, 51f, 36f)
    cubicTo(49.5f, 35.5f, 49.2f, 33.5f, 48.9f, 15.7f)
    cubicTo(48.4f, -15.8f, 52.2f, -13.5f, 0.8f, -13.5f)
    cubicTo(-52.1f, -13.6f, -49.4f, -15.2f, -49.4f, 15.9f)
    cubicTo(-49.4f, 34.1f, -49.5f, 34.8f, -51.5f, 35.7f)
    cubicTo(-53.1f, 36.4f, -60.3f, 34.3f, -83.5f, 26.1f)
    cubicTo(-114.5f, 15.2f, -200f, -14.3f, -247.9f, -30.6f)
    cubicTo(-268.5f, -37.6f, -276.1f, -40.6f, -278.1f, -42.7f)
    lineTo(-280.9f, -45.3f)
    lineTo(-280.9f, -77.2f)
    cubicTo(-280.9f, -109.7f, -280.4f, -114.8f, -276.7f, -122f)
    cubicTo(-273f, -129f, -264.5f, -135.5f, -256.2f, -137.4f)
    cubicTo(-248.3f, -139.3f, 259.2f, -138.2f, 262.6f, -136.3f)
    close()
    moveTo(272.1f, 81.5f)
    cubicTo(272.1f, 181.3f, 272f, 182.6f, 267.5f, 191.6f)
    cubicTo(262.4f, 201.7f, 255.2f, 206.1f, 241.3f, 207.5f)
    cubicTo(230.6f, 208.7f, -221.5f, 208.7f, -237.9f, 207.6f)
    cubicTo(-256.2f, 206.3f, -263.8f, 201.7f, -269f, 188.9f)
    lineTo(-271.4f, 183f)
    lineTo(-271.7f, 86.1f)
    cubicTo(-271.8f, 32.8f, -271.6f, -11.2f, -271.1f, -11.7f)
    cubicTo(-269.6f, -13.2f, -260.5f, -10.6f, -225.1f, 1.7f)
    cubicTo(-175f, 19f, -134.7f, 32.9f, -91.5f, 47.6f)
    cubicTo(-51.4f, 61.2f, -49.4f, 62.2f, -48.3f, 68.4f)
    cubicTo(-46.1f, 81.9f, -47.6f, 81.5f, -0.4f, 81.5f)
    cubicTo(47f, 81.5f, 47.1f, 81.5f, 48.7f, 69.3f)
    cubicTo(49.7f, 61.7f, 50.2f, 61.5f, 95.8f, 45.9f)
    cubicTo(151.8f, 26.8f, 240.6f, -3.6f, 256.1f, -9f)
    cubicTo(263f, -11.4f, 269.4f, -13.4f, 270.4f, -13.5f)
    cubicTo(272f, -13.5f, 272.1f, -8.3f, 272.1f, 81.5f)
    close()
    moveTo(20.4f, 10.6f)
    lineTo(24.1f, 11.6f)
    lineTo(24.1f, 33.9f)
    cubicTo(24.1f, 51.7f, 23.8f, 56.5f, 22.7f, 57.4f)
    cubicTo(21.8f, 58.2f, 14.6f, 58.5f, -1f, 58.3f)
    lineTo(-23.4f, 58f)
    lineTo(-23.7f, 34.8f)
    lineTo(-23.9f, 11.6f)
    lineTo(-20.7f, 10.6f)
    cubicTo(-16.2f, 9.3f, 15.7f, 9.3f, 20.4f, 10.6f)
    close()
}

// --- faction fist backdrop -------------------------------------------------

/** One pulse of the fist icon: grow and brighten, then ease back. */
private const val FactionPulseMs = 1_200

/** Traced fist icon size in design units (potrace trace, y down). */
private const val FistIconWidth = 307.9f
private const val FistIconHeight = 404.5f

/** Fraction of the card height the fist spans when centred on the y-axis. */
private const val FistCardHeightFraction = 0.62f

@Composable
private fun FactionFistBackdrop(active: Boolean) {
    val animated = active && rememberAnimationsEnabled()
    if (animated) {
        val transition = rememberInfiniteTransition(label = "faction-fist")
        val pulse: State<Float> = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = FactionPulseMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "faction-fist-pulse",
        )
        FactionFistCanvas(pulse = pulse)
    } else {
        FactionFistCanvas(pulse = null)
    }
}

@Composable
private fun FactionFistCanvas(pulse: State<Float>?) {
    // The fist is built once per size and reused across frames, so the
    // per-frame draw allocates nothing.
    val geometry = remember { FactionFistGeometry() }
    Canvas(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp)),
    ) {
        val geo = geometry.getOrBuild(size.width, size.height)

        // Deferred read: invalidates only the draw, never composition.
        val pulseValue = pulse?.value

        // Faint static icon so the card still reads as a fist when idle.
        withTransform({ translate(geo.center.x, geo.center.y) }) {
            drawPath(
                path = geo.fist,
                color = FactionColor.copy(alpha = 0.14f),
            )
        }
        if (pulseValue == null) return@Canvas

        // Pulsing icon: grows and brightens, then eases back.
        val scale = 0.96f + 0.08f * pulseValue
        val alpha = 0.30f + 0.40f * pulseValue
        withTransform({
            translate(geo.center.x, geo.center.y)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            drawPath(
                path = geo.fist,
                color = FactionColor.copy(alpha = alpha),
            )
        }
    }
}

/**
 * Fist geometry, built once per size and reused across frames so the
 * per-frame draw allocates nothing. [getOrBuild] rebuilds only when the canvas
 * is measured at a new size, mirroring what `drawWithCache` would do.
 */
private class FactionFistGeometry {
    private var width = -1f
    private var height = -1f
    lateinit var fist: Path
    var center: Offset = Offset.Zero

    fun getOrBuild(w: Float, h: Float): FactionFistGeometry {
        if (width != w || height != h) {
            width = w
            height = h
            center = Offset(0.66f * w, 0.5f * h)
            // The traced icon is centred on the origin in design units. Size it
            // to a fraction of the card height so it stays centred on the y-axis
            // with room above and below for the pulse.
            val scale = min(w / FistIconWidth, FistCardHeightFraction * h / FistIconHeight)
            fist = Path().apply {
                addFistIcon()
                transform(Matrix().apply { scale(scale, scale) })
            }
        }
        return this
    }
}

/**
 * Raised-fist icon (the Torn faction symbol), traced from the reference art
 * with potrace: the line-art ink as a filled region with the finger gaps as
 * real holes, centred on the origin.
 */
private fun Path.addFistIcon() {
    moveTo(-51.05f, -202.25f)
    cubicTo(-66.65f, -197.85f, -70.95f, -191.95f, -81.25f, -160.45f)
    cubicTo(-85.45f, -147.75f, -89.45f, -137.05f, -90.25f, -136.65f)
    cubicTo(-91.05f, -136.25f, -94.85f, -134.45f, -98.75f, -132.75f)
    cubicTo(-113.25f, -126.35f, -115.75f, -122.35f, -135.65f, -76.05f)
    cubicTo(-153.45f, -34.65f, -154.65f, -30.75f, -153.95f, -18.75f)
    cubicTo(-153.15f, -3.35f, -149.45f, 3.35f, -124.05f, 36.05f)
    cubicTo(-78.15f, 95.15f, -79.45f, 93.15f, -76.25f, 105.85f)
    cubicTo(-74.45f, 112.95f, -74.25f, 116.95f, -74.25f, 155.85f)
    lineTo(-74.25f, 198.15f)
    lineTo(-71.65f, 200.15f)
    cubicTo(-68.95f, 202.25f, -68.45f, 202.25f, 15.35f, 202.25f)
    cubicTo(75.05f, 202.25f, 100.35f, 201.95f, 102.05f, 201.15f)
    cubicTo(107.05f, 198.85f, 107.15f, 197.75f, 107.75f, 151.75f)
    lineTo(108.25f, 108.75f)
    lineTo(111.35f, 102.25f)
    cubicTo(113.05f, 98.65f, 116.85f, 92.35f, 119.85f, 88.25f)
    cubicTo(139.85f, 60.45f, 146.55f, 29.75f, 145.45f, -28.25f)
    cubicTo(144.95f, -52.15f, 145.15f, -58.95f, 146.25f, -61.75f)
    cubicTo(152.75f, -78.55f, 153.95f, -83.25f, 153.95f, -91.15f)
    cubicTo(153.95f, -113.65f, 137.95f, -128.55f, 114.75f, -127.55f)
    lineTo(106.85f, -127.25f)
    lineTo(105.75f, -132.05f)
    cubicTo(103.25f, -144.05f, 94.95f, -154.85f, 84.75f, -159.65f)
    cubicTo(79.05f, -162.35f, 62.35f, -163.45f, 55.65f, -161.55f)
    cubicTo(53.15f, -160.85f, 52.75f, -161.15f, 50.35f, -166.15f)
    cubicTo(40.85f, -185.55f, 21.65f, -192.85f, 0.75f, -185.05f)
    lineTo(-5.75f, -182.65f)
    lineTo(-7.25f, -184.95f)
    cubicTo(-16.95f, -199.85f, -34.55f, -206.85f, -51.05f, -202.25f)
    close()
    moveTo(-31.55f, -186.65f)
    cubicTo(-23.75f, -184.25f, -17.55f, -173.45f, -18.55f, -163.85f)
    cubicTo(-19.35f, -156.85f, -29.75f, -125.65f, -31.95f, -124.05f)
    cubicTo(-33.95f, -122.45f, -36.15f, -122.95f, -55.65f, -129.25f)
    lineTo(-71.75f, -134.35f)
    lineTo(-71.45f, -137.35f)
    cubicTo(-71.05f, -141.65f, -61.35f, -173.65f, -59.25f, -177.85f)
    cubicTo(-54.85f, -186.35f, -43.15f, -190.15f, -31.55f, -186.65f)
    close()
    moveTo(25.65f, -170.45f)
    cubicTo(33.25f, -167.35f, 37.05f, -161.85f, 37.55f, -153.35f)
    cubicTo(37.95f, -147.45f, 37.15f, -144.65f, 25.75f, -110.15f)
    cubicTo(11.65f, -67.75f, 10.25f, -64.45f, 4.25f, -58.85f)
    cubicTo(-0.05f, -54.85f, -0.35f, -54.75f, -7.25f, -54.75f)
    cubicTo(-16.15f, -54.75f, -16.45f, -56.25f, -8.25f, -61.75f)
    cubicTo(7.25f, -72.25f, 15.55f, -88.35f, 11.75f, -100.35f)
    cubicTo(9.45f, -107.45f, 5.35f, -110.55f, -7.75f, -114.75f)
    cubicTo(-11.55f, -115.95f, -15.15f, -117.35f, -15.65f, -117.75f)
    cubicTo(-18.05f, -120.05f, -4.75f, -160.25f, 0.15f, -165.35f)
    cubicTo(7.25f, -172.65f, 15.95f, -174.45f, 25.65f, -170.45f)
    close()
    moveTo(75.85f, -146.55f)
    cubicTo(85.55f, -143.25f, 91.25f, -134.75f, 90.45f, -124.95f)
    cubicTo(89.95f, -118.75f, 69.35f, -59.05f, 63.35f, -46.55f)
    cubicTo(54.45f, -27.95f, 23.75f, -34.55f, 23.75f, -54.95f)
    cubicTo(23.75f, -59.65f, 45.65f, -127.45f, 50.35f, -137.35f)
    cubicTo(54.15f, -145.35f, 66.55f, -149.75f, 75.85f, -146.55f)
    close()
    moveTo(-50.15f, -112.65f)
    cubicTo(-35.65f, -108.25f, -20.15f, -103.45f, -15.65f, -102.05f)
    cubicTo(1.35f, -96.85f, 2.75f, -92.65f, -8.65f, -80.05f)
    cubicTo(-21.95f, -65.35f, -45.45f, -62.65f, -64.15f, -73.75f)
    cubicTo(-72.25f, -78.55f, -77.35f, -79.05f, -79.85f, -75.35f)
    cubicTo(-82.35f, -71.35f, -81.25f, -68.75f, -74.95f, -63.95f)
    cubicTo(-68.15f, -58.75f, -68.15f, -58.75f, -73.25f, -46.45f)
    cubicTo(-78.15f, -34.75f, -79.25f, -28.75f, -76.75f, -26.75f)
    cubicTo(-75.75f, -25.95f, -69.65f, -23.85f, -63.05f, -22.05f)
    cubicTo(-25.75f, -11.85f, -2.95f, 9.75f, 7.15f, 44.65f)
    cubicTo(10.55f, 56.45f, 12.55f, 59.65f, 16.45f, 60.05f)
    cubicTo(23.85f, 60.75f, 25.15f, 55.45f, 21.15f, 41.65f)
    cubicTo(10.35f, 4.25f, -13.25f, -20.15f, -52.65f, -34.25f)
    cubicTo(-61.55f, -37.45f, -61.75f, -37.95f, -57.35f, -48.05f)
    lineTo(-55.25f, -52.95f)
    lineTo(-46.45f, -52.55f)
    cubicTo(-37.75f, -52.25f, -37.45f, -52.15f, -30.35f, -47.35f)
    cubicTo(-18.65f, -39.55f, -8.65f, -37.85f, 3.55f, -41.65f)
    lineTo(9.55f, -43.45f)
    lineTo(15.15f, -36.65f)
    cubicTo(26.95f, -22.15f, 39.85f, -17.75f, 56.75f, -22.25f)
    cubicTo(59.75f, -23.05f, 62.35f, -23.75f, 62.35f, -23.75f)
    cubicTo(62.45f, -23.75f, 63.65f, -21.35f, 65.15f, -18.35f)
    cubicTo(76.55f, 4.95f, 110.25f, 7.65f, 124.95f, -13.55f)
    cubicTo(126.55f, -15.85f, 128.25f, -17.75f, 128.75f, -17.75f)
    cubicTo(131.15f, -17.75f, 128.65f, 24.25f, 125.25f, 40.35f)
    cubicTo(122.05f, 55.75f, 116.25f, 68.45f, 106.85f, 80.75f)
    cubicTo(93.75f, 97.75f, 92.65f, 103.05f, 91.85f, 149.75f)
    lineTo(91.25f, 185.75f)
    lineTo(77.75f, 186.35f)
    cubicTo(60.15f, 187.25f, -36.95f, 187.25f, -49.25f, 186.35f)
    lineTo(-58.75f, 185.75f)
    lineTo(-59.35f, 146.75f)
    cubicTo(-60.15f, 89.15f, -55.75f, 98.25f, -124.05f, 10.95f)
    cubicTo(-136.25f, -4.65f, -138.75f, -10.05f, -138.75f, -21.15f)
    cubicTo(-138.65f, -31.45f, -140.75f, -25.85f, -118.25f, -77.95f)
    cubicTo(-97.15f, -126.85f, -96.95f, -127.05f, -50.15f, -112.65f)
    close()
    moveTo(126.25f, -110.85f)
    cubicTo(133.15f, -107.65f, 139.65f, -99.15f, 139.75f, -93.25f)
    cubicTo(139.75f, -87.95f, 119.65f, -32.55f, 114.95f, -24.75f)
    cubicTo(110.05f, -16.85f, 105.15f, -13.75f, 97.35f, -13.75f)
    cubicTo(81.05f, -13.75f, 73.35f, -26.25f, 78.25f, -44.65f)
    cubicTo(81.85f, -57.95f, 99.45f, -102.05f, 102.75f, -106.05f)
    cubicTo(108.45f, -112.75f, 117.85f, -114.75f, 126.25f, -110.85f)
    close()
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

@Composable
private fun TimerLine(
    row: TimerRow,
    nowMs: Long,
    links: GameLinkHandler,
    onDoubleTap: (() -> Unit)? = null,
) {
    // pointerInput(Unit) captures the lambda on first composition, so read the
    // latest handler through a remembered state to survive recompositions.
    val onDoubleTapState = rememberUpdatedState(onDoubleTap)
    val linksState = rememberUpdatedState(links)
    val targetState = rememberUpdatedState(row.target)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                // One pointerInput for both gestures: a stacked clickable sits
                // on top and consumes the first tap (opening the browser), so
                // the outer detector never sees a clean double tap.
                detectTapGestures(
                    onTap = { targetState.value?.let { linksState.value.open(it) } },
                    onDoubleTap = { onDoubleTapState.value?.invoke() },
                )
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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

@Preview(showBackground = true, backgroundColor = 0xFF10100F)
@Composable
private fun TravelCardPreview() {
    TornEfficientTheme {
        val nowMs = System.currentTimeMillis()
        val departed = (nowMs / 1000L) - 4 * 60
        val arrived = (nowMs / 1000L) + 12 * 60
        SecondaryCards(
            status = UserStatus(
                playerId = 1L,
                name = "TestPlayer",
                level = 1,
                rank = null,
                status = "In flight",
                energy = 80,
                nerve = 60,
                health = 100,
                happy = 70,
                money = 5000L,
                chain = 0,
                maxEnergy = 100,
                maxNerve = 100,
                maxHealth = 100,
                maxHappy = 100,
                energyRegenChunkSeconds = 2,
                nerveSecondsPerPoint = 3,
                job = null,
                travel = TravelInfo("Japan", departed, arrived),
                cooldowns = null,
                education = null,
                battleStats = null,
                organizedCrime = null,
                faction = null,
                war = null,
                bank = null,
                hof = null,
                lastUpdated = nowMs,
            ),
            nowMs = nowMs,
            links = GameLinkHandler { },
        )
    }
}
