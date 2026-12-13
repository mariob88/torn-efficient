package com.torn.efficient.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * Clickable modifier for game links: minimum touch target (48dp), rounded clip,
 * and the provided accessibility label.
 * Returns the original modifier when [onClick] is null (no link).
 */
fun Modifier.gameLink(onClick: (() -> Unit)?, onClickLabel: String): Modifier =
    if (onClick == null) this
    else this
        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClickLabel = onClickLabel, onClick = onClick)