package com.torn.efficient.feature.events

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.theme.BankColor
import com.torn.efficient.ui.theme.BattleColor
import com.torn.efficient.ui.theme.CombatColor
import com.torn.efficient.ui.theme.FactionColor
import com.torn.efficient.ui.theme.HospitalColor
import com.torn.efficient.ui.theme.JailColor
import com.torn.efficient.ui.theme.JobColor
import com.torn.efficient.ui.theme.SystemColor
import com.torn.efficient.ui.theme.TimerColor
import com.torn.efficient.ui.theme.TravelColor

/** Icon + accent color for a category, as rendered in [EventCard]. */
internal data class EventCategoryStyle(
    val icon: ImageVector,
    val color: Color,
)

/**
 * Category → icon/color mapping. Kept in the card file because it needs
 * Compose types; the mapping itself is part of the events spec.
 */
internal fun EventCategory.style(): EventCategoryStyle = when (this) {
    EventCategory.COMBAT -> EventCategoryStyle(Icons.Filled.Warning, CombatColor)
    EventCategory.HOSPITAL -> EventCategoryStyle(Icons.Filled.Favorite, HospitalColor)
    EventCategory.JAIL -> EventCategoryStyle(Icons.Filled.Lock, JailColor)
    EventCategory.TRAVEL -> EventCategoryStyle(Icons.Filled.Send, TravelColor)
    EventCategory.MONEY -> EventCategoryStyle(Icons.Filled.AddCircle, BankColor)
    EventCategory.ITEMS -> EventCategoryStyle(Icons.Filled.ShoppingCart, JobColor)
    EventCategory.JOB -> EventCategoryStyle(Icons.Filled.Build, JobColor)
    EventCategory.EDUCATION -> EventCategoryStyle(Icons.Filled.Create, BattleColor)
    EventCategory.FACTION -> EventCategoryStyle(Icons.Filled.Person, FactionColor)
    EventCategory.CRIME -> EventCategoryStyle(Icons.Filled.Search, TimerColor)
    EventCategory.SYSTEM, EventCategory.OTHER ->
        EventCategoryStyle(Icons.Filled.Info, SystemColor)
}

private val MONEY_SPAN = Regex("""\$[\d,]+(?:\.\d+)?""")

/** Bold and tint every `$amount` span; the rest of the text is untouched. */
internal fun highlightAmounts(text: String, color: Color): AnnotatedString =
    buildAnnotatedString {
        var cursor = 0
        MONEY_SPAN.findAll(text).forEach { match ->
            append(text.substring(cursor, match.range.first))
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) {
                append(match.value)
            }
            cursor = match.range.last + 1
        }
        append(text.substring(cursor))
    }

/**
 * One formatted event card: category chip + time row, cleaned text (3-line
 * collapse with "Show more") and money highlights in the category accent.
 *
 * [animateEntrance] plays the first-load fade/slide (staggered by
 * [staggerIndex]); afterwards the list's `animateItem` drives all motion.
 * The caller's [modifier] (carrying `animateItem`) is applied to the
 * outermost node in both branches.
 */
@Composable
internal fun EventCard(
    event: TornEvent,
    nowMs: Long,
    animateEntrance: Boolean,
    staggerIndex: Int,
    modifier: Modifier = Modifier,
) {
    if (animateEntrance) {
        // Remembered per card: the target flips to true immediately, so the
        // enter animation runs exactly once when the card first lays out.
        val transition = remember(event.id) {
            MutableTransitionState(false).apply { targetState = true }
        }
        // Cap the stagger so lower cards are not delayed too long.
        val stagger = minOf(staggerIndex, 6) * 35
        AnimatedVisibility(
            visibleState = transition,
            enter = fadeIn(tween(220, delayMillis = stagger)) +
                slideInVertically(tween(280, delayMillis = stagger)) { h -> h / 4 },
            modifier = modifier,
        ) {
            EventCardContent(event = event, nowMs = nowMs)
        }
    } else {
        EventCardContent(event = event, nowMs = nowMs, modifier = modifier)
    }
}

@Composable
private fun EventCardContent(
    event: TornEvent,
    nowMs: Long,
    modifier: Modifier = Modifier,
) {
    val clean = remember(event.id, event.text) { cleanEventText(event.text) }
    val category = remember(clean) { inferCategory(clean) }
    val style = category.style()
    val text = remember(clean, style.color) { highlightAmounts(clean, style.color) }
    var expanded by rememberSaveable(event.id) { mutableStateOf(false) }
    // Latched: once the collapsed text overflows, the toggle stays available
    // (re-layout after expanding would otherwise clear it).
    var hasOverflow by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Category chip: the color is the primary visual cue.
                Row(
                    modifier = Modifier
                        .background(style.color.copy(alpha = 0.14f), shape = CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = style.icon,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = style.color,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = style.color,
                    )
                }
                Text(
                    text = "${Formatting.clock(event.timestamp)} · ${Formatting.relative(event.timestamp, nowMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (result.hasVisualOverflow) hasOverflow = true
                },
            )
            if (hasOverflow) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(
                        text = if (expanded) "Show less" else "Show more",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}
