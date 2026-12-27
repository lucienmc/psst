package dev.psst.server

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dev.psst.PsstConfig

/**
 * A server's chat as a file: everything Psst needs to know about one server, read from JSON. The `server.json` of a
 * [Pack], which names it and says which addresses it is for.
 */
class ServerPreset(
    /** What it is called where it is shown: the pack's name, not in the file. */
    @Transient var name: String = "",
    /** Parts of the address it is for, any of them: the pack's, not in the file. */
    @Transient var addresses: List<String> = emptyList(),
    var chat: Chat = Chat(),
    var commands: Commands = Commands(),
    /** A player's line that is the server's after all: [fromStrangers] on its message, from no one ever in the player list. */
    var serverLines: ServerLines = ServerLines(),
    /** How to tell which of a network's servers we are on; null where there is one, or no way. */
    var servers: Servers? = null,
    /** Its chat's words a translation keeps as they are, with what they mean: "is = island". */
    var glossary: List<String> = emptyList(),
    /**
     * The server's chat channels, read as they are, never copied into the settings. One named "Global" says what
     * Global sends and where. Nothing is sent for a channel the preset doesn't list for the server you are on.
     */
    var channels: List<PsstConfig.ChatTab> = emptyList(),
    /** Kinds of lines it offers to hide, on its addresses; off until the player turns one on, unless it says enabled. */
    var filters: List<PsstConfig.ChatFilter> = emptyList(),
    /** "regex => replacement", applied to what you send on its addresses, after your own. */
    var replacements: List<String> = emptyList(),
    /** Regexes on server lines shown over the hotbar instead of in the chat, on its addresses. */
    var actionBar: List<String> = emptyList(),
    /** Items it adds to right-click menus: a player's, and # Server's. */
    var menus: Menus? = null,
    /** Requests the server makes in chat lines and waits on, shown as a banner with buttons instead. */
    var prompts: List<PromptRule> = emptyList(),
) {
    /**
     * Regexes on a line, formatting stripped, with the named groups `name`, `message` and, if it has one, `rank`.
     * Tried in this order: a DM sent, a DM received, a player's line. A line none finds is the server's own.
     */
    class Chat(
        var sent: String? = null,
        var dm: String? = null,
        var line: String? = null,
    )

    /** Commands, without the "/": `{name}` is the player's. */
    class Commands(
        var dm: String = "msg {name} ",
        /** Answers who the server replies to, faster; null for none. */
        var reply: String? = null,
        var ignore: String? = null,
        var maxLength: Int = 256,
        /** The server drops a lone `"` from a DM's message (its commands read quotes): each one is sent doubled. */
        var doubleQuotes: Boolean = false,
        /** The server's answer to a channel switch Psst sends ("Enabled Global Chat."), kept out of the chat. */
        var switchAnswer: String? = null,
        /** Its refusal where the channel isn't, the switch's command in the group `command`: not sent there again. */
        var switchRefused: String? = null,
    )

    class ServerLines(var fromStrangers: String? = null)

    /**
     * A request: one of [asks] starts it; [follow] are the lines that come with it, [timeout] the one of them saying
     * how long it stands (the group `seconds`, else [seconds]), [done] the server's word that it is over, shown over
     * the hotbar. None of these lines reach the chat.
     */
    class PromptRule(
        var title: String = "",
        var asks: List<Ask> = emptyList(),
        var follow: List<String> = emptyList(),
        var timeout: String? = null,
        var seconds: Int = 120,
        var done: List<String> = emptyList(),
        var buttons: List<Button> = emptyList(),
    )

    /** A regex on the request's first line, with the group `name` for who asks, and what the banner says (`{name}`). */
    class Ask(var pattern: String = "", var text: String = "")

    /** Sends [command], `{name}` who asked. */
    class Button(var label: String = "", var command: String = "", var primary: Boolean = false)

    class Menus(var player: List<MenuEntry> = emptyList(), var server: List<MenuEntry> = emptyList())

    /** Sends [command], with `{name}` the player's in a player's menu. [icon] is a short glyph. */
    class MenuEntry(var label: String = "", var command: String = "", var icon: String = "", var danger: Boolean = false)

    /** Lists of players, one JSON document per server at [url] (`{server}` in it), our UUID in its [players] array. */
    class Servers(
        var url: String = "",
        var names: List<String> = emptyList(),
        var players: String = "players",
        /** Its publishing time in seconds, so a list from before a server switch is not believed. */
        var updated: String? = null,
    )

    companion object {
        private val GSON = Gson()
        private val PRETTY = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

        fun read(json: String): ServerPreset = GSON.fromJson(json, ServerPreset::class.java)

        /** The preset as the JSON a file holds, for one made in game. */
        fun write(preset: ServerPreset): String = PRETTY.toJson(preset)
    }
}
