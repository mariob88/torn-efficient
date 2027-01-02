package com.torn.efficient.feature.status

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.DetentionInfo
import com.torn.efficient.core.model.DetentionKind
import com.torn.efficient.core.model.GameRules
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.timer.TimerService
import com.torn.efficient.feature.status.StatusUiState.Loading
import com.torn.efficient.feature.status.StatusUiState.NotSignedIn
import com.torn.efficient.feature.status.StatusUiState.Ready
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.browser.GameLinkHandler
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.browser.LocalGameLinks
import com.torn.efficient.ui.components.EmptyState
import com.torn.efficient.ui.components.PlayerAvatar
import com.torn.efficient.ui.components.SectionHeader
import com.torn.efficient.ui.components.StatBar
import com.torn.efficient.ui.components.gameLink
import com.torn.efficient.ui.rememberClock
import com.torn.efficient.ui.theme.EnergyColor
import com.torn.efficient.ui.theme.FactionColor
import com.torn.efficient.ui.theme.HappyColor
import com.torn.efficient.ui.theme.HealthColor
import com.torn.efficient.ui.theme.NerveColor
import com.torn.efficient.R
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
    onGoToAccount: () -> Unit = {},
) {
    val vm = rememberViewModel(container)
    val state by vm.state.collectAsStateWithLifecycle()

    // Re-check sign-in state every time the tab is entered: a ViewModel created
    // before an API key existed must start observing once a key is added (fixes #148).
    LaunchedEffect(Unit) { vm.onScreenOpened() }

    Box(modifier = modifier.fillMaxSize()) {
        when (val st = state) {
            is NotSignedIn -> Centered {
                EmptyState(
                    icon = Icons.Filled.AccountCircle,
                    title = "Not signed in",
                    text = "Sign in with your Torn API key to see your status.",
                    action = { Button(onClick = onGoToAccount) { Text("Open Account") } },
                )
            }

            is Loading -> Centered {
                EmptyState(
                    icon = Icons.Filled.AccountCircle,
                    title = "Loading",
                    text = "Fetching your status…",
                )
            }

            is Ready -> {
                if (st.status == null) {
                    Centered {
                        EmptyState(
                            icon = Icons.Filled.Warning,
                            title = if (st.error != null) "Sync failed" else "No data yet",
                            text = st.error ?: "Wait for the first sync, or refresh manually.",
                            action = { Button(onClick = { vm.refresh() }) { Text("Refresh") } },
                        )
                    }
                } else {
                    PullToRefreshBox(
                        isRefreshing = st.refreshing,
                        onRefresh = { vm.refresh() },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        StatusBody(
                            st = st,
                            container = container,
                            onRetry = { vm.refresh() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun StatusBody(st: Ready, container: ServiceContainer, onRetry: () -> Unit) {
    val status = st.status ?: return
    var factionWindowOpen by rememberSaveable { mutableStateOf(false) }
    // Ticks only while something is actually counting down (bars, or the open
    // war window's hospital/chain timers) — one clock for the whole screen.
    val now = rememberClock(
        active = hasActiveCountdown(status, System.currentTimeMillis()) || factionWindowOpen,
    )
    val elapsedSeconds = ((now - status.lastUpdated) / 1000L).coerceAtLeast(0L)

    // In-app browser link handler (CompositionLocal, plan §4.8).
    val links = LocalGameLinks.current

    // Double-tap timers: schedule an exact alarm at a game-state deadline and
    // confirm with a toast. Centralised so the bars, travel card and cooldown
    // lines all share the same permission fallback and feedback.
    val context = LocalContext.current
    val scheduleTimer: (String, Long, String) -> Unit = { label, atEpochSeconds, channel ->
        val timer = container.timerService()
        val nowMs = System.currentTimeMillis()
        val result = timer.schedule(label, atEpochSeconds, channel, nowMs)
        when {
            result != null -> Toast.makeText(context, result, Toast.LENGTH_SHORT).show()
            atEpochSeconds * 1000L <= nowMs ->
                Toast.makeText(context, "Nothing to time — already done", Toast.LENGTH_SHORT).show()
            !timer.exactAlarmsAllowed() -> {
                Toast.makeText(context, "Exact alarms are turned off", Toast.LENGTH_SHORT).show()
                timer.openExactAlarmSettings()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                StatusHeader(
                    status = status,
                    refreshing = st.refreshing,
                    nowMs = now,
                    onRefresh = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    links = links,
                )
            }

            st.detention?.let { detention ->
                item {
                    DetentionBanner(
                        detention = detention,
                        nowMs = now,
                        scheduleTimer = scheduleTimer,
                        links = links,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            item {
                SectionHeader("Vitals", Modifier.padding(horizontal = 16.dp))
            }
            item {
                VitalsCard(
                    status = status,
                    elapsedSeconds = elapsedSeconds,
                    nowMs = now,
                    scheduleTimer = scheduleTimer,
                    links = links,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            item {
                SecondaryCards(
                    status = status,
                    nowMs = now,
                    links = links,
                    scheduleTimer = scheduleTimer,
                    onOpenWarMenu = { factionWindowOpen = true },
                )
            }

            status.battleStats?.let { stats ->
                item {
                    BattleStatsCard(
                        stats = stats,
                        hof = status.hof,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        links = links,
                    )
                }
            }

            st.error?.let { message ->
                item {
                    ErrorCard(
                        message = message,
                        onRetry = onRetry,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }

        if (factionWindowOpen && status.faction != null) {
            FactionWarWindow(
                status = status,
                container = container,
                nowMs = now,
                onClose = { factionWindowOpen = false },
            )
        }
    }
}

// --- header ---------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusHeader(
    status: UserStatus,
    refreshing: Boolean,
    nowMs: Long,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    links: GameLinkHandler,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
    ) {
        Box(
            Modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                    ),
                ),
            ),
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlayerAvatar(
                        name = status.name,
                        imageUrl = status.avatarUrl,
                        size = 56.dp,
                        modifier = Modifier.gameLink(
                            onClick = { links.open(GameTarget.Profile(status.playerId.toInt())) },
                            onClickLabel = "Open Torn profile",
                            shape = CircleShape,
                        ),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            status.name,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            buildString {
                                append("Level ${Formatting.number(status.level)}")
                                status.rank?.let { append(" · $it") }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { links.open(GameTarget.City) }) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_map),
                            contentDescription = "Open city map",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    status.faction?.let { faction ->
                        faction.tag?.let { tag ->
                            Pill(tag, FactionColor, { links.open(GameTarget.FactionProfile(faction.id.toInt())) }, "Open faction")
                        }
                    }
                    if (status.chain > 0) Pill("Chain ×${status.chain}", EnergyColor, { links.open(GameTarget.FactionChain) }, "Open faction chain")
                    status.addictionPercent?.takeIf { it > 0 }?.let { pct ->
                        Pill(
                            "$pct% addiction",
                            MaterialTheme.colorScheme.error,
                            { links.open(GameTarget.Travel) },
                            "Open travel page",
                            icon = ImageVector.vectorResource(R.drawable.ic_addiction),
                        )
                    }
                    status.status?.let {
                        val target = statusPillTarget(status, nowMs)
                        val actionLabel = when (target) {
                            GameTarget.Home, GameTarget.Travel -> "Open travel"
                            GameTarget.HospitalView -> "Open hospital"
                            GameTarget.JailView -> "Open jail"
                            else -> ""
                        }
                        Pill(
                            it,
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            target?.let { resolved -> { links.open(resolved) } },
                            actionLabel,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                ) {
                    Column {
                        Text(
                            Formatting.money(status.money),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.gameLink(
                                { links.open(GameTarget.Bank) },
                                "Open bank",
                                minTouchTarget = 0.dp,
                                shape = RoundedCornerShape(12.dp),
                            ),
                        )
                        Spacer(Modifier.height(2.dp))
                        PointsBalance(status.points, links)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Updated ${Formatting.relative(status.lastUpdated / 1000L, nowMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (refreshing) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                    } else {
                        IconButton(onClick = onRefresh) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The points balance as a muted line under the TC balance (#104): single tap
 * opens the Points Store, double tap the Points Market. One pointerInput
 * drives both gestures (a stacked clickable would swallow the first tap of a
 * double tap); accessibility gets the single tap as the click action and the
 * double tap as a custom action.
 */
@Composable
private fun PointsBalance(points: Long, links: GameLinkHandler) {
    val linksState = rememberUpdatedState(links)
    val scope = rememberCoroutineScope()
    // Press feedback without a pill background: the muted line tints while
    // held AND flashes briefly after release, so a quick tap is acknowledged
    // too (a hold-only tint vanishes before the eye catches it).
    var pressed by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf(false) }
    val contentColor by animateColorAsState(
        targetValue = if (pressed || flash) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "pointsBalanceColor",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = {
                        linksState.value.open(GameTarget.PointsStore)
                        flash = true
                        scope.launch {
                            delay(FLASH_MS)
                            flash = false
                        }
                    },
                    onDoubleTap = {
                        linksState.value.open(GameTarget.PointsMarket)
                        flash = true
                        scope.launch {
                            delay(FLASH_MS)
                            flash = false
                        }
                    },
                )
            }
            .semantics {
                onClick(label = "Open points store") {
                    links.open(GameTarget.PointsStore)
                    true
                }
                customActions = listOf(
                    CustomAccessibilityAction("Open points market") {
                        links.open(GameTarget.PointsMarket)
                        true
                    },
                )
            }
            .padding(vertical = 2.dp),
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_points),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(12.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            "${Formatting.number(points)} points",
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
        )
    }
}

private const val FLASH_MS = 250L

@Composable
private fun Pill(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null,
    onClickLabel: String = "",
    icon: ImageVector? = null,
) {
    val pillShape = RoundedCornerShape(50)
    val backgroundColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
    Box(
        modifier = Modifier
            .background(backgroundColor, pillShape)
            .gameLink(onClick, onClickLabel, minTouchTarget = 0.dp, shape = pillShape),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
            )
        }
    }
}

// --- vitals ---------------------------------------------------------------

@Composable
private fun VitalsCard(
    status: UserStatus,
    elapsedSeconds: Long,
    nowMs: Long,
    scheduleTimer: (label: String, atEpochSeconds: Long, channel: String) -> Unit,
    links: GameLinkHandler,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Energy regen arrives in chunks (Torn adds [GameRules.ENERGY_REGEN_CHUNK]
    // energy at once every chunkSeconds, never point by point); nerve regens
    // point by point, so only energy uses the chunked projection.
    val energy = TimerService.projectedChunks(
        status.energy,
        status.maxEnergy,
        GameRules.ENERGY_REGEN_CHUNK,
        status.energyRegenChunkSeconds,
        elapsedSeconds,
    )
    val nerve = projected(status.nerve, status.maxNerve, status.nerveSecondsPerPoint, elapsedSeconds)
    val energyFill = TimerService.fillAtChunks(
        status.lastUpdated,
        status.energy,
        status.maxEnergy,
        GameRules.ENERGY_REGEN_CHUNK,
        status.energyRegenChunkSeconds,
    )
    val nerveFill = fillAt(status, status.nerve, status.maxNerve, status.nerveSecondsPerPoint)

    // Double-tap a bar to arm a phone timer for the moment it fills. The
    // deadline is anchored to the snapshot (value at [status.lastUpdated]) and
    // recomputed at tap time, so a stale on-screen countdown can't schedule an
    // alarm in the past. [projectedValue] is only used for the "already full"
    // check, since it reflects the bar as it reads right now.
    fun armFillTimer(label: String, projectedValue: Int, max: Int, fillAtEpoch: Long?) {
        if (max <= 0 || projectedValue >= max) {
            Toast.makeText(context, "$label is already full", Toast.LENGTH_SHORT).show()
            return
        }
        val epoch = fillAtEpoch ?: return
        scheduleTimer(label, epoch, TimerService.STATUS_CHANNEL)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            StatBar(
                label = "Energy",
                value = energy,
                max = status.maxEnergy,
                color = EnergyColor,
                fillAt = energyFill,
                nowMs = nowMs,
                onClick = { links.open(GameTarget.Gym) },
                onClickLabel = "Open gym",
                onDoubleTap = {
                    armFillTimer("Energy", projectedValue = energy, max = status.maxEnergy, fillAtEpoch = energyFill)
                },
            )
            StatBar(
                label = "Nerve",
                value = nerve,
                max = status.maxNerve,
                color = NerveColor,
                fillAt = nerveFill,
                nowMs = nowMs,
                onClick = { links.open(GameTarget.Crimes) },
                onClickLabel = "Open crimes",
                onDoubleTap = {
                    armFillTimer("Nerve", projectedValue = nerve, max = status.maxNerve, fillAtEpoch = nerveFill)
                },
            )
            val isTraveling = status.travel?.arrived?.let { it * 1000L > nowMs } == true
            val healthClick: (() -> Unit)? = if (isTraveling) {
                { Toast.makeText(context, "Hospital unavailable while traveling", Toast.LENGTH_SHORT).show() }
            } else {
                { links.open(GameTarget.Hospital) }
            }
            StatBar(
                label = "Health",
                value = status.health,
                max = status.maxHealth,
                color = HealthColor,
                onClick = healthClick,
                onClickLabel = if (isTraveling) "Hospital unavailable while traveling" else "Open hospital",
            )
            StatBar(
                label = "Happy",
                value = status.happy,
                max = status.maxHappy,
                color = HappyColor,
                onClick = { links.open(GameTarget.Items) },
                onClickLabel = "Open items",
            )
        }
    }
}

// --- banners --------------------------------------------------------------

@Composable
private fun DetentionBanner(
    detention: DetentionInfo,
    nowMs: Long,
    links: GameLinkHandler,
    modifier: Modifier = Modifier,
    scheduleTimer: (label: String, atEpochSeconds: Long, channel: String) -> Unit = { _, _, _ -> },
) {
    val onDoubleTap = detention.releaseAt?.let { releaseAt ->
        if (releaseAt * 1000L > nowMs) {
            val label = if (detention.kind == DetentionKind.HOSPITAL) "Hospital release" else "Jail release"
            {
                scheduleTimer(label, releaseAt, TimerService.STATUS_CHANNEL)
            }
        } else {
            null
        }
    }
    val onSingleTap: (() -> Unit)? = when (detention.kind) {
        DetentionKind.HOSPITAL -> { links.open(GameTarget.HospitalView) }
        DetentionKind.JAIL -> { links.open(GameTarget.JailView) }
        else -> null
    } as (() -> Unit)?
    val onSingleTapLabel = when (detention.kind) {
        DetentionKind.HOSPITAL -> "Open hospital"
        DetentionKind.JAIL -> "Open jail"
        else -> ""
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .let { base ->
                if (onSingleTap != null || onDoubleTap != null) {
                    base.pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onSingleTap?.invoke() },
                            onDoubleTap = { onDoubleTap?.invoke() },
                        )
                    }
                } else {
                    base
                }
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
        ),
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .gameLink(onSingleTap, onSingleTapLabel),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    if (detention.kind == DetentionKind.HOSPITAL) "In hospital" else "In jail",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(detention.status, style = MaterialTheme.typography.bodyMedium)
                detention.releaseAt?.let { releaseAt ->
                    Formatting.countdownFrom(releaseAt, nowMs)?.let { left ->
                        Text(
                            "Released in $left · ${Formatting.dateTime(releaseAt, nowMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.30f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            TextButton(onClick = onRetry) { Text("Retry") }
        }
    }
}

// --- local projection -----------------------------------------------------

/**
 * Bar value projected from the snapshot: the API only reports the value at
 * fetch time, but regen is deterministic (`secondsPerPoint`). Displaying the
 * projection makes the bar visibly fill (and the wave stop) without extra calls.
 */
private fun projected(value: Int, max: Int, secondsPerPoint: Int, elapsedSeconds: Long): Int {
    if (max <= 0 || value >= max || secondsPerPoint <= 0) return value
    val gained = elapsedSeconds / secondsPerPoint
    return (value + gained).coerceAtMost(max.toLong()).toInt()
}

/** Epoch seconds when a bar fills, anchored to the snapshot (not to `now`). */
private fun fillAt(status: UserStatus, value: Int, max: Int, secondsPerPoint: Int): Long? {
    if (max <= 0 || value >= max || secondsPerPoint <= 0) return null
    val missing = (max - value).toLong()
    return status.lastUpdated / 1000L + missing * secondsPerPoint
}

private fun hasActiveCountdown(status: UserStatus, nowMs: Long): Boolean {
    val elapsed = ((nowMs - status.lastUpdated) / 1000L).coerceAtLeast(0L)
    val energy = TimerService.projectedChunks(
        status.energy,
        status.maxEnergy,
        GameRules.ENERGY_REGEN_CHUNK,
        status.energyRegenChunkSeconds,
        elapsed,
    )
    val nerve = projected(status.nerve, status.maxNerve, status.nerveSecondsPerPoint, elapsed)
    fun future(epoch: Long?) = epoch != null && epoch * 1000L > nowMs
    return energy < status.maxEnergy ||
        nerve < status.maxNerve ||
        future(status.travel?.arrived) ||
        future(status.cooldowns?.drugUntil) ||
        future(status.education?.until) ||
        future(status.organizedCrime?.readyAt) ||
        future(status.organizedCrime?.expiresAt) ||
        future(status.war?.start) ||
        future(status.war?.end) ||
        future(status.bank?.until)
}

@Composable
private fun rememberViewModel(container: ServiceContainer) =
    viewModel {
        StatusViewModel(container)
    }
