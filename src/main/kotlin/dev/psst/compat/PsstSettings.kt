package dev.psst.compat

import dev.pane.Input
import dev.pane.PixelIcon
import dev.pane.Theme
import dev.pane.settings.Lines
import dev.pane.settings.Rows
import dev.pane.settings.Setting
import dev.pane.settings.Settings
import dev.pane.settings.SettingsScreen
import dev.pane.settings.Text
import dev.pane.settings.Toggle
import dev.pane.settings.settings
import dev.psst.Psst
import dev.psst.PsstConfig
import dev.psst.PsstConfig.AdsMode
import dev.psst.PsstConfig.ChatFilter
import dev.psst.PsstConfig.ChatTab
import dev.psst.PsstConfig.DmAlerts
import dev.psst.api.Plugins
import dev.psst.chat.ChatFilters
import dev.psst.chat.DmTabs
import dev.psst.chat.History
import dev.psst.chat.Notes
import dev.psst.chat.Replacements
import dev.psst.chat.Storage
import dev.psst.script.Scripts
import dev.psst.server.PresetProfile
import dev.psst.server.PackPrompts
import dev.psst.server.Packs
import dev.psst.ui.ChannelColors
import dev.psst.ui.ChannelIcon
import dev.psst.ui.ChatApp
import dev.psst.ui.ChatFrame
import dev.psst.ui.PackScreen
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import java.nio.file.Files
import java.nio.file.Path

/** Psst's settings, in Pane's settings kit: a screen of their own ([create]), or pages in a hub's ([settings]). */
object PsstSettings {
    private fun whose(v: DmAlerts) = when (v) {
        DmAlerts.EVERYONE -> "Everyone"
        DmAlerts.FAVORITES -> "Favorites"
        DmAlerts.NOBODY -> "Nobody"
    }

    private fun spam(v: AdsMode) = when (v) {
        AdsMode.CHANNEL -> "Own channel"
        AdsMode.HIDE -> "Hidden"
        AdsMode.OFF -> "Left in chat"
    }

    private fun percent(v: Int) = "$v%"

    private fun look(v: PsstConfig.ChatLook) = when (v) {
        PsstConfig.ChatLook.APP -> "Columns"
        PsstConfig.ChatLook.GAME -> "Minecraft"
    }

    /** What only the chat app's style has: shown for it alone. */
    private fun app() = Psst.config.chatApp && Psst.config.chatLook == PsstConfig.ChatLook.APP

    /** What sizes the closed chat, and the open one in the game's look, which has its lines. */
    private fun feed() = Psst.config.chatApp && (Psst.config.compactChat || !app())

    /** Why a page has nothing more now, while [shown]. */
    private fun Rows<PsstConfig>.note(text: String, shown: () -> Boolean) =
        custom("", 14, { g, x, y, w ->
            val font = Minecraft.getInstance().font
            g.drawString(font, Theme.fit(font, text, w), x, y + 5, Theme.MUTED, false)
        }) { shownIf = shown }

    private fun layout(v: PsstConfig.MessageLayout) = when (v) {
        PsstConfig.MessageLayout.GROUPED -> "Grouped"
        PsstConfig.MessageLayout.SMALL -> "Compact"
        PsstConfig.MessageLayout.COMPACT -> "One line each"
    }

    private fun time(v: PsstConfig.MessageTime) = when (v) {
        PsstConfig.MessageTime.LEFT -> "By the name"
        PsstConfig.MessageTime.RIGHT -> "Right"
        PsstConfig.MessageTime.HOVER -> "On hover"
    }

    private fun ping(v: PsstConfig.PingStyle) = when (v) {
        PsstConfig.PingStyle.NUMBER -> "Number"
        PsstConfig.PingStyle.BARS -> "Bars"
    }

    /** The messages' preview: room for the tallest layout. */
    private const val PREVIEW_H = 108

