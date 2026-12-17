package com.torn.efficient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.FfBand
import com.torn.efficient.core.model.PlayerEstimate
import com.torn.efficient.core.model.fairFightBand
import com.torn.efficient.ui.Formatting
import java.util.Locale

// Band colors for the FairFight badge (ADR-009): blue = easy target, red =
// think twice. Deliberately vivid so the badge reads as a status light.
private val FfBlue = Color(0xFF42A5F5)
private val FfGreen = Color(0xFF66BB6A)
private val FfOrange = Color(0xFFFFA000)
private val FfRed = Color(0xFFEF5350)

// Near-black ink for the badge label. White text on the vivid mid-tone band
// colors above is low-contrast (~2.6:1 on blue); dark ink keeps every band
// at 6:1+ against the label.
private val FfInk = Color(0xFF14161A)

// Two entries per band: Brush.linearGradient requires at least two colors,
// so the solid bands repeat their single color.
private fun FfBand.gradient(): List<Color> = when (this) {
    FfBand.LOW -> listOf(FfBlue, FfBlue)
    FfBand.FAIR -> listOf(FfBlue, FfGreen)
    FfBand.MODERATE -> listOf(FfGreen, FfOrange)
    FfBand.HIGH -> listOf(FfOrange, FfRed)
    FfBand.EXTREME -> listOf(FfRed, FfRed)
}

/**
 * Small gradient box showing a player's estimated total battle stats — the
 * abbreviated [PlayerEstimate.bsEstimate] (e.g. "1.4M"), falling back to the
 * FairFight ratio when no stat estimate exists. The gradient band encodes the
 * FairFight ratio: <1.5 blue · 1.5–3 blue→green · 3–4 green→orange · 4–5
 * orange→red · >5 red.
 *
 * Renders nothing while the ratio is unknown, so rows never change layout
 * when the opt-in feature is off or a player is uncovered (ADR-009).
 */
@Composable
fun FfBadge(estimate: PlayerEstimate?, modifier: Modifier = Modifier) {
    val fairFight = estimate?.fairFight ?: return
    val band = fairFightBand(fairFight) ?: return
    val label = estimate.bsEstimate?.let { Formatting.abbreviateStats(it) }
        ?: String.format(Locale.US, "FF %.2f", fairFight)
    val ratio = String.format(Locale.US, "%.2f", fairFight)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Brush.linearGradient(band.gradient()))
            .padding(horizontal = 5.dp, vertical = 1.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "FairFight $ratio, estimated battle stats $label"
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = FfInk,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}