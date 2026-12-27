package dev.psst.api

import dev.psst.api.ChatLine

/**
 * What a plugin can do to Psst: it is handed this once, from [PsstPlugin.onPsst], and registers what it adds, each
 * registration a [Registration] to take it away again.
 * Everything here takes plain values and Psst's own types, never the game's or a loader's, so a plugin, or a script
 * built on it, does not depend on either.
 */
interface PsstApi {
    /** The same, what is registered through it applying only on servers whose address has one of [addresses] in it. */
    fun forServers(vararg addresses: String): PsstApi

    /** A server's chat, used while connected to an address it [ServerProfile.matches]. */
    fun profile(profile: ServerProfile): Registration

    /** A channel between the config's own and Spam. */
    fun channel(channel: Channel): Registration

    /** Items for a player's right-click menu, wherever it opens: [items] is asked each time, with their name. */
    fun playerMenu(items: (String) -> List<MenuItem>): Registration

    /**
     * Groups the members panel and the player list: [group] is asked for each listed player, and again when their
     * name or team changes, or a few seconds on; null leaves them to their rank. The first that answers wins.
     */
    fun groupPlayers(group: (ListedPlayer) -> PlayerGroup?): Registration

    /** Items for # Server's right-click menu. */
    fun serverMenu(items: () -> List<MenuItem>): Registration

    /** Lines, formatting stripped, that look like chat but are not a player's: Psst leaves them as no one's. */
    fun ownLines(owns: (String) -> Boolean): Registration

    /** Lines, formatting stripped, that [pattern] finds anywhere stay out of the chat, as a filter of the config's would. */
    fun hideLines(pattern: Regex): Registration

    /** Shows [prompt]; closing the registration takes it away unanswered. */
    fun prompt(prompt: Prompt): Registration

    /** The prompts standing, newest first: for a mod that shows them somewhere of its own too. */
    fun prompts(): List<Prompt>

    /** Which of the network's servers we are on, where the server's pack can tell; else null. */
    fun subServer(): String?

    /** A channel of yours is shown now, or no longer: the chat drawn again. */
    fun refresh()

    /** "/[name] args" typed in the chat runs [run] with what follows the name, and isn't sent to the server. */
    fun command(name: String, run: (args: String) -> Unit): Registration

    /** Called for each new line in the chat, as it comes. */
    fun onLine(listener: (LineEvent) -> Unit): Registration

    /** Called with who sent a DM and what, as it comes (not your own, nor a muted player's). */
    fun onDm(listener: (from: String, message: String) -> Unit): Registration

    /** Called when you send a chat message, not a command. */
    fun onSent(listener: () -> Unit): Registration

    /** While [hides] is true, the player list (Tab) is not drawn: the plugin shows something else on its key. */
    fun hideTabList(hides: () -> Boolean): Registration
}

/** A plugin: found by the `psst` entrypoint of its mod, and given the [PsstApi] when Psst starts. */
fun interface PsstPlugin {
    fun onPsst(api: PsstApi)
}

/** An item of a menu a plugin adds to: [icon] a short glyph, [checked] a check box (null for none), [danger] drawn red. */
class MenuItem @JvmOverloads constructor(
    val label: String,
    val icon: String = "",
    val checked: Boolean? = null,
    val danger: Boolean = false,
    val action: () -> Unit,
)

/** A line that came in: its [text], formatting stripped, and what the server's profile reads from it, null for a server line. */
class LineEvent(val text: String, val chat: ChatLine?)
