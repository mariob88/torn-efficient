package com.torn.efficient.feature.events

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
import androidx.compose.ui.draw.alpha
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
 * One formatted event card: category chip, relative time and a precise
 * timestamp chip, cleaned text with money highlights in the category accent.
 *
 * @param interactive front card of the deck — "Show more" available; back
 *   cards are static 3-line previews.
 */
@Composable
internal fun EventCard(
    event: TornEvent,
    nowMs: Long,
    interactive: Boolean = true,
    contentAlpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val clean = remember(event.id, event.text) { cleanEventText(event.text) }
    val category = remember(clean) { inferCategory(clean) }
    val style = category.style()
    val text = remember(clean, style.color) { highlightAmounts(clean, style.color) }
    var expanded by rememberSaveable(event.id) { mutableStateOf(false) }
    // Latched: once the collapsed text overflows, the toggle stays available
    // (re-layout after expanding would otherwise clear it).
    var hasOverflow by remember(event.id) { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
        ),
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .alpha(contentAlpha),
        ) {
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
                    text = Formatting.relative(event.timestamp, nowMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            // Precise timestamp chip (replaces the old day-group header).
            Text(
                text = Formatting.dateTime(event.timestamp, nowMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = if (interactive && expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (result.hasVisualOverflow) hasOverflow = true
                },
            )
            if (interactive && hasOverflow) {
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
