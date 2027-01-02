package com.torn.efficient.ui.browser

/**
 * The single source of truth for the game URLs the in-app browser opens.
 *
 * Pure Kotlin: no `android.*` imports, no I/O, no API key, no user agent.
 * The UI never concatenates Torn URLs itself — it names a [GameTarget] and
 * this object translates it.
 *
 * The URL table is verified on device before a link ships (plan §5); golden
 * strings in `TornUrlsTest` make a typo fail CI instead of shipping.
 */
object TornUrls {

    const val HOST = "www.torn.com"

    private const val BASE = "https://$HOST/"

    /** Landing page after "Log out of Torn" inside the browser. */
    const val HOME = BASE + "index.php"

    fun of(target: GameTarget): String = when (target) {
        GameTarget.Gym -> BASE + "gym.php"
        GameTarget.Crimes -> BASE + "crimes.php"
        GameTarget.Hospital -> BASE + "hospitalview.php"
        GameTarget.Items -> BASE + "item.php"
        // Torn's new engine has no `travel.php` route (it 404s, unlike the
        // legacy URLs it 302s); the canonical travel page is `page.php?sid=travel`.
        GameTarget.Travel -> BASE + "page.php?sid=travel"
        GameTarget.Home -> HOME
        GameTarget.Bank -> BASE + "bank.php"
        // `points.php` 302s to the new-engine route (verified on-device via
        // WebView devtools); go straight to the canonical URL.
        GameTarget.PointsStore -> BASE + "page.php?sid=points"
        // `pmarket.php` serves directly — no redirect (verified on-device).
        GameTarget.PointsMarket -> BASE + "pmarket.php"
        GameTarget.Education -> BASE + "education.php"
        GameTarget.JobList -> BASE + "joblist.php"
        GameTarget.Jobs -> BASE + "jobs.php"
        // Torn's sidebar "Faction" link is the *my faction* page
        // (`step=your&type=1`); `step=profile` alone is the public profile
        // view. Issue #147: match the web sidebar.
        GameTarget.Faction -> BASE + "factions.php?step=your&type=1"
        GameTarget.FactionChain -> BASE + "factions.php?step=your#/tab=chain"
        GameTarget.FactionCrimes -> BASE + "factions.php?step=your#/tab=crimes"
        GameTarget.Forums -> BASE + "forums.php"
        GameTarget.Messages -> BASE + "messages.php"
        GameTarget.Events -> BASE + "events.php"
        GameTarget.City -> BASE + "city.php"
        GameTarget.Casino -> BASE + "casino.php"
        GameTarget.Properties -> BASE + "properties.php"
        // Legacy `stockmarket.php` 404s on the Stocks 3.0 engine; the canonical
        // stock market page is `page.php?sid=stocks` (verified against Torn docs).
        GameTarget.StockMarket -> BASE + "page.php?sid=stocks"
        GameTarget.Racing -> BASE + "loader.php?sid=racing"
        GameTarget.Awards -> BASE + "awards.php"
        GameTarget.HallOfFame -> BASE + "halloffame.php"
        GameTarget.Missions -> BASE + "missions.php"
        GameTarget.HospitalView -> BASE + "hospitalview.php"
        GameTarget.JailView -> BASE + "jailview.php"
        GameTarget.ApiKeyPage -> BASE + "preferences.php#tab=api"
        // Torn's Auction House lives on the legacy `amarket.php` route.
        GameTarget.AuctionHouse -> BASE + "amarket.php"
        is GameTarget.Profile -> BASE + "profiles.php?XID=${target.userId}"
        // `loader.php?sid=attack` now returns a deprecation error from Torn
        // ("use the new endpoints instead (page.php)"), verified on-device;
        // the canonical attack form is `page.php?sid=attack&user2ID=`.
        // Golden-tested in TornUrlsTest.
        is GameTarget.Attack -> BASE + "page.php?sid=attack&user2ID=${target.userId}"
        is GameTarget.Bazaar -> BASE + "bazaar.php?userId=${target.userId}"
        is GameTarget.FactionProfile -> BASE + "factions.php?step=profile&ID=${target.factionId}"
        is GameTarget.CompanyProfile -> BASE + "companies.php?ID=${target.companyId}"
        is GameTarget.ItemMarket -> target.itemId
            ?.let { BASE + "page.php?sid=ItemMarket#/market/view=search&itemID=$it" }
            ?: (BASE + "page.php?sid=ItemMarket")
        is GameTarget.ForumThread -> BASE + "forums.php?p=threads&t=${target.threadId}"
    }

    /**
     * True when [url] is Torn's city page — the page the in-app map overlay
     * (issue #108) enhances. Pure string matching: no `android.*` imports, so
     * the guard stays unit-testable on the JVM.
     */
    fun isCityMap(url: String?): Boolean {
        if (url == null || !url.startsWith(BASE)) return false
        val rest = url.substring(BASE.length)
        return rest == "city.php" || rest.startsWith("city.php?") || rest.startsWith("city.php#")
    }

    /**
     * True when [url] belongs to Torn and must stay inside the in-app browser.
     * Everything else is handed to the system browser (and silently ignored
     * when no browser is installed, as on Waydroid).
     */
    fun isInternal(url: String): Boolean =
        matchesHost(url, HOST) || matchesHost(url, "torn.com")

    private fun matchesHost(url: String, host: String): Boolean {
        val prefix = "https://$host"
        if (!url.startsWith(prefix)) return false
        if (url.length == prefix.length) return true
        return when (url[prefix.length]) {
            '/', ':', '?' -> true
            else -> false
        }
    }
}
