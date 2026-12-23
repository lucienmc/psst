package dev.parley.chat

import dev.parley.chat.SearchQuery.Person
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SearchQueryTest {
    private val people = listOf(Person("Inocciduus", listOf("Inoccicicle")), Person("Bobby", emptyList()), Person("Bob", listOf("Big Robert")))

    private fun found(query: String, message: String, vararg names: String) = SearchQuery.parse(query).matches(message) { names.toList() }

    @Test
    fun `text alone finds by text`() {
        assertTrue(found("sword", "selling a Sword", "Bob"))
        assertFalse(found("sword", "selling a bow", "Bob"))
    }

    @Test
    fun `an author by the start while typed, whole once a space follows`() {
        assertTrue(found("from:bob", "hi", "Bobby"))
        assertFalse(found("from:bob ", "hi", "Bobby"))
        assertTrue(found("from:bob ", "hi", "Bob"))
        assertFalse(found("from:bob", "hi"))
    }

    @Test
    fun `an author and text together`() {
        assertTrue(found("from:Bob sword", "a sword", "Bob"))
        assertFalse(found("from:Bob sword", "a bow", "Bob"))
        assertFalse(found("from:Bob sword", "a sword", "Alice"))
    }

    @Test
    fun `nicks complete to the username`() {
        assertEquals(listOf("Inocciduus"), SearchQuery.suggest("from:inoccic", people, 5).map { it.username })
        assertEquals(listOf("Bob"), SearchQuery.suggest("from:big r", people, 5).map { it.username })
        assertEquals("hi from:Bob ", SearchQuery.complete("hi from:big r", "Bob"))
    }

    @Test
    fun `nothing to complete without from, or once a username is typed out`() {
        assertTrue(SearchQuery.suggest("bob", people, 5).isEmpty())
        assertTrue(SearchQuery.suggest("from:Bob ", people, 5).isEmpty())
        assertTrue(SearchQuery.suggest("from:Bob sword", people, 5).isEmpty())
    }
}
