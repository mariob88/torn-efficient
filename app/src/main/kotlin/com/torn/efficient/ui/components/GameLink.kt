package com.torn.efficient.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Clickable modifier for game links: minimum touch target, rounded clip,
 * and the provided accessibility label.
 * Returns the original modifier when [onClick] is null (no link).
 *
 * [minTouchTarget] defaults to 48dp for standard links; set to 0.dp for inline
 * elements like pills that handle their own sizing.
 * [shape] defaults to 12dp rounded; pass the component's own shape for ripple
 * to match visual bounds.
 */
fun Modifier.gameLink(
    onClick: (() -> Unit)?,
    onClickLabel: String,
    minTouchTarget: Dp = 48.dp,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp),
): Modifier =
    if (onClick == null) this
    else this
        .let { if (minTouchTarget > 0.dp) it.sizeIn(minWidth = minTouchTarget, minHeight = minTouchTarget) else it }
        .clip(shape)
        .clickable(onClickLabel = onClickLabel, onClick = onClick)