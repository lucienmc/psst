package dev.psst.chat

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class WhispersTest {
    private fun line(key: String) = Component.translatable(key, "Bob", "hi").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)

    @Test
    fun `whispers lose their gray italic`() {
        for (key in listOf("commands.message.display.incoming", "commands.message.display.outgoing")) {
            val style = Whispers.readable(line(key)).style
            assertNull(style.color)
            assertFalse(style.isItalic)
        }
    }

    @Test
    fun `other lines are left as they are`() {
        val other = line("chat.type.announcement")
        assertSame(other, Whispers.readable(other))
    }
}
