package com.torn.efficient.core.model

/**
 * Detect hospital / jail from the player's status string (P1 quick view).
 * Torn's status strings are free-form (e.g. "Hospitalized by X", "Jailed",
 * "Busted", "OK"), so we classify by keyword. Pure function → unit-testable.
 */
object Detention {

    fun classify(status: String?): DetentionKind {
        val s = status?.lowercase() ?: return DetentionKind.NONE
        return when {
            s.contains("hospital") -> DetentionKind.HOSPITAL
            s.contains("jail") || s.contains("busted") || s.contains("jailed") -> DetentionKind.JAIL
            else -> DetentionKind.NONE
        }
    }
}