package dev.parley.chat

import dev.parley.ParleyConfig.ChatTab
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChannelScopeTest {
    private val global = ChatTab("Global", switch = "global", servers = "economy, skyblock")
    private val local = ChatTab("Local", pattern = "^L ", switch = "local", servers = "economy, skyblock")
    private val preset = listOf(global, local)

    private fun names(own: List<ChatTab> = emptyList(), address: String? = "play.example.net", server: String? = "economy") =
        ChannelScope.pick(own, preset, address, server).map { it.name }

    @Test
    fun presetChannelsOnlyOnTheirServers() {
        assertEquals(listOf("Global", "Local"), names())
        assertEquals(emptyList<String>(), names(server = "mobarena"))
        assertEquals(emptyList<String>(), names(server = null))
    }

    @Test
    fun ownChannelsOnlyAtTheirAddress() {
        val party = ChatTab("Party", pattern = "^P ", prefix = "/pc", address = "example.net")
        assertEquals(listOf("Party"), names(listOf(party), server = "mobarena"))
        assertEquals(listOf("Global", "Local"), names(listOf(party), address = "other.org"))
        assertEquals(listOf("Global", "Local"), names(listOf(party), address = null))
    }

    @Test
    fun ownTakesThePresetsPlace() {
        val mine = ChatTab("local", pattern = "^L ", switch = "l", address = "example.net")
        assertEquals("l", ChannelScope.pick(listOf(mine), preset, "play.example.net", "economy").first().switch)
        assertEquals(listOf("local", "Global"), names(listOf(mine)))
    }

    @Test
    fun ownTurnedOffHidesThePresets() {
        assertEquals(listOf("Global"), names(listOf(ChatTab("Local", enabled = false, address = "example.net"))))
    }
}
