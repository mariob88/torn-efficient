package com.torn.efficient.feature.status

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.EstimateSource
import com.torn.efficient.core.model.FactionInfo
import com.torn.efficient.core.model.MemberStatusKind
import com.torn.efficient.core.model.PlayerEstimate
import com.torn.efficient.core.model.PlayerScout
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.model.WarChain
import com.torn.efficient.core.model.WarDetail
import com.torn.efficient.core.model.WarInfo
import com.torn.efficient.core.model.WarMember
import com.torn.efficient.core.model.onlineCount
import com.torn.efficient.core.model.scoreFraction
import com.torn.efficient.core.model.statusKind
import com.torn.efficient.core.model.warSorted
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.browser.openExternalUrl
import com.torn.efficient.ui.components.FfBadge
import com.torn.efficient.ui.rememberAnimationsEnabled
import com.torn.efficient.ui.theme.EnemyFactionColor
import com.torn.efficient.ui.theme.FactionColor
import com.torn.efficient.ui.theme.HealthColor
import com.torn.efficient.ui.theme.HospitalColor
import com.torn.efficient.ui.theme.JailColor
import com.torn.efficient.ui.theme.SystemColor
import com.torn.efficient.ui.theme.TimerColor
import com.torn.efficient.ui.theme.TravelColor
import java.util.Locale

/**
 * The floating faction-war window opened from the Faction card.
 *
 * It is composed only while open (zero cost when closed). Live detail lives in
 * [FactionWarViewModel]; [nowMs] is the screen's single ticking clock, so the
 * window adds no extra ticker.
 */
