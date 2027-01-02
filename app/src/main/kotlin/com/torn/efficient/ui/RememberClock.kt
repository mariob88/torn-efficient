package com.torn.efficient.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * A UI clock that ticks once per second *only while* [active] is true, so an
 * idle screen does zero work. This is a local display clock (no API calls); it
 * is distinct from the forbidden fixed-interval API polling loops
 * (docs/performance-pitfalls.md #2/#3).
 */
@Composable
fun rememberClock(active: Boolean): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        now = System.currentTimeMillis()
        while (active) {
            kotlinx.coroutines.delay(1000L)
            now = System.currentTimeMillis()
        }
    }
    return now
}

/**
 * A minute-resolution clock for relative timestamps: it ticks once per minute
 * while [active], so a list of relative times never forces per-second work.
 */
@Composable
fun rememberMinuteClock(active: Boolean): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        now = System.currentTimeMillis()
        while (active) {
            kotlinx.coroutines.delay(60_000L)
            now = System.currentTimeMillis()
        }
    }
    return now
}