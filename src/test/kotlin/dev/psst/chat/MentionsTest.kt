package dev.psst.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MentionsTest {
    private val known = { name: String -> name in setOf("Bob", "Lucien", ".bedrock") }

    @Test
    fun `a name counts as a word of its own`() {
        assertTrue(Mentions.has("hey @lucien!", listOf("Lucien")))
        assertFalse(Mentions.has("luciens island", listOf("Lucien")))
        assertFalse(Mentions.has("hi .bob", listOf("bob")))
        assertFalse(Mentions.has("anyone?", listOf("Lucien", "")))
    }

    @Test
    fun `a line of no known format is its speaker's`() {
        for (line in listOf("Bob | hi Lucien", "[12:30] VIP Bob ➜ hi Lucien", "<[VIP] Bob> hi Lucien", "Bob - hi Lucien")) {
            val said = Mentions.unread(line, "Lucien", known)
            assertEquals("Bob", said?.from, line)
            assertEquals("hi Lucien", said?.message, line)
        }
        assertEquals(".bedrock", Mentions.unread(".bedrock | yo", "Lucien", known)?.from)
    }

    @Test
    fun `the server's lines and your own are nobody's`() {
        assertNull(Mentions.unread("Bob paid you: 5 coins, Lucien", "Lucien", known))
        assertNull(Mentions.unread("Welcome: Lucien", "Lucien", known))
        assertNull(Mentions.unread("Lucien | Bob hi", "Lucien", known))
        assertNull(Mentions.unread("Bob joined the game Lucien", "Lucien", known))
    }
}