    /** The screen's and the closed chat's. */
    private const val SCREEN_H = 100
    private const val FEED_H = 72

    /** The tag of a setting that sends something to the server when on. */
    private fun Setting.sends() {
        tag = "Sends"
        tagColor = Theme.YELLOW
    }

    /** The tag of a setting that makes a sound or a notification. */
    private fun Setting.alerts() {
        tag = "Alerts"
        tagColor = Theme.ORANGE
    }

    /** The tag of a setting that sends text off this computer. */
    private fun Setting.online() {
        tag = "Online"
        tagColor = Theme.CYAN
    }

    private fun muteMode(m: PsstConfig.MuteMode) = when (m) {
        PsstConfig.MuteMode.OBSCURE -> "Obscured"
        PsstConfig.MuteMode.HIDE -> "Hidden"
    }

    private fun days(d: Int) = when (d) {
        0 -> "Always"
        365 -> "A year"
        else -> "$d days"
    }

    private fun open(path: Path) = Game.open(path.toFile())

    private fun regexCheck(s: String): String? = ChatFilters.invalid(s)?.let { "Not a valid regex: $it" }

    /** Its own screen. */
    fun create(parent: Screen?): Screen = SettingsScreen(settings(), parent)

    /** The config saved, and what is made from it again. */
    fun save() {
        // lines added and left empty
        for (list in listOf(Psst.config.favorites, Psst.config.muted, Psst.config.serverSenders)) {
            list.replaceAll { it.trim() }
            list.removeIf { it.isEmpty() }
        }
        Psst.config.save()
        Psst.reload()
    }

