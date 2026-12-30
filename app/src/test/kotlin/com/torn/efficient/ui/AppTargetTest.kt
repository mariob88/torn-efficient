package com.torn.efficient.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppTargetTest {

    @Test
    fun `stock detail key round trips`() {
        val target: AppTarget = AppTarget.StockDetail(42)
        assertEquals("stock:42", target.key)
        assertEquals(AppTarget.StockDetail(42), AppTarget.fromKey(target.key))
    }

    @Test
    fun `unknown or malformed keys are ignored`() {
        assertNull(AppTarget.fromKey(null))
        assertNull(AppTarget.fromKey(""))
        assertNull(AppTarget.fromKey("stock:0"))
        assertNull(AppTarget.fromKey("stock:-1"))
        assertNull(AppTarget.fromKey("stock:abc"))
        assertNull(AppTarget.fromKey("stock"))
        assertNull(AppTarget.fromKey("unknown:1"))
    }
}
