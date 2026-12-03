package com.torn.efficient.feature.events

import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.ui.Formatting
import java.util.Locale

/**
 * Category of a Torn event, inferred from its (cleaned) text.
 * The v2 API returns only free-form event strings — no structured type.
 */
internal enum class EventCategory(val label: String) {
    COMBAT("Combat"),
    HOSPITAL("Hospital"),
    JAIL("Jail"),
    TRAVEL("Travel"),
    MONEY("Money"),
    ITEMS("Items"),
    JOB("Job"),
    EDUCATION("Education"),
    FACTION("Faction"),
    CRIME("Crime"),
    SYSTEM("System"),
    OTHER("Other"),
}

/**
 * Ordered classification patterns (first match wins). Compiled once;
 * matched against lowercased text, so they stay plain.
 */
private val JAIL_RX = Regex("\\b(busted you out of jail|jailed you|arrested you|you (?:were|are) jailed|in jail|released from jail|you busted)\\b")
private val HOSPITAL_RX = Regex("\\b(hospital\\w*|revived you|you revived|medical)\\b")
private val COMBAT_RX = Regex("\\b(attacked you|you attacked|mugged you|you mugged|left you|you left|bounty|defeated|assisted|stealth(?:ed)?|someone)\\b")
private val TRAVEL_RX = Regex("\\b(travel(?:l)?(?:ed|ing)?|flew|flying|landed|arrived|departed|abroad|in flight|return(?:ed)? to torn)\\b")
private val CRIME_RX = Regex("\\b(crime|organi[sz]ed crime|heist|robbery|burglary|shoplift\\w*|arson|fraud|smuggl\\w*)\\b")
private val FACTION_RX = Regex("\\b(faction|application|ranked war|territory|chain|respect)\\b")
private val EDUCATION_RX = Regex("\\b(course|education|graduated|degree|class|studied|study)\\b")
private val JOB_RX = Regex("\\b(job|hired|fired|promoted|salary|work stats|employer|company|job points)\\b")
private val ITEMS_RX = Regex("\\b(bazaar|item market|item|bought|sold|found|used|consumed|looted|picked up|received a|received an|supply pack|crate|xanax)\\b")
private val MONEY_RX = Regex("(\\$\\s?[\\d,]+)|\\b(paid|received|sent you|won|lost|bank|invest\\w*|interest|cash|money|salary)\\b")
private val SYSTEM_RX = Regex("\\b(award|merit|lottery|donator|maintenance|announcement|update|notification)\\b")

/**
 * Infer the event category from cleaned [text].
 *
 * Order is part of the contract: "busted you out of jail" is JAIL (not COMBAT),
 * "attacked you and hospitalized you" is HOSPITAL (not COMBAT), and a bazaar
 * purchase with a price is ITEMS (not MONEY). Unknown text falls back to OTHER.
 */
internal fun inferCategory(text: String): EventCategory {
    val t = text.lowercase(Locale.ROOT)
    return when {
        JAIL_RX.containsMatchIn(t) -> EventCategory.JAIL
        HOSPITAL_RX.containsMatchIn(t) -> EventCategory.HOSPITAL
        COMBAT_RX.containsMatchIn(t) -> EventCategory.COMBAT
        TRAVEL_RX.containsMatchIn(t) -> EventCategory.TRAVEL
        CRIME_RX.containsMatchIn(t) -> EventCategory.CRIME
        FACTION_RX.containsMatchIn(t) -> EventCategory.FACTION
        EDUCATION_RX.containsMatchIn(t) -> EventCategory.EDUCATION
        JOB_RX.containsMatchIn(t) -> EventCategory.JOB
        ITEMS_RX.containsMatchIn(t) -> EventCategory.ITEMS
        MONEY_RX.containsMatchIn(t) -> EventCategory.MONEY
        SYSTEM_RX.containsMatchIn(t) -> EventCategory.SYSTEM
        else -> EventCategory.OTHER
    }
}

// --- Text cleaning -----------------------------------------------------------

private val HTML_TAG = Regex("<[^>]*>")
private val VIEW_LINK = Regex("""\[\s*view\s*]""", RegexOption.IGNORE_CASE)
private val WHITESPACE = Regex("\\s+")

/**
 * Strip HTML tags, decode entities and collapse whitespace so cached events
 * (which may predate `striptags=true`) render cleanly. Pure and side-effect
 * free — the cached text is never mutated.
 */
internal fun cleanEventText(raw: String): String =
    decodeEntities(HTML_TAG.replace(raw, " "))
        .replace(VIEW_LINK, "")
        .replace('\u00A0', ' ')
        .replace(WHITESPACE, " ")
        .trim()

/** Decode the common Torn entities; `&amp;` last to avoid double-decoding. */
private fun decodeEntities(s: String): String = s
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&nbsp;", " ")
    .replace("&amp;", "&")

// --- Day grouping -------------------------------------------------------------

/** A calendar day's events with a display label, newest day first. */
internal data class EventDay(
    val key: Long,
    val label: String,
    val events: List<TornEvent>,
)

/**
 * Group events by local calendar day (newest first, events within a day
 * newest first). Events arrive newest-first from Room; the sort is a
 * defensive guarantee, not an optimization.
 */
internal fun groupEventsByDay(
    events: List<TornEvent>,
    nowMs: Long,
): List<EventDay> =
    events
        .groupBy { Formatting.dayStart(it.timestamp) }
        .toSortedMap(reverseOrder())
        .map { (day, list) ->
            EventDay(
                key = day,
                label = Formatting.dayLabel(day, nowMs),
                events = list.sortedByDescending { it.timestamp },
            )
        }
