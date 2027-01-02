package com.torn.efficient.ui.browser

import com.torn.efficient.core.data.RefreshScope

/** Intent extra that carries a [GameTarget.key] (notification deep links, plan §11). */
const val GAME_TARGET_EXTRA = "com.torn.efficient.extra.GAME_TARGET"

/**
 * A game destination the player can be sent to: the gym, the crimes page, an
 * attack against a specific user, the bazaar of a specific user, and so on.
 *
 * The UI never builds Torn URLs itself; it names a target and
 * [TornUrls] owns the mapping. This type is pure Kotlin (no `android.*`
 * imports) so the mapping is unit-testable on the JVM.
 *
 * [key] is stable and forward-compatible: it is stored in a `PendingIntent`
 * extra and survives process death, so it must never be derived from a
 * localized string. [fromKey] is total — unknown input returns `null`.
 */
sealed interface GameTarget {

    /** Stable id used for persistence (notification extras, `rememberSaveable`). */
    val key: String

    /** Human-readable label for the browser top bar and TalkBack. */
    val title: String

    /**
     * Data that may have changed while the player was in the browser.
     * Consumed on close to re-fetch only what is needed (plan §10).
     */
    val refresh: Set<RefreshScope> get() = emptySet()

    // --- fixed pages -------------------------------------------------------

    data object Gym : GameTarget {
        override val key = "gym"
        override val title = "Gym"
        override val refresh get() = setOf(RefreshScope.STATUS)
    }

    data object Crimes : GameTarget {
        override val key = "crimes"
        override val title = "Crimes"
        override val refresh get() = setOf(RefreshScope.STATUS)
    }

    data object Hospital : GameTarget {
        override val key = "hospital"
        override val title = "Hospital"
        override val refresh get() = setOf(RefreshScope.STATUS)
    }

    data object Items : GameTarget {
        override val key = "items"
        override val title = "Items"
    }

    data object Travel : GameTarget {
        override val key = "travel"
        override val title = "Travel"
        override val refresh get() = setOf(RefreshScope.STATUS)
    }

    /**
     * The player's current location home page. In Torn City this is the city;
     * while abroad it opens the destination, whose shop is shown first.
     */
    data object Home : GameTarget {
        override val key = "home"
        override val title = "Home"
    }

    data object Bank : GameTarget {
        override val key = "bank"
        override val title = "Bank"
        override val refresh get() = setOf(RefreshScope.STATUS)
    }

    /** Points Store (`points.php`) — buy points with cash (money → points). */
    data object PointsStore : GameTarget {
        override val key = "points.store"
        override val title = "Points store"
        override val refresh get() = setOf(RefreshScope.STATUS)
    }

    /** Points Market (`pmarket.php`) — trade points with other players. */
    data object PointsMarket : GameTarget {
        override val key = "points.market"
        override val title = "Points market"
    }

    data object Education : GameTarget {
        override val key = "education"
        override val title = "Education"
        override val refresh get() = setOf(RefreshScope.STATUS)
    }

    data object JobList : GameTarget {
        override val key = "jobs"
        override val title = "Jobs"
        override val refresh get() = setOf(RefreshScope.STATUS)
    }

    /** The player's current job page (`jobs.php`), not the job listings. */
    data object Jobs : GameTarget {
        override val key = "job.current"
        override val title = "Job"
        override val refresh get() = setOf(RefreshScope.STATUS)
    }

    data object Faction : GameTarget {
        override val key = "faction"
        override val title = "Faction"
        override val refresh get() = setOf(RefreshScope.STATUS)
    }

    data object FactionChain : GameTarget {
        override val key = "faction.chain"
        override val title = "Chain"
        override val refresh get() = setOf(RefreshScope.STATUS, RefreshScope.CHAIN)
    }

    data object FactionCrimes : GameTarget {
        override val key = "faction.crimes"
        override val title = "Organized crime"
    }

    data object Forums : GameTarget {
        override val key = "forums"
        override val title = "Forums"
    }

    data object Messages : GameTarget {
        override val key = "messages"
        override val title = "Messages"
    }

    data object Events : GameTarget {
        override val key = "events"
        override val title = "Events"
    }

    data object City : GameTarget {
        override val key = "city"
        override val title = "City"
    }

    data object Casino : GameTarget {
        override val key = "casino"
        override val title = "Casino"
    }

