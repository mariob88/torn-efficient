package com.torn.efficient.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SocialTabBadgeTest {

    @Test
    fun `no unseen events leaves the social label plain`() {
        assertEquals("Social", socialTabContentDescription(0))
    }

    @Test
    fun `unseen events are announced singular and plural`() {
        assertEquals("Social, 1 unseen event", socialTabContentDescription(1))
        assertEquals("Social, 4 unseen events", socialTabContentDescription(4))
    }
}
