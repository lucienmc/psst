package dev.psst.ui

import dev.psst.chat.PlayerGroups
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class MembersPanelTest {
    @Test
    fun rankBeforeTheName() {
        assertEquals("VIP", PlayerGroups.rankOf("[VIP] Bob", "Bob"))
        assertEquals("Mod", PlayerGroups.rankOf("Mod | bob", "Bob"))
        assertEquals("MVP+", PlayerGroups.rankOf("[MVP+] .Steve_", ".Steve_"))
    }

    @Test
    fun noRank() {
        assertNull(PlayerGroups.rankOf("Bob", "Bob"))
        assertNull(PlayerGroups.rankOf("CoolNick", "Bob"))
    }

    @Test
    fun nickedKeepsItsRank() {
        assertEquals("Elite", PlayerGroups.rankOf("[Elite] CoolNick", "Bob"))
    }

    @Test
    fun foldsByItselfWithoutRoom() {
        assertEquals(110, MembersPanel.width(110, 110, 110, false))
        assertEquals(14, MembersPanel.width(80, 80, 110, false))
        assertEquals(0, MembersPanel.width(5, 5, 110, false))
    }

    @Test
    fun unfoldedByHandTakesFromTheMessages() {
        assertEquals(110, MembersPanel.width(80, 200, 110, false))
        assertEquals(14, MembersPanel.width(80, 200, 110, true))
    }
}
