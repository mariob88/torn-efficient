package com.torn.efficient.feature.events

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.ForumThread
import com.torn.efficient.ui.browser.GameLinkHandler
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.Formatting

/** Format large numbers with k/m suffix. */
private fun formatLong(n: Long): String = when {
    n >= 1_000_000 -> "${n / 1_000_000}.${n / 100_000 % 10}M"
    n >= 1_000 -> "${n / 1_000}.${n / 1_000 % 10}k"
    else -> n.toString()
}

/** Tiny pill badge for sticky/locked tags. */
@Composable
private fun BadgeChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** Icon + accent color for a forum thread type. */
private data class ForumThreadStyle(
    val icon: ImageVector,
    val color: Color,
)

/** Category → icon/color mapping for forum threads. */
@Composable
private fun ForumThread.style(): ForumThreadStyle = ForumThreadStyle(
    icon = Icons.Filled.Person,
    color = MaterialTheme.colorScheme.primary,
)

/**
 * One forum thread card: title, author, stats row (replies, views, rating).
 * Mirrors the EventCard styling for visual consistency in the Events tab.
 * Tap = native reader (unchanged); long-press = open in Torn browser.
 */
@Composable
internal fun ForumThreadCard(
    thread: ForumThread,
    nowMs: Long,
    onClick: () -> Unit,
    links: GameLinkHandler,
    contentAlpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val style = thread.style()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { links.open(GameTarget.ForumThread(thread.id.toInt())) },
                )
            },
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
            // Title
            Text(
                text = thread.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 2.dp),
            )

            Spacer(Modifier.height(8.dp))

            // Author + created date row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                thread.author?.username?.let { username ->
                    Text(
                        text = username,
                        style = MaterialTheme.typography.labelMedium,
                        color = style.color,
                    )
                }

                thread.firstPostTime?.let { t ->
                    Text(
                        text = Formatting.dateTime(t, nowMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Stats row: replies · views · rating
            val stats = buildList {
                thread.replyCount?.let { if (it > 0) add("💬 $it") }
                thread.viewCount?.let { if (it > 0) add("👁 ${formatLong(it)}") }
                thread.rating?.let { if (it != 0) add("⭐ $it") }
            }.joinToString(" · ")

            if (stats.isNotEmpty()) {
                Text(
                    text = stats,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Sticky/locked badges
            val badges = buildList {
                if (thread.isSticky == true) add("Sticky")
                if (thread.isLocked == true) add("Locked")
            }
            if (badges.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    badges.forEach { badge ->
                        BadgeChip(badge)
                    }
                }
            }
        }
    }
}
