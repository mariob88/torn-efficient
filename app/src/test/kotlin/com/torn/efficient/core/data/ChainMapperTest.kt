package com.torn.efficient.core.data

import com.torn.efficient.core.api.model.UserSearchRowDto
import com.torn.efficient.core.data.db.ChainOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChainMapperTest {

    @Test
    fun `search row maps with unknown state and online as last action`() {
        val player = ChainMapper.fromSearchRow(
            UserSearchRowDto(id = 777L, name = "Searcher", level = 64, online = "Idle", faction_id = 49319L),
            position = 3,
        )
        assertEquals(777, player.playerId)
        assertEquals("Searcher", player.name)
        assertEquals(64, player.level)
        assertEquals(49319, player.factionId)
        assertNull(player.state) // unknown until enriched via basic / swept
        assertNull(player.until)
        assertEquals("Idle", player.lastActionStatus)
        assertEquals(ChainOrigin.MANUAL, player.origin)
        assertEquals(3, player.position)
    }

    @Test
    fun `search row tolerates all-null fields`() {
        val player = ChainMapper.fromSearchRow(UserSearchRowDto(), position = 0)
        assertNull(player.playerId)
        assertEquals("", player.name)
        assertNull(player.level)
        assertNull(player.factionId)
        assertNull(player.lastActionStatus)
    }
}
