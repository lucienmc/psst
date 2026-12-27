package dev.psst.server

/**
 * What a pack would do that reaches outside the screen, a line each, for the player to read before it is on: what it
 * sends to the server, what it fetches, and what its scripts may do.
 */
object Consent {
    fun summary(pack: Pack): List<String> {
        val lines = ArrayList<String>()
        val preset = pack.preset
        if (pack.global) lines += "Applies on every server, and in singleplayer"
        if (preset != null) {
            // how a server is talked to isn't taken from a pack for every one
            if (!pack.global) server(preset, lines)
            for (replacement in preset.replacements) lines += "Changes what you send: $replacement"
            preset.menus?.let { menus ->
                for (item in menus.player) lines += "\"${item.label}\" on a player sends /${item.command.removePrefix("/")}"
                for (item in menus.server) lines += "\"${item.label}\" in # Server's menu sends /${item.command.removePrefix("/")}"
            }
            for (prompt in preset.prompts) {
                for (button in prompt.buttons) lines += "\"${button.label}\" on \"${prompt.title}\" sends /${button.command.removePrefix("/")}"
            }
        }
        for (script in pack.scripts.keys) lines += "Runs the script $script"
        if (pack.scripts.isNotEmpty() && "send" in pack.manifest.permissions) lines += "Its scripts may send commands and chat"
        if (pack.scripts.isNotEmpty() && "notify" in pack.manifest.permissions) lines += "Its scripts may write in your chat, seen by you only"
        return lines
    }

    /** What it sends to talk on its server, and fetches. */
    private fun server(preset: ServerPreset, lines: MutableList<String>) {
        val commands = preset.commands
        lines += "Sends /${commands.dm}… when you message a player"
        commands.reply?.let { lines += "Sends /$it… when you answer the last one" }
        commands.ignore?.let { lines += "Sends /$it when you ignore a player" }
        for (channel in preset.channels) {
            if (channel.switch.isNotBlank()) lines += "Sends /${channel.switch.removePrefix("/")} when you open #${channel.name}"
            if (channel.prefix.isNotBlank()) lines += "Puts \"${channel.prefix}\" before what you type in #${channel.name}"
        }
        preset.servers?.takeIf { it.url.isNotBlank() }?.let { lines += "Fetches ${it.url} every few seconds, to know which server you are on" }
    }
}
