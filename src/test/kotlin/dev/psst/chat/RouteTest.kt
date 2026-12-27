package dev.psst.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RouteTest {
    @Test
    fun aPlayersLineIsGlobals() {
        val route = Route<String>(ad = false, player = true)
        assertTrue(route.inGlobal(serverOn = true, reply = false))
        assertFalse(route.inServer)
        assertTrue(route.counted(serverOn = true).global)
    }

    @Test
    fun theServersLineIsServersAndGlobalsOnlyAsAnAnswer() {
        val route = Route<String>(ad = false, player = false)
        assertTrue(route.inServer)
        assertFalse(route.inGlobal(serverOn = true, reply = false))
        assertTrue(route.inGlobal(serverOn = true, reply = true))
        assertTrue(route.inGlobal(serverOn = false, reply = false))
        assertTrue(route.counted(serverOn = true).server)
        assertFalse(route.counted(serverOn = false).server)
    }

    @Test
    fun aChannelsLineIsNotGlobals() {
        val route = Route(ad = false, player = true, matches = listOf("Local"))
        assertTrue(route.inChannel("Local"))
        assertFalse(route.inGlobal(serverOn = true, reply = false))
        assertTrue(route.inGame)
        assertEquals(listOf("Local"), route.counted(serverOn = true).channels)
    }

    @Test
    fun aModsLineIsItsOnlyUnlessNews() {
        val own = Route(ad = false, player = false, owners = listOf("Arena"), theirs = true)
        assertTrue(own.inOwner("Arena"))
        assertFalse(own.inServer)
        assertFalse(own.inGame)
        val counted = own.counted(serverOn = true)
        assertEquals(listOf("Arena"), counted.owners)
        assertFalse(counted.server)
        val news = Route(ad = false, player = false, owners = listOf("Arena"))
        assertTrue(news.inServer)
        assertTrue(news.counted(serverOn = true).server)
    }

    @Test
    fun anAdIsSpamsAlone() {
        val route = Route(ad = true, player = true, matches = listOf("Local"))
        assertTrue(route.inSpam)
        assertFalse(route.inGame)
        assertFalse(route.inChannel("Local"))
        assertFalse(route.inGlobal(serverOn = true, reply = false))
        val counted = route.counted(serverOn = true)
        assertTrue(counted.spam)
        assertTrue(counted.channels.isEmpty())
    }

    @Test
    fun aChannelsNewsIsGlobalsToo() {
        val route = Route(ad = false, player = false, matches = listOf("Arena"), elsewhere = false)
        assertTrue(route.inChannel("Arena"))
        assertTrue(route.inGlobal(serverOn = false, reply = false))
    }

    @Test
    fun aChannelKeptApartHasItsLinesAlone() {
        val route = Route(ad = false, player = false, owners = listOf("Arena"), theirs = true)
        assertTrue(route.inChannel("Arena"))
        assertFalse(route.inGame)
        assertFalse(route.inGlobal(serverOn = false, reply = false))
    }
}
