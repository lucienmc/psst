package dev.psst

import com.google.gson.GsonBuilder
import dev.psst.chat.SharedHistory
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/** config/psst.json, also edited in game. */
class PsstConfig {
    /** Whose DMs pop up as a toast, with a sound. */
    enum class DmAlerts { EVERYONE, FAVORITES, NOBODY }

    var dmAlerts = DmAlerts.EVERYONE
    var dmSound = true

    /** Whose DMs also make a desktop notification, while the game isn't the focused window. */
    var dmDesktopFor = DmAlerts.FAVORITES

    /** The latest DMs in the chat while it is closed, fading as chat lines do. */
    var dmOverlay = true

    /** Players whose chat tab is always there, first. */
    var favorites: MutableList<String> = ArrayList()

    /** Names given to players' tabs, by their lowercased name. */
    var nicks: MutableMap<String, String> = HashMap()

    /** Notes about players, by their lowercased name. */
    var notes: MutableMap<String, String> = HashMap()

    /** How you rate players, by their lowercased name: 1 chill, -1 a jerk. */
    var vibes: MutableMap<String, Int> = HashMap()

    /** Per player, by lowercased name: toasts on or off whatever [dmAlerts] says for them. */
    var dmToastsFor: MutableMap<String, Boolean> = HashMap()

    /** Per player, by lowercased name: desktop notifications on or off whatever [dmDesktopFor] says for them. */
    var dmDesktopForPlayer: MutableMap<String, Boolean> = HashMap()

    /** A DM tab sends with /r while its player is who the server replies to this connection, which it answers faster. */
    var dmReplyWithR = true

    /** Players' tabs show a dot, green while they are in the server's player list. */
    var dmOnlineDots = true

    /** How a player's ping shows in the members list, the player list and the hover card: in ms, or as three bars. */
    enum class PingStyle { NUMBER, BARS }

    var pingStyle = PingStyle.NUMBER

    /** Ads, player chat said again and again: in their own channel, hidden, or left in the chat. */
    enum class AdsMode { CHANNEL, HIDE, OFF }

    var ads = AdsMode.CHANNEL

    /** The chat drawn as a chat app: Discord's look while open, see ChatApp. */
    var chatApp = true

    /**
     * How the chat app looks: [APP], columns over the screen; or [GAME], the game's own chat with more to it, where
     * the closed chat's lines are, with tabs over them.
     */
    enum class ChatLook { APP, GAME }

    var chatLook = ChatLook.APP

    /** While playing, the chat app's compact feed in place of the game's chat lines. */
    var compactChat = true

    /** A link's card shows its page's title and description, read from the site while the mouse is on it. */
    var linkPreviews = false

    /** Your DeepL API key, for Translate on a message; a free one (DeepL API Free) ends in ":fx". */
    var deeplKey = ""

    /** While playing, a widget in the bottom left corner: who sent DMs you haven't read, and your favorites online. */
    var dmWidget = true

    /** Server lines shown in the action bar instead of the chat: regexes on the line, colors stripped. */
    var actionBarLines: MutableList<String> = ArrayList()

    /** Senders ("[Info] Tip") whose chat-like lines are the server's, marked from a message's right-click menu. */
    var serverSenders: MutableList<String> = ArrayList()

    /** The server's own lines (warps, welcomes, chat games…) in a Server channel, out of Global. */
    var serverChannel = true

    /** While chatting, the players online on the chat's right, as a members list. */
    var membersList = true

    /** The open chat as a window in the screen's middle, the game around it, instead of the whole screen. */
    var chatWindow = false

    /** With the window, the channels and the members at the screen's sides, full height; the window only has the messages. */
    var chatWindowSnap = false

    /** That window's size, in the game's own pixels, so it follows the GUI scale; never more than the screen. */
    var windowWidth = 560

    /** How opaque the open chat's background is, in percent: lower to see more of the game through it. */
    var chatOpacity = 88
    var windowHeight = 340

    /** The open chat's messages, in percent of the game's text size: 50 to 200. */
    var textSize = 100

    /**
     * How the open chat lays out messages: [GROUPED] under a header, the text beside a big face; [SMALL], "Compact" in
     * the settings, the same with a small face and the text under it; [COMPACT], one line each.
     */
    enum class MessageLayout { GROUPED, SMALL, COMPACT }

    var messageLayout = MessageLayout.GROUPED

    /** Where a message's time is: by the name (before it, in one line each), at the right, or only under the mouse. */
    enum class MessageTime { LEFT, RIGHT, HOVER }

    var messageTime = MessageTime.RIGHT

    /** Players' faces by their messages in the open chat. */
    var messageFaces = true

    /** The names and faces by messages, in percent of their layout's own size: 50 to 150. */
    var messageNameSize = 100

    /** The compact chat while playing, in percent of the game's text size; 0 for the game's chat scale. */
    var compactSize = 0

    /** The compact chat's width in pixels; 0 for the game's chat width. */
    var compactWidth = 0

    /** How many lines the compact chat shows at most; 0 for the game's chat height. */
    var compactLines = 0

    /** How long a line stays in the compact chat, in seconds. */
    var compactSeconds = 10

    /** Sending a message (not a command) leaves the chat open for the next. */
    var keepChatOpen = true

    /** `:name` in the input lists symbols, `:name:` becomes one, and there is a picker of them (Ctrl+E). */
    var emoji = true

    /** The Spam channel's unread count in yellow; off, dim. */
    var spamBadge = false

    /** How many days the chat's lines are kept on disk; 0 for always. DMs are kept always. */
    var chatKeepDays = 0

    /** History in [SharedHistory]'s folder, one for every game folder that says so, in place of this one's. */
    var sharedHistory = false