@Composable
fun FactionWarWindow(
    status: UserStatus,
    container: ServiceContainer,
    nowMs: Long,
    onClose: () -> Unit,
) {
    val faction = status.faction ?: return
    val vm: FactionWarViewModel = viewModel { FactionWarViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(faction.id) {
        vm.open(faction.id, status.war)
    }

    val detail = state.detail
    val war = detail?.war ?: status.war
    val nowSeconds = nowMs / 1000L
    val scheduled = war?.start?.let { it > nowSeconds } == true
    val running = war != null && war.end == null && !scheduled

    Dialog(
        onDismissRequest = {
            vm.close()
            onClose()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = true,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.90f)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                WarHeader(
                    faction = faction,
                    war = war,
                    loading = state.loading,
                    onRefresh = vm::refresh,
                    onClose = {
                        vm.close()
                        onClose()
                    },
                )

                if (war != null && scheduled) {
                    Spacer(Modifier.height(10.dp))
                    ScheduledBanner(war = war, nowMs = nowMs)
                }

                if (detail == null && state.loading) {
                    Spacer(Modifier.height(14.dp))
                    SkeletonContent()
                } else if (detail == null && state.error != null) {
                    Spacer(Modifier.height(14.dp))
                    ErrorRow(message = state.error ?: "Couldn't load", onRetry = vm::refresh)
                } else if (detail != null) {
                    Spacer(Modifier.height(12.dp))
                    if (running) {
                        WarScoreBars(
                            war = detail.war ?: war,
                            detail = detail,
                        )
                        Spacer(Modifier.height(14.dp))
                        WarChains(detail = detail, war = detail.war ?: war, nowMs = nowMs)
                    } else {
                        ChainPanel(
                            label = "Our chain",
                            chain = detail.ourSide.chain ?: war?.let {
                                WarChain(current = it.ourChain, max = 0)
                            },
                            best = detail.ourSide.bestChain,
                            color = FactionColor,
                            fetchedAt = detail.fetchedAt,
                            nowMs = nowMs,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    if (running) {
                        WarMemberColumns(
                            detail = detail,
                            nowMs = nowMs,
                            onMemberClick = vm::scout,
                            onRetry = vm::refresh,
                            ffEstimates = state.ffEstimates,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    } else {
                        SingleMemberColumn(
                            detail = detail,
                            nowMs = nowMs,
                            onMemberClick = vm::scout,
                            ffEstimates = state.ffEstimates,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    }
                }

                if (state.error != null && detail != null) {
                    Spacer(Modifier.height(8.dp))
                    ErrorRow(message = state.error ?: "Couldn't refresh", onRetry = vm::refresh)
                }
            }
        }
    }

    // Second dialog on top of the window; instant member data, enriched profile.
    state.scoutMember?.let { member ->
        PlayerScoutDialog(
            member = member,
            scout = state.scout,
            loading = state.scoutLoading,
            error = state.scoutError,
            factionLabel = factionTag(faction),
            ffEstimate = state.ffEstimates[member.id],
            nowMs = nowMs,
            onRetry = vm::retryScout,
            onClose = vm::dismissScout,
        )
    }
}

// --- header ---------------------------------------------------------------

@Composable
private fun WarHeader(
    faction: FactionInfo,
    war: WarInfo?,
    loading: Boolean,
    onRefresh: () -> Unit,
    onClose: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (war == null) "FACTION" else "FACTION WAR",
                style = MaterialTheme.typography.labelMedium,
                color = FactionColor,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh war data",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close faction window",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            faction.name,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            buildString {
                faction.tag?.let { append("[$it]") }
                val enemy = war?.opponentName
                if (enemy != null) {
                    if (isNotEmpty()) append(" · ")
                    append("vs ")
                    war.opponentTag?.let { append("[$it] ") }
                    append(enemy)
                } else {
                    faction.position?.let {
                        if (isNotEmpty()) append(" · ")
                        append(it)
                    }
                }
                if (isBlank()) append("Member")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        val ruleParts = buildList {
            war?.target?.let { add("Target ${Formatting.number(it)}") }
            war?.mode?.let { add(it) }
            addAll(war?.rules.orEmpty())
        }
        Text(
            if (ruleParts.isEmpty()) "No active ranked war" else ruleParts.joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ScheduledBanner(war: WarInfo, nowMs: Long) {
    val countdown = Formatting.countdownFrom(war.start, nowMs) ?: "soon"
    Text(
        "Ranked war vs ${war.opponentName ?: "the enemy"} starts in $countdown",
        style = MaterialTheme.typography.labelMedium,
        color = FactionColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(FactionColor.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

// --- score bars -----------------------------------------------------------

@Composable
private fun WarScoreBars(war: WarInfo, detail: WarDetail) {
    WarScoreBar(
        label = detail.ourSide.tag ?: "Us",
        sideName = "Our",
        score = war.ourScore,
        target = war.target,
        color = FactionColor,
    )
    Spacer(Modifier.height(10.dp))
    WarScoreBar(
        label = war.opponentTag ?: "Enemy",
        sideName = "Enemy",
        score = war.theirScore,
        target = war.target,
        color = EnemyFactionColor,
    )
}

@Composable
private fun WarScoreBar(
    label: String,
    sideName: String,
    score: Long,
    target: Long?,
    color: Color,
) {
    val fraction = scoreFraction(score, target)
    val animationsEnabled = rememberAnimationsEnabled()
    val animatedFill = animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "warScore",
    )
    // The looping shimmer only exists while the score is below the target.
    val shimmer: State<Float>? = if (animationsEnabled && fraction > 0f && fraction < 1f) {
        val transition = rememberInfiniteTransition(label = "warShimmer")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "warShimmerPhase",
        )
    } else {
        null
    }
    val percent = (fraction * 100).toInt()
    val track = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    val targetText = target?.let { " of ${Formatting.number(it)}" } ?: ""

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "${Formatting.number(score)}$targetText",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "$percent%",
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(percent = 50))
                .semantics {
                    contentDescription =
                        "$sideName score ${Formatting.number(score)}$targetText, $percent percent"
                },
        ) {
            // Draw-only reads: no recomposition or layout per animation frame.
            val fillFraction = if (animationsEnabled) animatedFill.value else fraction
            val radius = CornerRadius(size.height / 2f)
            drawRoundRect(color = track, cornerRadius = radius)

            val fillWidth = size.width * fillFraction
            if (fillWidth <= 0f) return@Canvas
            drawRoundRect(
                color = color,
                size = Size(fillWidth, size.height),
                cornerRadius = radius,
            )

            val phase = shimmer?.value ?: 0f
            if (shimmer != null) {
                clipRect(right = fillWidth) {
                    val band = size.width * 0.28f
                    val bandX = -band + phase * (fillWidth + band)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.32f),
                                Color.Transparent,
                            ),
                            startX = bandX,
                            endX = bandX + band,
                        ),
                    )
                }
            }
        }
        if (fraction >= 1f) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Target reached",
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

// --- chains ---------------------------------------------------------------

@Composable
private fun WarChains(detail: WarDetail, war: WarInfo?, nowMs: Long) {
    Row(Modifier.fillMaxWidth()) {
        ChainPanel(
            label = "Our chain",
            chain = detail.ourSide.chain ?: war?.let { WarChain(current = it.ourChain, max = 0) },
            best = detail.ourSide.bestChain,
            color = FactionColor,
            fetchedAt = detail.fetchedAt,
            nowMs = nowMs,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(14.dp))
        ChainPanel(
            label = "Enemy chain",
            chain = detail.enemySide?.chain ?: war?.let { WarChain(current = it.theirChain, max = 0) },
            best = detail.enemySide?.bestChain,
            color = EnemyFactionColor,
            fetchedAt = detail.fetchedAt,
            nowMs = nowMs,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ChainPanel(
    label: String,
    chain: WarChain?,
    best: Int?,
    color: Color,
    fetchedAt: Long,
    nowMs: Long,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            chain?.modifier?.takeIf { it != 1.0 }?.let { ModifierChip(it, color) }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                chain?.current?.toString() ?: "—",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = color,
            )
            best?.let {
                Spacer(Modifier.width(6.dp))
                Text(
                    "best ${Formatting.number(it)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        ChainTrack(chain, color)
        Spacer(Modifier.height(4.dp))
        Text(
            chainCountdown(chain, fetchedAt, nowMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ChainTrack(chain: WarChain?, color: Color) {
    val fraction =
        if (chain != null && chain.max > 0) {
            (chain.current.toFloat() / chain.max.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(color),
            )
        }
    }
}

private fun chainCountdown(chain: WarChain?, fetchedAt: Long, nowMs: Long): String {
    val timeout = chain?.timeoutSeconds?.takeIf { it > 0 } ?: return "no chain"
    val elapsedSeconds = ((nowMs - fetchedAt) / 1000L).coerceAtLeast(0L)
    val remaining = (timeout - elapsedSeconds).coerceAtLeast(0L)
    return if (remaining > 0L) "breaks in ${Formatting.duration(remaining)}" else "no chain"
}

@Composable
private fun ModifierChip(modifier: Double, color: Color) {
    Text(
        String.format(Locale.US, "×%.1f", modifier),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

// --- member columns -------------------------------------------------------

@Composable
private fun WarMemberColumns(
    detail: WarDetail,
    nowMs: Long,
    onMemberClick: (WarMember) -> Unit,
    onRetry: () -> Unit,
    ffEstimates: Map<Long, PlayerEstimate> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    val ourTag = detail.ourSide.tag ?: "Us"
    val enemyTag = detail.war?.opponentTag ?: detail.enemySide?.tag ?: "Enemy"
    Row(modifier) {
        MemberColumn(
            title = "$ourTag · ${detail.ourMembers.size} members · " +
                "${onlineCount(detail.ourMembers)} on",
            members = detail.ourMembers,
            showLevel = false,
            accent = FactionColor,
            nowMs = nowMs,
            ffEstimates = ffEstimates,
            onMemberClick = onMemberClick,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        Spacer(Modifier.width(10.dp))
        if (detail.enemySide == null) {
            EnemyUnavailable(onRetry = onRetry, modifier = Modifier.weight(1f))
        } else {
            MemberColumn(
                title = "$enemyTag · ${detail.enemyMembers.size} members · " +
                    "${onlineCount(detail.enemyMembers)} on",
                members = detail.enemyMembers,
                showLevel = false,
                accent = EnemyFactionColor,
                nowMs = nowMs,
                ffEstimates = ffEstimates,
                onMemberClick = onMemberClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun SingleMemberColumn(
    detail: WarDetail,
    nowMs: Long,
    onMemberClick: (WarMember) -> Unit,
    ffEstimates: Map<Long, PlayerEstimate> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    val tag = detail.ourSide.tag ?: "Faction"
    MemberColumn(
        title = "$tag · ${detail.ourMembers.size} members · " +
            "${onlineCount(detail.ourMembers)} online",
        members = detail.ourMembers,
        showLevel = true,
        accent = FactionColor,
        nowMs = nowMs,
        ffEstimates = ffEstimates,
        onMemberClick = onMemberClick,
        modifier = modifier.fillMaxHeight(),
    )
}

@Composable
private fun MemberColumn(
    title: String,
    members: List<WarMember>,
    showLevel: Boolean,
    accent: Color,
    nowMs: Long,
    onMemberClick: (WarMember) -> Unit,
    ffEstimates: Map<Long, PlayerEstimate> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    // Stats-sort mode (ADR-009): order by the third-party battle-stat
    // estimate (desc) instead of the status ranking. Per-column state.
    var statsSort by rememberSaveable { mutableStateOf(false) }
    val sorted = remember(members, statsSort, ffEstimates) {
        members.warSorted(
            statsSort = statsSort,
            statsOf = { ffEstimates[it.id]?.bsEstimate },
        )
    }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (members.any { ffEstimates[it.id]?.bsEstimate != null }) {
                FilterChip(
                    selected = statsSort,
                    onClick = { statsSort = !statsSort },
                    label = { Text("By stats", style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
        if (sorted.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "No members to show",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(sorted, key = { it.id }) { member ->
                    MemberRow(
                        member = member,
                        showLevel = showLevel,
                        ffEstimate = ffEstimates[member.id],
                        nowMs = nowMs,
                        onClick = onMemberClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun EnemyUnavailable(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            "Enemy unavailable",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onRetry) { Text("Retry") }
    }
}

@Composable
private fun MemberRow(
    member: WarMember,
    showLevel: Boolean,
    ffEstimate: PlayerEstimate?,
    nowMs: Long,
    onClick: (WarMember) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick(member) }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(member = member, nowMs = nowMs)
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    member.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (member.isRevivable) {
                    Spacer(Modifier.width(4.dp))
                    ReviveBadge()
                }
                if (member.hasEarlyDischarge) {
                    Spacer(Modifier.width(4.dp))
                    EarlyDischargePill()
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    memberSecondLine(member, showLevel, nowMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                ffEstimate?.let { estimate ->
                    FfBadge(estimate, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun StatusDot(member: WarMember, nowMs: Long) {
    val (color, description) = statusDot(member, nowMs)
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = description },
    )
}

@Composable
private fun ReviveBadge() {
    Icon(
        imageVector = Icons.Filled.Favorite,
        contentDescription = "Revivable",
        tint = HealthColor,
        modifier = Modifier.size(14.dp),
    )
}

@Composable
private fun EarlyDischargePill() {
    Text(
        "ED",
        style = MaterialTheme.typography.labelSmall,
        color = TimerColor,
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(TimerColor.copy(alpha = 0.16f))
            .padding(horizontal = 4.dp, vertical = 1.dp)
            .semantics { contentDescription = "Early discharge available" },
    )
}

private fun statusDot(member: WarMember, nowMs: Long): Pair<Color, String> =
    when (member.statusKind()) {
        MemberStatusKind.HOSPITAL -> {
            val left = Formatting.countdownFrom(member.statusUntil, nowMs)
            HospitalColor to (if (left != null) "Hospital, $left" else "Hospital")
        }

        MemberStatusKind.JAIL -> {
            val left = Formatting.countdownFrom(member.statusUntil, nowMs)
            JailColor to (if (left != null) "Jail, $left" else "Jail")
        }

        MemberStatusKind.TRAVELING -> TravelColor to (member.statusState ?: "Traveling")
        MemberStatusKind.ONLINE -> HealthColor to "Online"
        MemberStatusKind.IDLE -> TimerColor to "Idle"
        MemberStatusKind.OFFLINE -> SystemColor to "Offline"
        MemberStatusKind.OTHER -> SystemColor to (member.statusState ?: "Unknown")
    }

/**
 * Second line of a member row: status/level/position/last action. The
 * third-party FairFight estimate renders as the [FfBadge] box next to it
 * (ADR-009), not as text here. Internal for unit tests.
 */
internal fun memberSecondLine(
    member: WarMember,
    showLevel: Boolean,
    nowMs: Long,
): String {
    val status = statusShort(member, nowMs)
    val last = lastAction(member, nowMs)
    return if (showLevel) {
        val level = member.level?.let { "Lvl $it" } ?: "Lvl —"
        if (member.statusKind() == MemberStatusKind.HOSPITAL) {
            "$level · $status"
        } else {
            "$level · ${member.position ?: "Member"} · $last"
        }
    } else {
        "$status · $last"
    }
}

private fun statusShort(member: WarMember, nowMs: Long): String = when (member.statusKind()) {
    MemberStatusKind.HOSPITAL ->
        Formatting.countdownFrom(member.statusUntil, nowMs)?.let { "Hospital $it" } ?: "Hospital"

    MemberStatusKind.JAIL ->
        Formatting.countdownFrom(member.statusUntil, nowMs)?.let { "Jail $it" } ?: "Jail"

    MemberStatusKind.TRAVELING -> member.statusState ?: "Traveling"
    MemberStatusKind.OTHER -> member.statusState ?: "Okay"
    else -> "Okay"
}

private fun lastAction(member: WarMember, nowMs: Long): String =
    member.lastActionAt?.let { Formatting.relative(it, nowMs) }
        ?: member.lastActionRelative
        ?: "—"

// --- player scout ---------------------------------------------------------

@Composable
private fun PlayerScoutDialog(
    member: WarMember,
    scout: PlayerScout?,
    loading: Boolean,
    error: String?,
    factionLabel: String,
    ffEstimate: PlayerEstimate?,
    nowMs: Long,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onClose) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            member.name,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            scoutSubtitle(scout, member, factionLabel),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "Lvl ${member.level ?: scout?.level ?: "—"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close player scout",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(member = member, nowMs = nowMs)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${statusDot(member, nowMs).second} · ${lastAction(member, nowMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                Spacer(Modifier.height(8.dp))

                member.daysInFaction?.let {
                    ScoutRow("Days in faction", Formatting.number(it))
                }
                val lifeText = scout?.let { s ->
                    if (s.lifeCurrent != null && s.lifeMax != null) {
                        "${Formatting.number(s.lifeCurrent)} / ${Formatting.number(s.lifeMax)}"
                    } else {
                        "—"
                    }
                } ?: "—"
                ScoutRow("Age", scout?.ageDays?.let { "${Formatting.number(it)}d" } ?: "—")
                ScoutRow("Revivable", if (member.isRevivable) "Yes" else "No")
                ScoutRow("Life", lifeText)
                ScoutRow("Awards", scout?.awards?.let { Formatting.number(it) } ?: "—")
                ScoutRow(
                    "Friends / Enemies",
                    if (scout?.friends != null || scout?.enemies != null) {
                        "${scout?.friends ?: "—"} / ${scout?.enemies ?: "—"}"
                    } else {
                        "—"
                    },
                )

                // Third-party battle-stat estimates (ADR-009). Only present after
                // the opt-in; blank entries are hidden rather than shown as dashes.
                ffEstimate?.takeIf { !it.isBlank }?.let { ff ->
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "FFScouter estimates · ffscouter.com",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { openExternalUrl(context, "https://ffscouter.com") }
                            .padding(vertical = 2.dp),
                    )
                    ScoutRow(
                        "Battle stat",
                        ff.bsEstimateHuman
                            ?: ff.bsEstimate?.let { Formatting.number(it) }
                            ?: "—",
                    )
                    ScoutRow(
                        "FairFight",
                        ff.fairFight?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                    )
                    if (ff.source != EstimateSource.UNKNOWN) {
                        ScoutRow("Source", ff.source.label)
                    }
                    ff.updatedAt?.let {
                        ScoutRow("Updated", Formatting.relative(it, nowMs))
                    }
                    ff.distributionHuman?.let { ScoutRow("Distribution", it) }
                }

                if (loading) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Couldn't load profile",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = onRetry) { Text("Retry") }
                    }
                }
            }
        }
    }
}

private fun scoutSubtitle(scout: PlayerScout?, member: WarMember, factionLabel: String): String {
    val parts = listOfNotNull(scout?.rank?.takeIf { it.isNotBlank() }, scout?.title?.takeIf { it.isNotBlank() }, factionLabel)
    return parts.joinToString(" · ").ifBlank { member.position ?: "Member" }
}

@Composable
private fun ScoutRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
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
            fontWeight = FontWeight.Medium,
        )
    }
}

// --- states ---------------------------------------------------------------

@Composable
private fun SkeletonContent() {
    val color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(10.dp))
        repeat(2) {
            Box(
                Modifier
                    .fillMaxWidth(0.7f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(color),
            )
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(16.dp))
        repeat(6) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(color),
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ErrorRow(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry) { Text("Retry") }
    }
}

private fun factionTag(faction: FactionInfo): String =
    buildString {
        append(faction.name)
        faction.tag?.let { append(" [$it]") }
    }
