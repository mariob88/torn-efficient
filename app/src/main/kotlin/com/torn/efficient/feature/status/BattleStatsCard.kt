package com.torn.efficient.feature.status

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.BattleStat
import com.torn.efficient.core.model.BattleStats
import com.torn.efficient.core.model.HofInfo
import com.torn.efficient.ui.browser.GameLinkHandler
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.theme.BattleColor

/**
 * Battle-stats block: the four stats as 2×2 tiles with their live modifier and
 * a mini comparison bar (there is no time-series endpoint, so the "progression
 * graph" is the spec's battle-stats-only fallback), plus hall-of-fame counts.
 */
@Composable
fun BattleStatsCard(
    stats: BattleStats,
    hof: HofInfo?,
    modifier: Modifier = Modifier,
    links: GameLinkHandler,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
        ),
    ) {
        Column(Modifier.padding(18.dp)) {
            // Only the stats section is tappable (to the gym); the hall-of-fame
            // block below keeps its own link and must not light up with it.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Open gym", onClick = { links.open(GameTarget.Gym) }),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = BattleColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Battle stats", style = MaterialTheme.typography.titleMedium, color = BattleColor)
                    Spacer(Modifier.weight(1f))
                    Text(Formatting.number(stats.total), style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(14.dp))

                val max = stats.all().maxOf { it.value }.coerceAtLeast(1L)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Strength", stats.strength, max, Modifier.weight(1f))
                    StatTile("Defense", stats.defense, max, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Speed", stats.speed, max, Modifier.weight(1f))
                    StatTile("Dexterity", stats.dexterity, max, Modifier.weight(1f))
                }
            }

            hof?.let {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = "Open Hall of Fame", onClick = { links.open(GameTarget.HallOfFame) })
                        .padding(horizontal = 6.dp),
                ) {
                    Text(
                        "Hall of fame",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${Formatting.number(it.attacks)} attacks · " +
                            "${Formatting.number(it.defends)} defends",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val positions = listOfNotNull(
                    it.battleStatsPosition?.let { rank -> "Battle stats #${Formatting.number(rank)}" },
                    it.rankPosition?.let { rank -> "Rank #${Formatting.number(rank)}" },
                    it.levelPosition?.let { rank -> "Level #${Formatting.number(rank)}" },
                )
                if (positions.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        positions.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    stat: BattleStat,
    max: Long,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            if (stat.modifier != 0) ModifierBadge(stat.modifier)
        }
        Spacer(Modifier.height(4.dp))
        Text(Formatting.number(stat.value), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth((stat.value.toFloat() / max).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(BattleColor),
            )
        }
    }
}

@Composable
private fun ModifierBadge(modifier: Int) {
    val positive = modifier > 0
    val color = if (positive) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error
    Text(
        text = (if (positive) "+" else "") + "$modifier%",
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}
