package dev.psst.server

import dev.psst.api.MenuItem
import dev.psst.api.Plugins
import dev.psst.api.Scope
import dev.psst.compat.Game

/** What a pack adds that is registered as a plugin's would be, on its addresses: its menu items. */
object PackRules {
    private const val OWNER = "pack:"

    /** Every pack's again, after they were read. */
    fun register() {
        Plugins.remove { it.startsWith(OWNER) }
        for (pack in Packs.all) {
            val menus = pack.preset?.menus ?: continue
            val api = Plugins.api(OWNER + pack.id, Scope(pack.manifest.addresses))
            if (menus.player.isNotEmpty()) api.playerMenu { name -> menus.player.map { item(it, name) } }
            if (menus.server.isNotEmpty()) api.serverMenu { menus.server.map { item(it, null) } }
        }
    }

    /** The command with the player's name in it, without its "/". */
    fun command(template: String, name: String?): String = template.removePrefix("/").replace("{name}", name.orEmpty())

    private fun item(entry: ServerPreset.MenuEntry, name: String?) =
        MenuItem(entry.label, entry.icon, danger = entry.danger) { Game.sendCommand(command(entry.command, name)) }
}
