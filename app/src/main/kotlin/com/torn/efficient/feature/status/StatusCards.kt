package com.torn.efficient.feature.status

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.State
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.torn.efficient.core.model.JobInfo
import com.torn.efficient.core.model.TravelInfo
import com.torn.efficient.core.model.UserStatus
import androidx.compose.ui.tooling.preview.Preview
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
                    GlanceCard(index, status, nowMs, active = page == index, onFactionClick)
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
    onFactionClick: () -> Unit,
) {
    when (index) {
        0 -> TravelCard(status, nowMs, active)
        1 -> CooldownsCard(status, nowMs, active)
        2 -> FactionCard(status, nowMs, active, onFactionClick)
        3 -> BankCard(status, nowMs, active)
        else -> JobCard(status.job, active)
    }
}

@Composable
private fun JobCard(job: JobInfo?, active: Boolean) {
    StatusCard(
        title = "Job",
        icon = Icons.Filled.Build,
        tint = JobColor,
        backdrop = { JobBriefcaseBackdrop(active = active) },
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
private fun TravelCard(status: UserStatus, nowMs: Long, active: Boolean) {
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
private fun CooldownsCard(status: UserStatus, nowMs: Long, active: Boolean) {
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

    StatusCard(
        title = "Cooldowns",
        icon = Icons.Filled.DateRange,
        tint = TimerColor,
        backdrop = { CooldownsClockBackdrop(active = active) },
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
        rows.forEachIndexed { index, row ->
            if (index > 0) Spacer(Modifier.height(12.dp))
            TimerLine(row, nowMs)
        }
    }
}

@Composable
private fun FactionCard(
    status: UserStatus,
    nowMs: Long,
    active: Boolean,
    onClick: () -> Unit,
) {
    val faction = status.faction
    StatusCard(
        title = "Faction",
        icon = Icons.Filled.Person,
        tint = FactionColor,
        backdrop = { FactionFistBackdrop(active = active) },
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
private fun BankCard(status: UserStatus, nowMs: Long, active: Boolean) {
    StatusCard(
        title = "City bank",
        icon = Icons.Filled.Lock,
        tint = BankColor,
        backdrop = { BankGraphBackdrop(active = active) },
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
            StatusCardBody(title, icon, tint, trailing, content, backdrop)
        }
    } else {
        Card(
            modifier = cardModifier,
            shape = GlanceCardShape,
            colors = colors,
            elevation = elevation,
        ) {
            StatusCardBody(title, icon, tint, trailing, content, backdrop)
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
    backdrop: @Composable BoxScope.() -> Unit = {},
) {
    Box(Modifier.fillMaxSize()) {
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

/** One pulse of the briefcase outline: grow and brighten, then ease back. */
private const val JobPulseMs = 1_200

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
        val geo = geometry.getOrBuild(size.width, size.height, this)

        // Deferred read: invalidates only the draw, never composition.
        val pulseValue = pulse?.value

        // Faint static outline so the card still reads as a briefcase when idle.
        withTransform({ translate(geo.pivot.x, geo.pivot.y) }) {
            drawPath(
                path = geo.briefcase,
                color = JobColor.copy(alpha = 0.14f),
                style = Stroke(geo.strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        if (pulseValue == null) return@Canvas

        // Pulsing outline: grows and brightens around the case's centre,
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
                style = Stroke(geo.strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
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
    var strokePx = 0f

    fun getOrBuild(w: Float, h: Float, density: Density): JobBriefcaseGeometry {
        if (width != w || height != h) {
            width = w
            height = h
            pivot = Offset(0.76f * w, 0.40f * h)
            // Body is ~68% of the card wide, so the tilted case covers at
            // least half the box while its top-right corner stays clipped by
            // the card edge.
            val bw = 0.68f * w
            val bh = bw * 0.68f
            val handleH = bh * 0.22f
            val r = min(bw, bh) * 0.12f
            briefcase = buildBriefcasePath(bw, bh, handleH, r)
            // The path is centred on the origin, so the tilt is a plain
            // rotation about the origin. Baking it in once means the
            // per-frame pulse only needs a translate + scale.
            briefcase.transform(
                Matrix().apply {
                    rotateZ(JobBriefcaseTiltDegrees)
                },
            )
            strokePx = with(density) { 2.5f.dp.toPx() }
        }
        return this
    }
}

/** Lean of the briefcase: counter-clockwise, so the top tips right. */
private const val JobBriefcaseTiltDegrees = -14f

/**
 * Briefcase outline centred on the origin: a rounded body with a handle
 * arching above it. The handle is a separate subpath, so the body's bottom
 * edge stays closed and the two never cross.
 */
private fun buildBriefcasePath(
    bw: Float,
    bh: Float,
    handleH: Float,
    r: Float,
): Path = Path().apply {
    val x0 = -bw / 2f
    val x1 = bw / 2f
    val y0 = -bh / 2f
    val y1 = bh / 2f
    // Body, rounded rectangle, traced clockwise from the top-left corner.
    moveTo(x0 + r, y0)
    lineTo(x1 - r, y0)
    arcTo(Rect(x1 - 2 * r, y0, x1, y0 + 2 * r), -90f, 90f, forceMoveTo = false)
    lineTo(x1, y1 - r)
    arcTo(Rect(x1 - 2 * r, y1 - 2 * r, x1, y1), 0f, 90f, forceMoveTo = false)
    lineTo(x0 + r, y1)
    arcTo(Rect(x0, y1 - 2 * r, x0 + 2 * r, y1), 90f, 90f, forceMoveTo = false)
    lineTo(x0, y0 + r)
    arcTo(Rect(x0, y0, x0 + 2 * r, y0 + 2 * r), 180f, 90f, forceMoveTo = false)
    close()
    // Handle: a rounded arch centred above the body, drawn as its own
    // subpath so its ends land on the body's top edge.
    val hw = bw * 0.36f
    val hx0 = -hw / 2f
    val hx1 = hw / 2f
    val hy0 = y0 - handleH
    val hr = min(hw, handleH) * 0.5f
    moveTo(hx0, y0)
    lineTo(hx0, hy0 + hr)
    arcTo(Rect(hx0, hy0, hx0 + 2 * hr, hy0 + 2 * hr), 180f, 90f, forceMoveTo = false)
    arcTo(Rect(hx0, hy0, hx1, hy0 + 2 * hr), 90f, 90f, forceMoveTo = false)
    lineTo(hx1, y0)
}

// --- faction fist backdrop -------------------------------------------------

/** One pulse of the fist outline: grow and brighten, then ease back. */
private const val FactionPulseMs = 1_200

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
        val geo = geometry.getOrBuild(size.width, size.height, this)

        // Deferred read: invalidates only the draw, never composition.
        val pulseValue = pulse?.value

        // Faint static outline so the card still reads as a fist when idle.
        withTransform({ translate(geo.center.x, geo.center.y) }) {
            drawPath(
                path = geo.fist,
                color = FactionColor.copy(alpha = 0.14f),
                style = Stroke(geo.strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        if (pulseValue == null) return@Canvas

        // Pulsing outline: grows and brightens, then eases back.
        val scale = 0.96f + 0.08f * pulseValue
        val alpha = 0.30f + 0.40f * pulseValue
        withTransform({
            translate(geo.center.x, geo.center.y)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            drawPath(
                path = geo.fist,
                color = FactionColor.copy(alpha = alpha),
                style = Stroke(geo.strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

/**
 * Fist geometry, built once per size and reused across frames so the
 * per-frame draw allocates nothing. [getOrBuild] rebuilds only when the
 * canvas is measured at a new size, mirroring what `drawWithCache` would do.
 */
private class FactionFistGeometry {
    private var width = -1f
    private var height = -1f
    lateinit var fist: Path
    var center: Offset = Offset.Zero
    var strokePx = 0f

    fun getOrBuild(w: Float, h: Float, density: Density): FactionFistGeometry {
        if (width != w || height != h) {
            width = w
            height = h
            center = Offset(0.66f * w, 0.58f * h)
            // Roughly square, like the reference icon: big enough to read
            // as a fist behind the text, without swallowing the card.
            fist = buildFistPath(0.50f * w, 0.62f * h)
            strokePx = with(density) { 2.5f.dp.toPx() }
        }
        return this
    }
}

/**
 * Raised-fist outline (the Torn faction icon): four knuckles on top, the
 * thumb folded across the palm, a short wrist below. [bw] wide by [bh] tall,
 * centred on the origin, drawn as a single closed contour.
 */
private fun buildFistPath(bw: Float, bh: Float): Path {
    // Contour points in a 100 x 100 design grid, origin at top-left, y down.
    // Traced clockwise: over the four knuckles, down the pinky side, around
    // the wrist, up the palm and thumb. Straight segments with round joins
    // keep the silhouette crisp like the pixel-art reference icon.
    val pts = floatArrayOf(
        26f, 16f, 34f, 10f, 40f, 24f, // index finger
        46f, 8f, 56f, 8f, 60f, 24f, // middle finger
        66f, 12f, 72f, 14f, 76f, 24f, // ring finger
        80f, 22f, 85f, 30f, // pinky
        87f, 42f, 86f, 56f, 83f, 68f, // pinky side
        78f, 76f, 74f, 78f, // back of the hand
        74f, 96f, 72f, 98f, // right wrist
        52f, 98f, 50f, 96f, // left wrist
        50f, 80f, // wrist base
        40f, 74f, 30f, 68f, // lower palm
        20f, 60f, 12f, 50f, // palm edge
        8f, 42f, 6f, 34f, // thumb bulge
        10f, 26f, 16f, 20f, 22f, 16f, // thumb to index
    )
    val n = pts.size / 2
    // Centre the contour on the origin so both the static draw and the
    // pulse scale it in place about its own centre.
    val x = FloatArray(n) { (pts[it * 2] / 100f - 0.5f) * bw }
    val y = FloatArray(n) { (pts[it * 2 + 1] / 100f - 0.5f) * bh }
    return Path().apply {
        moveTo(x[0], y[0])
        for (i in 1 until n) lineTo(x[i], y[i])
        close()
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
                energySecondsPerPoint = 2,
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
            onFactionClick = {},
        )
    }
}