    data object Properties : GameTarget {
        override val key = "properties"
        override val title = "Properties"
    }

    data object StockMarket : GameTarget {
        override val key = "stocks"
        override val title = "Stock market"
        // Trading on the Torn stock page can change holdings and prices.
        override val refresh get() = setOf(RefreshScope.STOCKS)
    }

    data object Racing : GameTarget {
        override val key = "racing"
        override val title = "Racing"
    }

    data object Awards : GameTarget {
        override val key = "awards"
        override val title = "Awards"
    }

    data object HallOfFame : GameTarget {
        override val key = "hof"
        override val title = "Hall of fame"
    }

    data object Missions : GameTarget {
        override val key = "missions"
        override val title = "Missions"
    }

    data object HospitalView : GameTarget {
        override val key = "hospital.view"
        override val title = "In hospital"
    }

    data object JailView : GameTarget {
        override val key = "jail.view"
        override val title = "In jail"
    }

    data object ApiKeyPage : GameTarget {
        override val key = "settings.api"
        override val title = "API key"
    }

    /** Torn's Auction House page (`amarket.php`) — browse, bid or list items. */
    data object AuctionHouse : GameTarget {
        override val key = "auctionhouse"
        override val title = "Auction house"
    }

    // --- entity pages ------------------------------------------------------

    data class Profile(val userId: Int) : GameTarget {
        override val key get() = "profile:$userId"
        override val title get() = "Profile #$userId"
    }

    data class Attack(val userId: Int) : GameTarget {
        override val key get() = "attack:$userId"
        override val title get() = "Attack #$userId"
        // Attacking can break a faction chain and generates events; the chain
        // tab subscribes to CHAIN so returning re-polls it (plan §5.9).
        override val refresh get() = setOf(RefreshScope.STATUS, RefreshScope.EVENTS, RefreshScope.CHAIN)
    }

    data class Bazaar(val userId: Int) : GameTarget {
        override val key get() = "bazaar:$userId"
        override val title get() = "Bazaar #$userId"
    }

    data class FactionProfile(val factionId: Int) : GameTarget {
        override val key get() = "faction:$factionId"
        override val title get() = "Faction #$factionId"
    }

    data class CompanyProfile(val companyId: Int) : GameTarget {
        override val key get() = "company:$companyId"
        override val title get() = "Company #$companyId"
    }

    data class ItemMarket(val itemId: Int? = null) : GameTarget {
        override val key get() = "market:${itemId ?: 0}"
        override val title get() = "Item market"
    }

    data class ForumThread(val threadId: Int) : GameTarget {
        override val key get() = "thread:$threadId"
        override val title get() = "Thread #$threadId"
    }

    companion object {
        /**
         * Every [GameTarget] that carries no argument (used by tests and the preview).
         *
         * Lazy on purpose: eager initialization runs from `GameTarget.<clinit>`,
         * which can be triggered by initialising any nested object first. That
         * leaves the object currently being initialised null in the list, and
         * [fromKey] would later crash on it.
         */
        val fixedTargets: List<GameTarget> by lazy {
            listOf(
                Gym, Crimes, Hospital, Items, Travel, Home, Bank, Education, JobList,
                Jobs, Faction, FactionChain, FactionCrimes, Forums, Messages, Events, City,
                Casino, Properties, StockMarket, Racing, Awards, HallOfFame, Missions,
                HospitalView, JailView, ApiKeyPage, PointsStore, PointsMarket,
                AuctionHouse,
            )
        }

        /**
         * Parses a key produced by [key]; returns `null` for anything unknown.
         * Never throws, so a stale notification from an older app version is
         * simply ignored.
         */
        fun fromKey(raw: String?): GameTarget? {
            if (raw.isNullOrBlank()) return null
            fixedTargets.firstOrNull { it.key == raw }?.let { return it }

            val prefix = raw.substringBefore(':')
            val id = raw.substringAfter(':', missingDelimiterValue = "").toIntOrNull() ?: return null
            return when (prefix) {
                "profile" -> Profile(id)
                "attack" -> Attack(id)
                "bazaar" -> Bazaar(id)
                "faction" -> FactionProfile(id)
                "company" -> CompanyProfile(id)
                "market" -> if (id > 0) ItemMarket(id) else ItemMarket()
                "thread" -> ForumThread(id)
                else -> null
            }
        }
    }
}
