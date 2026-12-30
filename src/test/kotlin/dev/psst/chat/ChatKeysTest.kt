package dev.psst.chat

import com.mojang.blaze3d.platform.InputConstants
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChatKeysTest {
    @Test
    fun `digits, on the number row and the keypad, are their tab's`() {
        assertEquals(1, ChatKeys.tabNumber(InputConstants.KEY_1))
        assertEquals(9, ChatKeys.tabNumber(InputConstants.KEY_9))
        assertEquals(1, ChatKeys.tabNumber(InputConstants.KEY_NUMPAD1))
        assertEquals(9, ChatKeys.tabNumber(InputConstants.KEY_NUMPAD9))
        assertEquals(0, ChatKeys.tabNumber(InputConstants.KEY_0))
        assertEquals(0, ChatKeys.tabNumber(InputConstants.KEY_NUMPAD0))
        assertEquals(0, ChatKeys.tabNumber(InputConstants.KEY_A))
    }
}