    /** [chatKeepDays], or the shared folder's own where history is shared: one game folder's must not trim all's. */
    var keepDays: Int
        get() = if (sharedHistory) SharedHistory.keepDays else chatKeepDays
        set(value) {
            if (sharedHistory) SharedHistory.keepDays = value else chatKeepDays = value
        }

    /** The built-in channels' colors, by [dev.psst.ui.ChannelColors]' names; empty for their own look. */
    var globalColor = ""

    var serverColor = ""

    var spamColor = ""

    /** Global's unread count in yellow; off, dim. */
    var globalBadge = false

    /** The Server channel's unread count in yellow; off, dim (yellow anyway for a teleport request). */
    var serverBadge = false

    /**
     * Players muted, by lowercased name: no toast, sound or red badge for their DMs, and their messages obscured
     * or hidden as [muteMode] says. Nothing of theirs is deleted.
     */
    var muted: MutableList<String> = ArrayList()

    /** Lines of others saying your name, or one of [mentionNames], lit in yellow. */
    var mentionHighlight = true

    /** Other names you go by in the chat: they count as your account's does. */
    var mentionNames: MutableList<String> = ArrayList()

    var mentionToast = false

    var mentionSound = false

    var mentionDesktop = false

    enum class MuteMode { OBSCURE, HIDE }

    /** Muted players' messages: obscured, a click shows one; or hidden from view altogether. */
    var muteMode = MuteMode.OBSCURE

    /** Members list: its groups' backgrounds tinted with their rank's color. */
    var membersTint = true

    /** Members list folded to faces, by its corner button. */
    var membersNarrow = false

    /** Unfolded by it: names even where that leaves the messages less room than they'd keep. */
    var membersWide = false

    /** Members list groups folded, by their heading. */
    var membersFolded: MutableList<String> = ArrayList()

    /**
     * A chat tab of its own, between Global and the players': the lines its regex finds, formatting
     * stripped. Opening it sends "/<switch>", so that plain chat goes where it says.
     */
    class ChatTab(
        var name: String = "",
        var short: String = "",
        var enabled: Boolean = true,
        var pattern: String = "",
        /** A command without the "/", sent on opening it, for a server that keeps which channel you are in; empty: none. */
        var switch: String = "",
        var badge: Boolean = true,
        /** The network's servers it is there on, comma-separated (economy, skyblock); empty for all. */
        var servers: String = "",
        /** Its color, a name of [dev.psst.ui.ChannelColors]; empty for one picked by its place. */
        var color: String = "",
        /** What stands for it, see [dev.psst.ui.ChannelIcon]: an icon of Pane's or an item of the game's; empty for [short]. */
        var icon: String = "",
        /** Put before each message typed in it: a command ("/pc"), else characters ("!"); empty: none. */
        var prefix: String = "",
        /** Part of the address of the server it is for ("skyblock.net"), for the player's own; empty for every server. */
        var address: String = "",
        /** A regex on its own lines that are in Global too (an event's results); empty for none. */
        var news: String = "",
        /** Its lines are out of everything else, the compact chat and the game's too, but for [news]. */
        var apart: Boolean = false,
        /** Not there until a line of its has come since joining. */
        var whenSeen: Boolean = false,
    ) {
        fun copy() = ChatTab(name, short, enabled, pattern, switch, badge, servers, color, icon, prefix, address, news, apart, whenSeen)

        fun serverList(): List<String> = servers.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    }

    /**
     * The player's own channels, and what they changed of a preset's (see [dev.psst.chat.ChannelScope]). One named
     * "Global" is Global's: what is sent there.
     */
    var chatTabs: MutableList<ChatTab> = ArrayList()

    /** The channels' names as dragged in the sidebar, Global aside, which is first; see [dev.psst.chat.ChannelOrder]. */
    var channelOrder: MutableList<String> = ArrayList()

    /** A kind of server line hidden from the chat: whatever its regex finds in the line, formatting stripped. */
    class ChatFilter(var name: String = "", var enabled: Boolean = true, var pattern: String = "") {
        fun copy() = ChatFilter(name, enabled, pattern)
    }

    /** Spam hidden from the chat, still in the log; edited in game. */
    var chatFilters: MutableList<ChatFilter> = ArrayList()

    /** The packs of yours you accepted, by id: the hash of the files as accepted, so a changed one asks again. */
    var acceptedPacks: MutableMap<String, String> = HashMap()

    /** A sound and a desktop notification for a pack's prompt (a teleport request). */
    var promptAlerts = false

    /**
     * The packs' filters you turned on or off, by "<pack id>/<filter name>", and prompts, by
     * "<pack id>/prompt:<title>"; the rest are as their pack says.
     */
    var packFilters: MutableMap<String, Boolean> = HashMap()

    /** "regex => replacement", applied to what you send: chat, DM tabs and /msg, /r. */
    var replacements: MutableList<String> = ArrayList()

    @Transient
    private var path: Path? = null

    fun save() {
        val path = path ?: return
        try {
            Files.writeString(path, GSON.toJson(this))
        } catch (e: IOException) {
            Psst.LOG.error("Could not save {}", path, e)
        }
    }

    companion object {
        private val GSON = GsonBuilder().setPrettyPrinting().create()

        fun load(path: Path): PsstConfig {
            val created = !Files.exists(path)
            val config = if (created) {
                PsstConfig()
            } else {
                try {
                    GSON.fromJson(Files.readString(path), PsstConfig::class.java)
                } catch (e: Exception) {
                    Psst.LOG.error("Could not read {}, using defaults", path, e)
                    null
                } ?: PsstConfig()
            }
            config.path = path
            config.save()
            return config
        }
    }
}
