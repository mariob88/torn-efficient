package com.torn.efficient.ui.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The URL table is the one place a typo would silently ship a broken link, so
 * the expected strings are golden: any change must be deliberate (plan §16.1).
 */
class TornUrlsTest {

    private val golden: Map<GameTarget, String> = mapOf(
        GameTarget.Gym to "https://www.torn.com/gym.php",
        GameTarget.Crimes to "https://www.torn.com/crimes.php",
        GameTarget.Hospital to "https://www.torn.com/hospitalview.php",
        GameTarget.Items to "https://www.torn.com/item.php",
        GameTarget.Travel to "https://www.torn.com/page.php?sid=travel",
        GameTarget.Home to "https://www.torn.com/index.php",
        GameTarget.Bank to "https://www.torn.com/bank.php",
        GameTarget.PointsStore to "https://www.torn.com/page.php?sid=points",
        GameTarget.PointsMarket to "https://www.torn.com/pmarket.php",
        GameTarget.Education to "https://www.torn.com/education.php",
        GameTarget.JobList to "https://www.torn.com/joblist.php",
        GameTarget.Jobs to "https://www.torn.com/jobs.php",
        GameTarget.Faction to "https://www.torn.com/factions.php?step=your&type=1",
        GameTarget.FactionChain to "https://www.torn.com/factions.php?step=your#/tab=chain",
        GameTarget.FactionCrimes to "https://www.torn.com/factions.php?step=your#/tab=crimes",
        GameTarget.Forums to "https://www.torn.com/forums.php",
        GameTarget.Messages to "https://www.torn.com/messages.php",
        GameTarget.Events to "https://www.torn.com/events.php",
        GameTarget.City to "https://www.torn.com/city.php",
        GameTarget.Casino to "https://www.torn.com/casino.php",
        GameTarget.Properties to "https://www.torn.com/properties.php",
        GameTarget.StockMarket to "https://www.torn.com/page.php?sid=stocks",
        GameTarget.Racing to "https://www.torn.com/loader.php?sid=racing",
        GameTarget.Awards to "https://www.torn.com/awards.php",
        GameTarget.HallOfFame to "https://www.torn.com/halloffame.php",
        GameTarget.Missions to "https://www.torn.com/missions.php",
        GameTarget.HospitalView to "https://www.torn.com/hospitalview.php",
        GameTarget.JailView to "https://www.torn.com/jailview.php",
        GameTarget.ApiKeyPage to "https://www.torn.com/preferences.php#tab=api",
        GameTarget.AuctionHouse to "https://www.torn.com/amarket.php",
        GameTarget.Profile(123) to "https://www.torn.com/profiles.php?XID=123",
        GameTarget.Attack(456) to "https://www.torn.com/page.php?sid=attack&user2ID=456",
        GameTarget.Bazaar(789) to "https://www.torn.com/bazaar.php?userId=789",
        GameTarget.FactionProfile(42) to "https://www.torn.com/factions.php?step=profile&ID=42",
        GameTarget.CompanyProfile(7) to "https://www.torn.com/companies.php?ID=7",
        GameTarget.ItemMarket() to "https://www.torn.com/page.php?sid=ItemMarket",
        GameTarget.ItemMarket(88) to
            "https://www.torn.com/page.php?sid=ItemMarket#/market/view=search&itemID=88",
        GameTarget.ForumThread(99) to "https://www.torn.com/forums.php?p=threads&t=99",
    )

    @Test
    fun `every fixed target has a golden url`() {
        val missing = GameTarget.fixedTargets.filterNot { it in golden }
        assertTrue("missing golden URLs for $missing", missing.isEmpty())
    }

    @Test
    fun `city map guard matches only torn's city page`() {
        assertTrue(TornUrls.isCityMap("https://www.torn.com/city.php"))
        assertTrue(TornUrls.isCityMap("https://www.torn.com/city.php?step=map"))
        assertTrue(TornUrls.isCityMap("https://www.torn.com/city.php#finds"))
        assertFalse(TornUrls.isCityMap(null))
        assertFalse(TornUrls.isCityMap("https://www.torn.com/pmarket.php"))
        assertFalse(TornUrls.isCityMap("https://www.torn.com/city.php.evil.example/"))
        assertFalse(TornUrls.isCityMap("https://evil.example/city.php"))
        assertFalse(TornUrls.isCityMap("http://www.torn.com/city.php"))
    }

    @Test
    fun `every target produces the golden url`() {
        golden.forEach { (target, expected) -> assertEquals(expected, TornUrls.of(target)) }
    }

    @Test
    fun `urls are well formed`() {
        golden.forEach { (target, url) ->
            assertTrue("$target -> $url", url.startsWith("https://www.torn.com/"))
            assertFalse("$target contains a space", url.contains(' '))
            assertFalse("$target leaks an api key parameter", url.contains("key="))
        }
    }
}

class TornUrlsInternalTest {

    @Test
    fun `torn hosts stay in the app`() {
        assertTrue(TornUrls.isInternal("https://www.torn.com/gym.php"))
        assertTrue(TornUrls.isInternal("https://torn.com/"))
        assertTrue(TornUrls.isInternal("https://www.torn.com"))
        assertTrue(TornUrls.isInternal("https://www.torn.com:443/gym.php"))
    }

    @Test
    fun `lookalikes and other schemes are external`() {
        assertFalse(TornUrls.isInternal("https://evil-torn.com/gym.php"))
        assertFalse(TornUrls.isInternal("https://torn.com.evil.io/"))
        assertFalse(TornUrls.isInternal("https://www.torn.com.evil.io/gym.php"))
        assertFalse(TornUrls.isInternal("http://www.torn.com/gym.php"))
        assertFalse(TornUrls.isInternal("javascript:alert(1)"))
        assertFalse(TornUrls.isInternal(""))
    }
}