    /** Its pages: made fresh each time, so the presets' defaults are read again. */
    fun settings(): Settings = settings("Psst", Theme.ACCENT, { Psst.config }, { PsstConfig() }) {
        onChange = { Psst.reload() }
        onSave = ::save

        page("Chat", PixelIcon.CHAT) {
            section {
                toggle("Psst chat", PsstConfig::chatApp) {
                    description = "The open chat with channels, faces, players and a search. Off: the game's own chat"
                }
                toggle("Keep the chat open after sending", PsstConfig::keepChatOpen) {
                    description = "Messages leave it open for the next, as Discord does; commands still close it"
                }
                toggle("Members list while chatting", PsstConfig::membersList) {
                    description = "The players online, on the chat's right while it is open. Hover one for their card, click for the whole card"
                }
                toggle("Members list groups in their rank's color", PsstConfig::membersTint) {
                    description = "Each group's background tinted with its rank's color"
                    shownIf = { Psst.config.membersList }
                }
                choice("Muted players' messages", PsstConfig::muteMode, ::muteMode) {
                    description = "Obscured ones show on a click. Mute someone from their card or a right-click. Their messages are " +
                        "never deleted, only kept from view"
                    keywords = listOf("mute", "ignore", "block", "hide")
                }
            }
            section("Players") {
                choice("Ping", PsstConfig::pingStyle, ::ping) {
                    description = "In the members list, the player list (Tab) and a name's hover card"
                    keywords = listOf("latency", "ms", "bars", "number", "connection")
                }
            }
            section("Links") {
                toggle("Link previews", PsstConfig::linkPreviews) {
                    online()
                    description = "The page's title and description on hovering a link, read from the site, which then " +
                        "sees your IP address. Off: only the address it opens"
                    keywords = listOf("url", "website", "embed", "privacy")
                }
            }
            section("Sorting lines") {
                toggle("Server messages in their own channel", PsstConfig::serverChannel) {
                    description = "Global is then only players' chat. Lines no player wrote go to # Server. Answers to a command " +
                        "you just sent stay where you are"
                }
                choice("Spam", PsstConfig::ads, ::spam) {
                    description = "What players say again and again. Twice by one player, or three times by anyone, within the hour. " +
                        "Numbers and signs don't count, so a changed price is still the same message"
                }
            }
        }

        page("Open chat", PixelIcon.LOOK) {
            section {
                note("Psst chat is off: Chat › Psst chat") { !Psst.config.chatApp }
                choice("Style", PsstConfig::chatLook, ::look) {
                    description = "Columns over the screen, or the game's own chat with more to it. Columns: channels on the left, members on the right. Minecraft: " +
                        "the game's own chat, in its place, with tabs over the lines, faces, cards and menus"
                    shownIf = { Psst.config.chatApp }
                    keywords = listOf("theme", "preset", "vanilla", "discord", "integrated", "look", "app")
                }
            }
            section("Window") {
                custom("", SCREEN_H, { g, x, y, w -> ChatFrame.preview(g, x, y + 2, w, SCREEN_H - 2) }) {
                    shownIf = { Psst.config.chatApp }
                    keywords = listOf("preview")
                }
                toggle("Open chat in a window", PsstConfig::chatWindow) {
                    description = "Smaller, in the middle of the screen, the game around it not dimmed"
                    shownIf = ::app
                }
                toggle("Lists at the screen's sides", PsstConfig::chatWindowSnap) {
                    description = "Channels on the left edge, players on the right, full height; the window only has the messages"
                    shownIf = { app() && Psst.config.chatWindow }
                    keywords = listOf("snap", "dock", "sidebar", "members")
                }
                slider("Window width", PsstConfig::windowWidth, 360..1200) {
                    step = 10
                    description = "In pixels of the game's interface: it follows the GUI scale, and never leaves the screen"
                    shownIf = { app() && Psst.config.chatWindow }
                }
                slider("Window height", PsstConfig::windowHeight, 200..800) {
                    step = 10
                    description = "As its width"
                    shownIf = { app() && Psst.config.chatWindow }
                }
                slider("Background opacity", PsstConfig::chatOpacity, 0..100) {
                    step = 5
                    format = ::percent
                    description = "Lower to see more of the game through the open chat"
                    shownIf = ::app
                    keywords = listOf("transparency", "see-through", "alpha")
                }
            }
            section("Messages") {
                note("Minecraft's style has the closed chat's lines: Closed chat") { Psst.config.chatApp && !app() }
                custom("", PREVIEW_H, { g, x, y, w -> ChatApp.preview(g, x, y + 2, w, PREVIEW_H - 2) }) {
                    shownIf = ::app
                    keywords = listOf("preview", "messages", "time", "faces")
                }
                choice("Layout", PsstConfig::messageLayout, ::layout) {
                    description = "How a message and its sender are laid out. Grouped: a player's messages in a row under their name. Compact: a small face, " +
                        "the text under the name, as wide as the chat. One line each: the name before every message"
                    shownIf = ::app
                    keywords = listOf("small", "cozy", "density", "irc", "slack")
                }
                choice("Time", PsstConfig::messageTime, ::time) {
                    description = "On hover: only for the message under the mouse"
                    shownIf = ::app
                    keywords = listOf("timestamp", "clock", "hour")
                }
                toggle("Faces by messages", PsstConfig::messageFaces) {
                    shownIf = ::app
                    keywords = listOf("head", "avatar", "skin")
                }
                slider("Open chat text size", PsstConfig::textSize, 50..200) {
                    step = 5
                    format = ::percent
                    description = "The open chat's messages, of the game's text"
                    shownIf = ::app
                }
                slider("Name and face size", PsstConfig::messageNameSize, 50..150) {
                    step = 5
                    format = ::percent
                    description = "Beside the text's size. In one line each, up to 100%"
                    shownIf = ::app
                    keywords = listOf("head", "header", "avatar", "scale")
                }
            }
        }

        page("Closed chat", PixelIcon.PLAYING) {
            section {
                note("Psst chat is off: Chat › Psst chat") { !Psst.config.chatApp }
                custom("", FEED_H, { g, x, y, w -> ChatApp.feedPreview(g, x, y + 2, w, FEED_H - 2) }) {
                    shownIf = ::feed
                    keywords = listOf("preview")
                }
                toggle("Faces in closed chat", PsstConfig::compactChat) {
                    keywords = listOf("compact", "while playing")
                    description = "The latest lines with a face for each player, fading as the chat's do"
                    shownIf = { Psst.config.chatApp }
                }
                slider("Closed chat text size", PsstConfig::compactSize, 0..200) {
                    step = 5
                    format = { if (it == 0) "Game's" else "$it%" }
                    description = "The closed chat's lines; at 0, the game's Chat Text Size"
                    shownIf = ::feed
                }
                slider("Width", PsstConfig::compactWidth, 0..400) {
                    step = 10
                    format = { if (it == 0) "Game's" else "$it px" }
                    description = "At 0, the game's chat width"
                    shownIf = ::feed
                }
                slider("Lines", PsstConfig::compactLines, 0..40) {
                    format = { if (it == 0) "Game's" else "$it" }
                    description = "At 0, as many as the game's chat height holds"
                    shownIf = ::feed
                }
                slider("Lines stay for", PsstConfig::compactSeconds, 2..60) {
                    format = { "$it s" }
                    description = "Before fading"
                    shownIf = { Psst.config.chatApp && Psst.config.compactChat }
                }
            }
        }

        page("DMs", PixelIcon.DMS) {
            section("Alerts") {
                choice("Toast for", PsstConfig::dmAlerts, ::whose) {
                    alerts()
                    description = "Whose DMs pop up as a toast. Right-click a player's tab to favorite them, or to set it for them alone"
                }
                choice("Desktop notification for", PsstConfig::dmDesktopFor, ::whose) {
                    alerts()
                    description = "From your system too, while the game isn't the window in front"
                }
                toggle("Sound", PsstConfig::dmSound) { alerts() }
            }
            section("While playing") {
                toggle("Latest DMs in the closed chat", PsstConfig::dmOverlay) {
                    description = "Among its lines, fading like them. Open, they stay in their tabs"
                }
                toggle("DM widget", PsstConfig::dmWidget) {
                    description = "Bottom left: who sent DMs you haven't read, then your favorites, green while online"
                }
            }
            section("Tabs") {
                toggle("Online dot on players' tabs", PsstConfig::dmOnlineDots) {
                    description = "Green while they are in the server's player list (Tab), grey otherwise"
                }
                toggle("Answer with the reply command", PsstConfig::dmReplyWithR) {
                    sends()
                    description = "In a player's tab, /r instead of /msg. Only while they are who you last talked with, and where the " +
                        "server has a reply command"
                    keywords = listOf("/r", "msg")
                }
            }
        }

        // no reset on these: it would drop everyone in one click
        page("Players", PixelIcon.STAR) {
            section {
                add(Lines("Favorites", { Psst.config.favorites }, null)) {
                    description = "Their tabs are always there, first. The star on a player's card adds them too"
                    hint = "Player name"
                    noun = "favorite"
                }
                add(Lines("Muted", { Psst.config.muted }, null)) {
                    description = "No alerts for their DMs, their messages obscured or hidden (Chat page). Nothing is deleted"
                    hint = "Player name"
                    noun = "muted player"
                    keywords = listOf("ignore", "block")
                }
            }
            section("Names and notes") {
                val named = (Psst.config.nicks.keys + Psst.config.notes.keys).sorted()
                if (named.isEmpty()) {
                    custom("", 12, { g, x, y, _ ->
                        g.drawString(Minecraft.getInstance().font, "None yet: give one on a player's card", x, y + 2, Theme.MUTED, false)
                    })
                }
                for (name in named) {
                    add(Text("$name: shown as", { DmTabs.nick(name).orEmpty() }, { DmTabs.setNick(name, it) }, null)) {
                        hint = "Their name"
                        keywords = listOf("nick", "nickname")
                    }
                    add(Text("$name: note", { Notes.get(name).orEmpty() }, { Notes.set(name, it) }, null)) {
                        hint = "Only you see it"
                        wide = true
                    }
                }
            }
        }

        page("Channels", PixelIcon.CHANNELS) {
            section("Built-in channels") {
                swatches("Global", PsstConfig::globalColor, ChannelColors.all) {
                    description = "Its icon in the sidebar, the open chat's tint, and everyone's lines' stripe while playing"
                    none = "Default"
                    keywords = listOf("color", "colour")
                }
                swatches("Server", PsstConfig::serverColor, ChannelColors.all) {
                    description = "Its icon in the sidebar, the open chat's tint, and the server's own lines' stripe while playing"
                    none = "Default"
                    keywords = listOf("color", "colour", "system")
                }
                swatches("Spam", PsstConfig::spamColor, ChannelColors.all) {
                    description = "Its icon in the sidebar, the open chat's tint, and ads' stripe while playing, when they have a channel"
                    none = "Default"
                    keywords = listOf("color", "colour", "ads", "system")
                }
            }
            section("Unread counts in yellow") {
                toggle("Global", PsstConfig::globalBadge) {
                    description = "How many lines came while you were elsewhere, in yellow; off, dim"
                }
                toggle("Server", PsstConfig::serverBadge) {
                    description = "Its unread count in yellow; off, dim. A teleport request is yellow anyway"
                }
                toggle("Spam", PsstConfig::spamBadge) {
                    description = "Its unread count in yellow; off, dim"
                }
            }
            section("Your channels") {
                entries("Channels", PsstConfig::chatTabs, { ChatTab("New channel", "", true, "", "", true, "") }, {
                    description = "Yours, between Global and the players' tabs. A server preset brings its own, which one of these by the same name " +
                        "replaces; one named Global says what Global sends"
                    title = { it.name }
                    enabled = ChatTab::enabled
                    noun = "channel"
                    key = { listOf(it.name, it.short, it.enabled, it.pattern, it.switch, it.badge, it.servers, it.color, it.icon, it.prefix, it.address, it.news, it.apart, it.whenSeen) }
                    copy = { it.copy() }
                }) {
                    text("Name", ChatTab::name) { cleaner = { it.trim() } }
                    text("Letter", ChatTab::short) {
                        description = "Shown for it while playing; its name's first letter if empty"
                        maxLength = 2
                        cleaner = { it.trim() }
                    }
                    text("Icon", ChatTab::icon) {
                        description = "In place of the letter: an item's name, as diamond_sword, or an icon's, as star. Right-click the channel › Edit channel has them all to pick from"
                        hint = "diamond_sword"
                        cleaner = { ChannelIcon.clean(it) }
                        check = { if (ChannelIcon.known(ChannelIcon.clean(it))) null else "No icon or item by that name" }
                    }
                    regex("Lines it shows", ChatTab::pattern) {
                        description = "Found anywhere in the line, formatting stripped: ^\\[L\\] for lines starting with [L]"
                        check = ::regexCheck
                    }
                    regex("Also in Global", ChatTab::news) {
                        description = "Of its lines, those that are in Global too; empty: none"
                        check = ::regexCheck
                    }
                    text("Command on opening", ChatTab::switch) {
                        sends()
                        description = "Sent as /<this> on opening it; empty: nothing"
                        cleaner = { it.trim().removePrefix("/") }
                    }
                    text("Before each message", ChatTab::prefix) {
                        sends()
                        description = "A command, as /pc, or characters, as !, put before what you type in it; empty: nothing"
                        cleaner = { it.trim() }
                    }
                    text("Server address", ChatTab::address) {
                        description = "Only on servers whose address has this in it, as skyblock.net; empty: every server"
                        cleaner = { it.trim().lowercase() }
                    }
                    text("Servers", ChatTab::servers) {
                        description = "Where it is there, comma-separated, as the server names them; empty: everywhere"
                        cleaner = { it.trim() }
                    }
                    swatches("Color", ChatTab::color, ChannelColors.all) {
                        description = "Its lines' stripe while playing, its letter in the sidebar, and the open chat's tint"
                        none = "Automatic"
                    }
                    toggle("Unread badge", ChatTab::badge) {
                        description = "How many of its lines came while it wasn't open"
                    }
                }
            }
        }

        page("Filters", PixelIcon.FILTER) {
            section {
                entries("Hidden lines", PsstConfig::chatFilters, { ChatFilter("New filter", true, "") }, {
                    description = "Server lines hidden from the chat, still in the log. Right-click a line in the chat › " +
                        "Hide lines like this makes one"
                    title = { it.name }
                    enabled = ChatFilter::enabled
                    noun = "filter"
                    key = { Triple(it.name, it.enabled, it.pattern) }
                    copy = { it.copy() }
                }) {
                    text("Name", ChatFilter::name) { cleaner = { it.trim() } }
                    regex("Regex", ChatFilter::pattern) {
                        description = "Found anywhere in the line, formatting stripped: ^ and $ for its start and end, (?i) to ignore case"
                        check = ::regexCheck
                    }
                }
                for (pack in Packs.all) {
                    for (filter in pack.preset?.filters.orEmpty()) {
                        val key = ChatFilters.key(pack, filter)
                        add(
                            Toggle(
                                "${pack.name}: ${filter.name}",
                                { Psst.config.packFilters[key] ?: filter.enabled },
                                { Psst.config.packFilters[key] = it },
                                { filter.enabled },
                            ),
                        ) {
                            description = "The pack's filter, on ${pack.manifest.addresses.joinToString()} only: ${filter.pattern}"
                        }
                    }
                }
                lines("Action bar lines", PsstConfig::actionBarLines) {
                    description = "Server lines shown over the hotbar instead of the chat, a regex each. Right-click one " +
                        "in the chat › Show in action bar adds it"
                    check = ::regexCheck
                }
                add(Lines("Names that are the server", { Psst.config.serverSenders }, null)) {
                    description = "What looks like a player but is the server, as [Info] Tip: its lines go to # Server. " +
                        "Right-click one in the chat › Sort as › Server message adds it"
                    hint = "[Info] Tip"
                    noun = "sender"
                }
                lines("Replacements", PsstConfig::replacements) {
                    description = "Corrections to what you send, in chat, tabs and /msg: regex" + Replacements.ARROW + "replacement"
                    noun = "replacement"
                    hint = "regex" + Replacements.ARROW + "replacement"
                    check = { if (it.isBlank()) null else Replacements.invalid(it) }
                }
            }
        }

        page("Servers", PixelIcon.SERVERS) {
            section("Here") {
                custom("", 12, { g, x, y, _ ->
                    val font = Minecraft.getInstance().font
                    val here = Psst.profile() as? PresetProfile
                    val text = when {
                        Minecraft.getInstance().currentServer == null -> "Not on a server"
                        here == null -> "No pack for this server: the game's own chat format"
                        else -> "${here.preset.name}, " + (here.pack?.from?.let { "from $it" } ?: "your own")
                    }
                    g.drawString(font, text, x, y + 2, if (here != null) Theme.TEXT else Theme.MUTED, false)
                })
            }
            section("Requests") {
                toggle("Sound and notification", PsstConfig::promptAlerts) {
                    alerts()
                    description = "When a pack's request shows (a teleport request); the notification only while the game isn't focused"
                }
                for (pack in Packs.all) {
                    for (rule in pack.preset?.prompts.orEmpty()) {
                        val key = PackPrompts.key(pack, rule)
                        add(
                            Toggle(
                                "${pack.name}: ${rule.title}",
                                { Psst.config.packFilters[key] ?: true },
                                {
                                    Psst.config.packFilters[key] = it
                                    PackPrompts.reload()
                                },
                                { true },
                            ),
                        ) {
                            description = "A banner with buttons in place of the server's lines; off, the lines are in the chat"
                        }
                    }
                }
            }
            section("Packs") {
                for (p in Packs.pending) {
                    action("${p.name} (waiting)", "Review", { Input.open(PackScreen(Input.screen(), p)) }) {
                        description = "New or changed: off until you have read what it does and accepted it"
                    }
                }
                for (p in Packs.all) {
                    val where = p.manifest.addresses.joinToString().ifBlank { "no address" }
                    val from = p.from
                    if (from == null) {
                        action(p.name, "Review", { Input.open(PackScreen(Input.screen(), p)) }) {
                            description = "Yours · $where. What it does, and turning it off"
                        }
                    } else {
                        action(p.name, "Edit a copy", { Packs.copyToEdit(p)?.let(::open) }) {
                            description = "From $from · $where. A copy in your folder takes its place, once read again"
                        }
                    }
                }
                action("Your packs", "Open folder", {
                    runCatching { Files.createDirectories(Packs.userDir) }
                    open(Packs.userDir)
                }) {
                    description = "config/psst/packs: a folder or zip per server, with its chat formats, commands, channels, filters and scripts"
                    keywords = listOf("json", "preset", "pack", "folder")
                }
                action("Read them again", "Reload", { Psst.reread() }) {
                    description = "After editing one: the chat reads its lines with the new formats at once"
                }
            }
        }

        page("Translation", PixelIcon.TRANSLATE) {
            section("On this computer") {
                text("Local model", PsstConfig::translateModel) {
                    description = "An Ollama model, as qwen2.5:3b: nothing leaves your computer. Install Ollama, then " +
                        "ollama pull qwen2.5:3b. Empty: DeepL, on asking only"
                    hint = "qwen2.5:3b"
                    cleaner = { it.trim() }
                    keywords = listOf("ollama")
                }
                toggle("Translate messages as they come", PsstConfig::autoTranslate) {
                    description = "Players' messages in another language than the game's, translated under them. Who " +
                        "writes what is learned as they talk"
                    shownIf = { Psst.config.translateModel.isNotBlank() }
                }
                toggle("On the processor", PsstConfig::translateCpu) {
                    description = "No graphics memory, no effect on frames; 1 to 3 s a line instead of 0.2 s. It loads again when switched"
                    shownIf = { Psst.config.translateModel.isNotBlank() }
                    keywords = listOf("cpu")
                }
                text("Ollama address", PsstConfig::translateUrl) {
                    cleaner = { it.trim() }
                    shownIf = { Psst.config.translateModel.isNotBlank() }
                }
            }
            section("DeepL") {
                text("DeepL API key", PsstConfig::deeplKey) {
                    online()
                    description = "For Translate on a right-click, without a local model: only that message is sent. A free key: deepl.com/pro-api, DeepL API Free, 500,000 characters a month"
                    cleaner = { it.trim() }
                }
            }
            section("Words") {
                lines("Glossary", PsstConfig::glossary) {
                    description = "Words kept as they are, with what they mean, on top of the server's own"
                    hint = "is = island"
                    noun = "word"
                }
            }
        }

        page("History", PixelIcon.CLOCK) {
            section {
                custom("", 34, { g, x, y, _ ->
                    val font = Minecraft.getInstance().font
                    val u = Storage.usage()
                    fun row(label: String, value: String, ry: Int) {
                        g.drawString(font, label, x, ry, Theme.MUTED, false)
                        g.drawString(font, value, x + 150, ry, Theme.TEXT, false)
                    }
                    if (Psst.account == null) {
                        row("This account", "join a server to see it", y + 1)
                    } else {
                        row("This account", Storage.size(u.file), y + 1)
                        row("Kept", "%,d chat lines · %,d DMs".format(u.chat, u.dms), y + 12)
                    }
                    row("All accounts", Storage.size(u.total), y + 23)
                }) {
                    keywords = listOf("size", "storage", "logs", "history", "database", "sqlite", "disk")
                }
                choice("Keep chat lines", PsstConfig::chatKeepDays, listOf(0, 365, 90, 30, 7)) {
                    name = ::days
                    description = "Older ones go when you next join. DMs are kept always"
                    keywords = listOf("logs", "history", "retention", "delete")
                }
                action("Delete chat lines", "Delete", {
                    History.run { it.forget(Long.MAX_VALUE, dms = false) }
                    ChatApp.clearHistory()
                    Storage.stale()
                }) {
                    description = "This account's, all of them. DMs stay"
                    confirm = true
                }
                action("Delete DMs too", "Delete", {
                    History.run { it.forget(Long.MAX_VALUE, dms = true) }
                    ChatApp.clearHistory()
                    Storage.stale()
                }) {
                    description = "This account's chat lines and conversations, all of them. Open tabs stay"
                    confirm = true
                }
                action("Where it's kept", "Open folder", { Game.open(Psst.dataRoot.toFile()) }) {
                    description = "The game folder's psst/: a folder per account, history.db (SQLite) in each"
                    keywords = listOf("logs", "history", "database", "sqlite")
                }
            }
        }

        page("Plugins", PixelIcon.PLUGINS) {
            section("Mods") {
                val mods = Plugins.started
                custom("", maxOf(1, mods.size) * 11 + 1, { g, x, y, _ ->
                    val font = Minecraft.getInstance().font
                    if (mods.isEmpty()) g.drawString(font, "No mod adds to Psst", x, y + 1, Theme.MUTED, false)
                    for ((i, m) in mods.withIndex()) {
                        val (name, ok) = m
                        g.drawString(font, name, x, y + 1 + i * 11, Theme.TEXT, false)
                        val state = if (ok) "running" else "failed to start, see the log"
                        g.drawString(font, state, x + 150, y + 1 + i * 11, if (ok) Theme.GREEN else Theme.RED, false)
                    }
                }) {
                    keywords = listOf("plugin", "mod", "api")
                }
            }
            section("Scripts") {
                action("Your scripts", "Open folder", { open(Scripts.folder()) }) {
                    description = "config/psst/scripts: a .js file each, a plugin in JavaScript with no Java visible. " +
                        "Examples come with Psst's source"
                    keywords = listOf("js", "javascript", "script", "folder")
                }
                action("Read them again", "Reload", { Scripts.reload() }) {
                    description = "After editing one, as /psst reload does"
                }
                for (file in Scripts.allowable()) {
                    val failed = Scripts.errors.lastOrNull { it.first == file }?.second
                    custom(file, 10, { g, x, y, _ ->
                        val font = Minecraft.getInstance().font
                        val (text, color) = when {
                            Scripts.running(file) -> "Running" to Theme.GREEN
                            failed != null -> Theme.fit(font, "Failed: $failed", 360) to Theme.RED
                            else -> "Not read yet: Reload" to Theme.FAINT
                        }
                        g.drawString(font, text, x, y, color, false)
                    })
                    for (toggle in Scripts.toggles(file)) {
                        add(Toggle("$file: ${toggle.label}", toggle.get, toggle.set, { toggle.start }))
                    }
                    add(Toggle("$file may send commands and chat", { Scripts.allows(file, "send") }, { Scripts.allow(file, "send", it) }, { false })) {
                        sends()
                        description = "psst.send: as if you typed it. Off, the script's sends are refused and logged"
                    }
                    add(Toggle("$file may write in the chat", { Scripts.allows(file, "notify") }, { Scripts.allow(file, "notify", it) }, { false })) {
                        description = "psst.notify: a grey line of its own, only you see it"
                    }
                }
            }
        }
    }
}
