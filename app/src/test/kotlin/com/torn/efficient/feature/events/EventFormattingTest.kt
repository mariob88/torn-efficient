package com.torn.efficient.feature.events

import com.torn.efficient.core.model.TornEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class EventFormattingTest {

    // --- Category inference (order is part of the contract) ---

    @Test
    fun `jail text wins even with a player name`() {
        assertEquals(EventCategory.JAIL, inferCategory("Chedburn busted you out of jail."))
    }

    @Test
    fun `hospital beats combat`() {
        assertEquals(
            EventCategory.HOSPITAL,
            inferCategory("Chedburn attacked you and hospitalized you."),
        )
    }

    @Test
    fun `attacks and muggings are combat`() {
        assertEquals(
            EventCategory.COMBAT,
            inferCategory("Chedburn attacked you but managed to run away."),
        )
        assertEquals(
            EventCategory.COMBAT,
            inferCategory("Chedburn mugged you but could not find any cash."),
        )
    }

    @Test
    fun `travel is detected`() {
        assertEquals(EventCategory.TRAVEL, inferCategory("You traveled to Switzerland."))
    }

    @Test
    fun `money is detected from dollar amounts`() {
        assertEquals(EventCategory.MONEY, inferCategory("You received \$1,000 from Chedburn."))
    }

    @Test
    fun `bazaar purchase with a price is items not money`() {
        assertEquals(
            EventCategory.ITEMS,
            inferCategory("Chedburn bought 2 x Lollipop from your bazaar for \$500."),
        )
    }

    @Test
    fun `job hiring is detected`() {
        assertEquals(EventCategory.JOB, inferCategory("You were hired by Torn City Times."))
    }

    @Test
    fun `education is detected`() {
        assertEquals(EventCategory.EDUCATION, inferCategory("You completed the History course."))
    }

    @Test
    fun `faction applications are detected`() {
        assertEquals(
            EventCategory.FACTION,
            inferCategory("Chedburn sent an application to join your faction."),
        )
    }

    @Test
    fun `crimes are detected`() {
        assertEquals(
            EventCategory.CRIME,
            inferCategory("You have been selected to participate in an organised crime."),
        )
    }

    @Test
    fun `system events are detected`() {
        assertEquals(EventCategory.SYSTEM, inferCategory("System maintenance completed."))
    }

    @Test
    fun `unknown text falls back to other`() {
        assertEquals(EventCategory.OTHER, inferCategory("Something completely unknown happened."))
    }

    // --- Text cleaning ---

    @Test
    fun `strips html tags, entities and view links`() {
        val raw = """Chedburn bought 2 x <b>Lollipop</b> from your bazaar for $500 &amp; left. [<a href="x">View</a>]"""
        assertEquals(
            "Chedburn bought 2 x Lollipop from your bazaar for $500 & left.",
            cleanEventText(raw),
        )
    }

    @Test
    fun `collapses nbsp and repeated whitespace`() {
        assertEquals("A B", cleanEventText("A&nbsp;&nbsp;  B"))
    }

    @Test
    fun `blank and html-only input becomes empty without crashing`() {
        assertEquals("", cleanEventText("   "))
        assertEquals("", cleanEventText("<b></b>  "))
    }

    // --- Day grouping ---

    @Test
    fun `groups by day newest-first, events newest-first within a day`() {
        val now = local(2026, Calendar.DECEMBER, 3, 12, 0) * 1000L
        val events = listOf(
            TornEvent("e-1", "early today", local(2026, Calendar.DECEMBER, 3, 8, 0), null),
            TornEvent("e-2", "later today", local(2026, Calendar.DECEMBER, 3, 12, 30), null),
            TornEvent("e-3", "yesterday", local(2026, Calendar.DECEMBER, 2, 12, 0), null),
        )
        val days = groupEventsByDay(events, now)
        assertEquals(2, days.size)
        assertEquals("Today", days[0].label)
        assertEquals(listOf("e-2", "e-1"), days[0].events.map { it.id })
        assertEquals("Yesterday", days[1].label)
        assertEquals(listOf("e-3"), days[1].events.map { it.id })
    }

    private fun local(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis / 1000L
}
