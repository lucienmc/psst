package dev.psst.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EmojiTest {
    @Test
    fun `each symbol is one character chat lets through, each name one symbol's`() {
        for (s in Emoji.all) {
            assertEquals(1, s.char.length, s.name)
            val c = s.char[0]
            assertTrue(!c.isSurrogate() && c != '§' && c >= ' ', s.name)
            assertTrue(s.names.isNotEmpty(), s.char)
        }
        val names = Emoji.all.flatMap { it.names }
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun `a name being typed starts a word and has two characters`() {
        assertEquals(Emoji.Token(3, "he"), Emoji.token("gg :he", 6))
        assertEquals(Emoji.Token(0, "he"), Emoji.token(":he there", 3))
        assertNull(Emoji.token("gg :D", 5))
        assertNull(Emoji.token("minecraft:stone", 15))
        assertNull(Emoji.token("at 12:30", 8))
        assertNull(Emoji.token("gg :he ", 7))
    }

    @Test
    fun `a closed name gives its symbol`() {
        assertEquals(3 to "❤", Emoji.closed("gg :Heart:", 10)?.let { it.first to it.second.char })
        assertEquals(1, Emoji.closed("❤:star:", 7)?.first)
        assertNull(Emoji.closed("gg :nothing:", 12))
        assertNull(Emoji.closed("a:heart:", 8))
    }

    @Test
    fun `the closest names come first`() {
        assertEquals("heart", Emoji.matches("heart").first().name)
        assertEquals("❤", Emoji.matches("lov").first().char)
        assertTrue(Emoji.matches("outline").any { it.name == "star_outline" })
        assertTrue(Emoji.matches("xd").isEmpty())
    }
}
