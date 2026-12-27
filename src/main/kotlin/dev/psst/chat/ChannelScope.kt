package dev.psst.chat

import dev.psst.PsstConfig

/**
 * Which channels there are where we are: the player's own first, then those of the server's preset. One of a name
 * only, so the player's takes the preset's place (turned off, it hides it). A channel says where it is: the server's
 * address ([PsstConfig.ChatTab.address], the player's only) and, on a network, which of its servers
 * ([PsstConfig.ChatTab.servers]); while that server isn't known, a channel tied to some isn't there.
 */
object ChannelScope {
    fun pick(own: List<PsstConfig.ChatTab>, preset: List<PsstConfig.ChatTab>, address: String?, server: String?): List<PsstConfig.ChatTab> {
        fun onServer(tab: PsstConfig.ChatTab) = tab.serverList().let { it.isEmpty() || server?.lowercase() in it }
        val here = own.filter { it.address.isBlank() || address?.contains(it.address.trim(), ignoreCase = true) == true }
        return (here + preset).filter { it.name.isNotBlank() && onServer(it) }.distinctBy { it.name.lowercase() }.filter { it.enabled }
    }
}
