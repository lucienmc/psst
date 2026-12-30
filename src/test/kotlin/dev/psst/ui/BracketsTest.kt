package dev.psst.ui

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BracketsTest {
    private fun shown(line: Component, message: String) = Brackets.unbracket(line, message).string

    @Test
    fun `the sender's brackets become a colon`() {
        assertEquals("Bob: hi <3 > you", shown(Component.literal("<Bob> hi <3 > you"), "hi <3 > you"))
        val pieces = Component.literal("<").append(Component.literal("[Red] Bob").withStyle(ChatFormatting.RED)).append("> hi")
        assertEquals("[Red] Bob: hi", shown(pieces, "hi"))
    }

    @Test
    fun `legacy codes are kept`() {
        assertEquals("§7§cBob§7: hi", shown(Component.literal("§7<§cBob§7> hi"), "hi"))
    }

    @Test
    fun `other lines are left alone`() {
        assertEquals("[VIP] Bob: a> b", shown(Component.literal("[VIP] Bob: a> b"), "b"))
        assertEquals("<Bob> hi", shown(Component.literal("<Bob> hi"), "bye"))
    }
}
