package com.torn.efficient.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Torn-inspired palette: dark, with a crimson accent.
internal val Crimson = Color(0xFFB00020)
internal val CrimsonDark = Color(0xFF7A0016)

internal val DarkBackground = Color(0xFF10100F)
internal val DarkSurface = Color(0xFF1B1B1A)
internal val DarkSurfaceVariant = Color(0xFF2A2A28)
internal val LightBackground = Color(0xFFF7F3F2)
internal val LightSurface = Color(0xFFFFFFFF)
internal val LightSurfaceVariant = Color(0xFFF0E7E5)

// Bar colors for status meters.
val EnergyColor = Color(0xFFE0A100)
val NerveColor = Color(0xFF8E44AD)
val HealthColor = Color(0xFF2E7D32)
val HappyColor = Color(0xFFF06292)

// Accents for the secondary status cards (job / travel / timers / faction).
val JobColor = Color(0xFF5C9CE6)
val TravelColor = Color(0xFF4DB6AC)
val TimerColor = Color(0xFFE0A100)
val FactionColor = Color(0xFFEF5350)
/** Enemy side of a ranked war (score bar, chain panel, member column). */
val EnemyFactionColor = Color(0xFF42A5F5)
val BattleColor = Color(0xFFAB47BC)
val BankColor = Color(0xFF66BB6A)

// Category accents for the events feed.
val CombatColor = Color(0xFFEF5350)
val HospitalColor = Color(0xFFF06292)
val JailColor = Color(0xFFA1887F)
val SystemColor = Color(0xFF9E9E9E)

// Stock-market gain/loss colors tuned for contrast on light and dark surfaces.
// Always paired with a +/− sign and arrow, never color alone.
private val GainLight = Color(0xFF1B7F3B)
private val GainDark = Color(0xFF4CAF7A)
private val LossLight = Color(0xFFC62828)
private val LossDark = Color(0xFFFF6B6B)

@Composable
fun gainColor(): Color = if (isSystemInDarkTheme()) GainDark else GainLight

@Composable
fun lossColor(): Color = if (isSystemInDarkTheme()) LossDark else LossLight