package dev.psst.chat

import dev.pane.PopupMenu
import dev.psst.Psst
import dev.psst.PsstConfig
import dev.psst.api.Channel
import dev.psst.api.ChatLine
import dev.psst.api.Plugins
import dev.psst.compat.Game
import dev.psst.server.PresetProfile
import dev.psst.ui.ChannelColors
import dev.psst.ui.ChatPeek
import dev.psst.ui.ChatTabBar
import dev.psst.ui.DmFeed
import net.minecraft.ChatFormatting
import net.minecraft.client.GuiMessageTag
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

/**
 * Chat tabs, one per player DMed. DMs live in their tab only, out of the chat's other
 * lines. While the chat is open on a tab, it shows that conversation, and what is typed goes to that player
 * with /msg. Conversations and open tabs are kept across sessions, see History.
 */
object DmTabs {
    /** A message as the chat was given it, to show again. A record, for the chat's mixin. */
    @JvmRecord
    data class Stored(val message: Component, val addedTime: Int, val tag: GuiMessageTag?, val at: Long = System.currentTimeMillis())

    /** A player's tab, or with [custom] one of the config's own tabs (Local…), which shows the lines [regex] finds. */
    class Tab internal constructor(
        @JvmField val name: String,
        internal val custom: PsstConfig.ChatTab? = null,
        internal val regex: Regex? = null,
        /** Another mod's channel, see [dev.psst.api.PsstApi.channel]. */
        internal val channel: Channel? = null,
    ) {
        val isCustom get() = custom != null

        /** Its letter while playing. */
        val short get() = custom?.short?.ifBlank { null } ?: name.take(1)

        internal val messages = ArrayDeque<Stored>()

        var unread = 0
            internal set(value) {
                field = value
                if (value == 0) urgent = false
            }

        /** Something unread there wants you (a teleport request): its badge red until read, whatever the setting. */
        var urgent = false
            internal set

        /** Oldest first. */
        fun messages(): Iterable<Stored> = messages
    }

    private const val KEPT = 100

    private const val GLOBAL = "Global"

    /** The channels' tabs made so far, each by its settings: the player's, or a preset's. */
    private val made = HashMap<PsstConfig.ChatTab, Tab>()

    /** Unread counts by name, over a [reload]. */
    private val carried = HashMap<String, Int>()

    private fun presetChannels(): List<PsstConfig.ChatTab> = (Psst.profile() as? PresetProfile)?.preset?.channels.orEmpty()

    private fun address(): String? = Minecraft.getInstance().currentServer?.ip?.lowercase()

    /** Global's and the channels' settings where we are, see [ChannelScope]. */
    private fun specs(): List<PsstConfig.ChatTab> =
        ChannelScope.pick(Psst.config.chatTabs, presetChannels(), address(), Psst.profile().subServer())

    private fun isGlobal(spec: PsstConfig.ChatTab) = spec.name.equals(GLOBAL, ignoreCase = true)

    /** What Global sends here; null for nothing. */
    fun global(): PsstConfig.ChatTab? = specs().firstOrNull(::isGlobal)

    private fun tabOf(spec: PsstConfig.ChatTab): Tab? = made[spec] ?: runCatching { Regex(spec.pattern) }.getOrNull()
        ?.takeIf { spec.pattern.isNotBlank() }
        ?.let { regex -> Tab(spec.name, spec, regex).also { it.unread = carried.remove(spec.name) ?: 0 } }
        ?.also { made[spec] = it }

    /** The channels of the player and the preset there on the server we are on. */
    fun here(): List<Tab> = specs().filterNot(::isGlobal).filter { !it.whenSeen || it.name in seen }.mapNotNull(::tabOf)

    /** The channels shown only once a line of theirs came ([PsstConfig.ChatTab.whenSeen]) that have had one. */
    private val seen = HashSet<String>()

    /** A first line of such a channel's brings it in. */
    private fun see(text: String) {
        val come = specs().filter { s -> s.whenSeen && s.name !in seen && tabOf(s)?.regex?.containsMatchIn(text) == true }
        if (come.isEmpty()) return
        come.forEach { seen += it.name }
        channelsChanged()
    }

    /** Where a channel made or changed now is for: the preset's address for this server, else the server's own. */
    fun scope(): String {
        val address = address() ?: return ""
        return (Psst.profile() as? PresetProfile)?.preset?.addresses?.firstOrNull { it.lowercase() in address } ?: address
    }

    /** Whether the preset has a channel by that name, which the player's takes the place of. */
    fun fromPreset(name: String): Boolean = presetChannels().any { it.name.equals(name, ignoreCase = true) }

    /** The config's entry for a channel, to change it: a preset's is copied there first, for this server. */
    fun own(spec: PsstConfig.ChatTab): PsstConfig.ChatTab =
        Psst.config.chatTabs.firstOrNull { it === spec } ?: spec.copy().also {
            it.address = scope()
            Psst.config.chatTabs += it
        }

    /** The channel gone from here: the player's deleted, a preset's turned off. Saved in the config. */
    fun remove(spec: PsstConfig.ChatTab) {
        if (fromPreset(spec.name)) own(spec).enabled = false else Psst.config.chatTabs.removeIf { it === spec }
        Psst.config.save()
        reload()
    }

    private fun isHere(tab: Tab): Boolean = when {
        tab === ads -> Ads.channel()
        tab === server -> serverOn()
        tab.channel != null -> tab.channel.shown()
        else -> !tab.isCustom || tab in here()
    }

    /** The server's own lines (warps, welcomes, chat games…), out of Global into a channel of their own. */
    @JvmField
    val server = Tab("Server", PsstConfig.ChatTab("Server", "S", true, "", "", false, ""))

    fun serverOn(): Boolean = Psst.config.serverChannel

    private val channelTabs = HashMap<Channel, Tab>()

    /** Other mods' channels, each its tab, shown or not. */
    private fun channelTabs(): List<Tab> = Plugins.channels().map { c ->
        channelTabs.getOrPut(c) { Tab(c.name, PsstConfig.ChatTab(c.name, c.short, true, "", "", false, ""), channel = c) }
    }

    /** Where a line that is no DM goes, formatting stripped, see [Route]; [player] as [ServerSenders] tells it. */
    private fun route(text: String, player: Boolean = isPlayer(text)): Route<Tab> {
        val mods = channelTabs().filter { val c = it.channel!!; c.shown() && c.owns(text) }
        val (apart, matches) = here().filter { it.regex!!.containsMatchIn(text) }.partition { it.custom!!.apart }
        return Route(
            ad = Ads.isAd(text),
            player = player,
            owners = mods + apart,
            theirs = mods.any { !it.channel!!.news(text) } || apart.any { !isNews(it, text) },
            matches = matches,
            elsewhere = matches.any { !isNews(it, text) },
        )
    }

    /** Another mod's channel came or went (shown now, or no longer): the chat redrawn. */
    fun channelsChanged() {
        if (isChatOpen) refresh()
    }

    /** Where ads go, see [Ads]: a channel of its own, which sends nothing on opening it. */
    @JvmField
    val ads = Tab("Spam", PsstConfig.ChatTab("Spam", "S", true, "", "", false, ""))

    /** The channels as the player ordered them; else the config's tabs here, Server, other mods', then Ads. */
    fun channels(): List<Tab> {
        val all = here() + listOfNotNull(server.takeIf { serverOn() }) + channelTabs().filter { it.channel!!.shown() } + listOfNotNull(ads.takeIf { Ads.channel() })
        val order = Psst.config.channelOrder
        if (order.isEmpty()) return all
        val names = ChannelOrder.arrange(all.map { it.name }, order)
        return all.sortedBy { names.indexOf(it.name) }
    }

    /** The channel dropped before the [slot]th shown, or at the end; saved in the config. */
    fun moveChannel(tab: Tab, slot: Int) {
        val shown = channels()
        val from = shown.indexOf(tab)
        if (from < 0 || slot == from || slot == from + 1) return
        Psst.config.channelOrder = ChannelOrder.moved(shown.map { it.name }, Psst.config.channelOrder, from, slot).toMutableList()
        Psst.config.save()
    }

    /** The channels, again after the config changed: unread counts kept by name. */
    fun reload() {
        made.values.forEach { carried[it.name] = it.unread }
        made.clear()
        val open = selected
        if (open != null && open.isCustom && open !== ads && open !== server && open.channel == null) selected = here().firstOrNull { it.name == open.name }
        if (isChatOpen) refresh()
    }

    /** The command of a prefix that is one ("/pc"), without the "/"; null for none. */
    private fun prefixCommand(spec: PsstConfig.ChatTab?): String? =
        spec?.prefix?.trim()?.takeIf { it.startsWith("/") && it.length > 1 }?.substring(1)

    /** The characters a prefix puts before the text ("!"); null for none, or a command. */
    private fun prefixText(spec: PsstConfig.ChatTab?): String? = spec?.prefix?.takeIf { it.isNotBlank() && !it.trim().startsWith("/") }

    /** The open channel's settings: Global's with none open; null in a DM or with nothing to say. */
    private fun openSpec(): PsstConfig.ChatTab? {
        val tab = selected() ?: return global()
        return tab.custom
    }

    /** [text] with the open channel's characters before it, for chat that has none yet; commands as they are. */
    @JvmStatic
    fun prefixed(text: String): String {
        if (!Psst.active() || text.startsWith("/")) return text
        val prefix = prefixText(openSpec()) ?: return text
        return if (text.startsWith(prefix)) text else prefix + text
    }

    /**
     * What typed [text] is sent as from the open tab, a command without its /; null to send it as chat.
     * Global and the custom tabs: chat, the channel switched on opening them; a player: /r while they are who the
     * server replies to (it answers /r faster), else /msg and their name. Not /w: it takes "quoted" words as one
     * argument, quotes dropped. Shown at once in their tab, greyed, until the server's echo takes its place.
     */
    @JvmStatic
    fun outgoing(text: String): String? {
        if (!Psst.active()) return null
        val tab = selected() ?: return prefixCommand(global())?.let { ("$it " + text).take(MAX_COMMAND) }
        // a channel with its own command: what is typed goes behind it
        tab.channel?.prefix()?.let { return ("$it " + text).take(MAX_COMMAND) }
        if (tab.isCustom) {
            ownSent = Sent(tab, text.removePrefix(prefixText(tab.custom).orEmpty()), System.currentTimeMillis())
            return prefixCommand(tab.custom)?.let { ("$it " + text).take(MAX_COMMAND) }
        }
        val command = (dmPrefix(tab) + Psst.profile().dmMessage(text)).take(MAX_COMMAND)
        // as typed, which is what the server's echo shows
        pending += Pending(tab.name, text, System.currentTimeMillis())
        pendingVersion++
        return command
    }

    /**
     * Who the server sends /r to: the last player DMed or DMed by since connecting. Only from what this connection
     * saw, as the server forgets it when you reconnect.
     */
    private var partner: String? = null

    /** A new connection: the server knows no one to reply to yet. */
    fun connected() {
        partner = null
        // nor which channel you switched to: back to Global rather than show one that what is typed no longer goes to
        if (!selected?.custom?.switch.isNullOrBlank()) selected = null
        pending.clear()
        pendingVersion++
    }

    /** What a DM to the tab's player is sent behind, without the /. */
    private fun dmPrefix(tab: Tab) = Psst.profile().dmPrefix(tab.name, Psst.config.dmReplyWithR && tab.name.equals(partner, ignoreCase = true))

    /** A DM sent, not yet echoed by the server. */
    class Pending(val tab: String, val text: String, val at: Long)

    private val pending = ArrayList<Pending>()

    /** Changes whenever [pending] does, so the chat redraws. */
    var pendingVersion = 0
        private set

    /** How long a DM waits for its echo before it is taken as not sent. */
    private const val PENDING_MS = 20_000L

    /** The tab's DMs still on their way, oldest first; ones waited on too long are dropped. */
    fun pending(tab: Tab): List<Pending> {
        val now = System.currentTimeMillis()
        if (pending.removeIf { now - it.at > PENDING_MS }) pendingVersion++
        return pending.filter { it.tab.equals(tab.name, ignoreCase = true) }
    }

    /** How long what is typed may be: in a player's tab, what the command leaves after "msg name ". */
    @JvmStatic
    fun room(typed: String): Int {
        val tab = selected()
        if (typed.startsWith("/")) return MAX_COMMAND
        tab?.channel?.prefix()?.let { return MAX_COMMAND - it.length - 1 }
        if (tab == null || tab.isCustom) {
            val spec = openSpec()
            prefixCommand(spec)?.let { return MAX_COMMAND - it.length - 1 }
            val prefix = prefixText(spec) ?: return MAX_COMMAND
            return MAX_COMMAND - if (typed.startsWith(prefix)) 0 else prefix.length
        }
        // what the server needs added to the message (doubled quotes) counts too
        return MAX_COMMAND - dmPrefix(tab).length - (Psst.profile().dmMessage(typed).length - typed.length)
    }

    /** What was last typed in a custom tab, so its echo, which comes once the chat has closed, isn't counted unread. */
    private class Sent(val tab: Tab, val text: String, val at: Long)

    private var ownSent: Sent? = null
    private const val ECHO_MS = 10_000L

    /** Whether [text], a line of [tab]'s, is the player's own: by their name, or as the echo of what they just sent there. */
    private fun isOwn(tab: Tab, text: String): Boolean {
        val line = ChatLine.parse(text.replaceFirst(tab.regex!!, ""))
        val me = Minecraft.getInstance().user.name
        if (line?.username != null && line.username.equals(me, ignoreCase = true)) return true
        val sent = ownSent ?: return false
        if (sent.tab !== tab || System.currentTimeMillis() - sent.at > ECHO_MS) return false
        if (!text.endsWith(sent.text)) return false
        ownSent = null
        return true
    }

    /** The longest command the server takes. */
    private val MAX_COMMAND get() = Psst.profile().maxCommand
    private val tabs = ArrayList<Tab>()
    private var selected: Tab? = null
    private var isChatOpen = false

    /** Global's own count: it is no tab. */
    private var globalUnread = 0

    /** The lines in the tab not seen yet, null for Global. */
    fun unread(tab: Tab?): Int = if (tab == null) globalUnread else tab.unread

    /** The tab read, null for Global. */
    private fun read(tab: Tab?) {
        if (tab == null) globalUnread = 0 else tab.unread = 0
    }

    /** Whether a line of the channel's is in Global too. */
    private fun isNews(tab: Tab, text: String): Boolean =
        tab.custom!!.news.takeIf { it.isNotBlank() }?.let { runCatching { Regex(it) }.getOrNull() }?.containsMatchIn(text) == true

    /** Whether a line of Global's is news there: not your own, nor a muted player's. */
    private fun globalNews(text: String): Boolean {
        val name = ChatLine.parse(text)?.username ?: return true
        return !name.equals(Minecraft.getInstance().user.name, ignoreCase = true) && !isMuted(name)
    }

    /** A line that is no DM, counted unread where it went and isn't seen. */
    private fun count(text: String) {
        see(text)
        val counted = route(text).counted(serverOn())
        fun unseen(tab: Tab) = !(tab === selected && isChatOpen)
        for (tab in counted.owners) if (unseen(tab) && !(tab.isCustom && isOwn(tab, text))) tab.unread++
        if (counted.spam && Ads.channel() && unseen(ads)) ads.unread++
        if (counted.server && unseen(server)) server.unread++
        for (tab in counted.channels) if (unseen(tab) && !isOwn(tab, text)) tab.unread++
        if (counted.global && !(isChatOpen && selected() == null) && globalNews(text)) globalUnread++
    }

    /** The line if it is a DM, received or sent; null otherwise. */
    private fun dm(message: Component): ChatLine? {
        if (!Psst.active()) return null
        val line = ChatFormatting.stripFormatting(message.string)?.let(ChatLine::parse)
        return line?.takeIf { it.dm || it.type == ChatLine.Type.SENT }
    }

    /** Keeps a DM in its player's tab, opening the tab if needed. Called for every new chat message. */
    @JvmStatic
    fun record(message: Component, addedTime: Int, tag: GuiMessageTag?) {
        if (Psst.active() && !restored(tag)) {
            // not Psst's own: a script writing one for each line it is told of would be told of it, without end
            ChatFormatting.stripFormatting(message.string)?.takeUnless { it.startsWith(Psst.PREFIX) }?.let { Plugins.line(it, ChatLine.parse(it)) }
        }
        val line = dm(message)
        if (line == null) {
            ChatPeek.add(message)
            if (!Psst.active()) return
            val text = ChatFormatting.stripFormatting(message.string) ?: return
            if (!restored(tag)) {
                count(text)
                Mentions.received(text)
            }
            return
        }
        // A line a chat-history mod (Chat Patches) put back after a restart: already read, and already in
        // the tab's history from our own file, so it's neither news nor a new line to keep
        if (restored(tag)) return
        val tab = tab(line.username!!)
        partner = tab.name
        // the echo of a DM sent from its tab: in place of the greyed one
        if (line.type == ChatLine.Type.SENT) {
            val i = pending.indexOfFirst { it.tab.equals(tab.name, ignoreCase = true) && it.text.trim() == line.message?.trim() }
                .takeIf { it >= 0 } ?: pending.indexOfFirst { it.tab.equals(tab.name, ignoreCase = true) }
            if (i >= 0) {
                pending.removeAt(i)
                pendingVersion++
            }
        }
        tab.messages.addLast(Stored(message, addedTime, tag))
        if (tab.messages.size > KEPT) tab.messages.removeFirst()
        History.save(tab.name, Game.toJson(message))
        DmFeed.add(tab.name, message)
        // what you sent yourself isn't news
        if (line.type == ChatLine.Type.SENT) return
        // read as it comes, when the chat is open on its tab
        val seen = tab === selected && filtering()
        if (!seen) tab.unread++
        if (!seen) DmAlerts.received(tab.name, line.message!!, isFavorite(tab))
        // a muted player is quiet for plugins and scripts too: an automatic answer would reach them
        if (!isMuted(tab.name)) Plugins.dm(tab.name, line.message!!)
    }

    /** Chat Patches tags the lines it restores from its chat log with this log tag. */
    internal fun restored(tag: GuiMessageTag?): Boolean = tag != null && tag.logTag() == "Restored"

    private fun tab(name: String): Tab = tabs().firstOrNull { it.name.equals(name, ignoreCase = true) } ?: open(name)

    /** A new tab, its earlier conversation brought back from the file. */
    private fun open(name: String): Tab {
        val tab = Tab(name)
        tabs += tab
        History.setOpen(name, true)
        // asked before anything new is saved to it, so it holds only what came before
        History.history(name, KEPT) { rows ->
            val now = Minecraft.getInstance().gui.guiTicks
            val earlier = rows.mapNotNull { row ->
                // null for a line this version can't read
                Game.fromJson(row.json)?.let { Stored(it, now, null, row.time) }
            }
            tab.messages.addAll(0, earlier)
            while (tab.messages.size > KEPT) tab.messages.removeFirst()
            if (tab === selected && filtering()) refresh()
        }
        return tab
    }

    /** Another account: its tabs come from its own file. */
    internal fun reset() {
        tabs.clear()
        selected = null
        globalUnread = 0
        made.values.forEach { it.unread = 0 }
        carried.clear()
        ads.unread = 0
        server.unread = 0
        seen.clear()
        // those of the server left, too
        channelTabs.values.forEach { it.unread = 0 }
        if (isChatOpen) refresh()
    }

    /** The tabs the account had open, back as they were. */
    internal fun restore(names: List<String>) {
        for (name in names) tab(name)
    }

    /** Favorites first, then whoever DMed or was DMed, in that order. */
    @JvmStatic
    fun tabs(): List<Tab> {
        // favorites are there from the start, even before they DM
        for (name in Psst.config.favorites) {
            if (tabs.none { it.name.equals(name, ignoreCase = true) }) open(name)
        }
        tabs.sortBy { !isFavorite(it) }
        return tabs
    }

    /** The name given to the player's tab, if any. */
    fun nick(name: String): String? = Psst.config.nicks[name.lowercase()]

    /** What the tab shows: its nick, or the player's name. */
    fun label(tab: Tab): String = nick(tab.name) ?: tab.name

    /** Names the player, in their tab and the members list; blank takes the name away. Saved in the config. */
    fun setNick(name: String, nick: String) {
        val key = name.lowercase()
        if (nick.isBlank()) Psst.config.nicks -= key else Psst.config.nicks[key] = nick.trim()
        Psst.config.save()
    }

    /** Whether the player is in the server's player list, as Tab shows it. */
    fun isOnline(name: String): Boolean =
        Minecraft.getInstance().connection?.onlinePlayers?.any { it.profile.name.equals(name, ignoreCase = true) } == true

    /** Opens the player's tab, a new one if needed, and shows it. */
    fun message(name: String) = select(tab(name))

    /** The open player tab of that name, if any. */
    fun playerTab(name: String): Tab? = tabs.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun isFavorite(name: String): Boolean = Psst.config.favorites.any { it.equals(name, ignoreCase = true) }

    /** Pins the player, or unpins them, tab or not; saved in the config. */
    fun toggleFavorite(name: String) {
        val favorites = Psst.config.favorites
        if (!favorites.removeIf { it.equals(name, ignoreCase = true) }) favorites += name
        Psst.config.save()
    }

    fun isFavorite(tab: Tab): Boolean = isFavorite(tab.name)

    fun toggleFavorite(tab: Tab) = toggleFavorite(tab.name)

    /** The tab open, null for all chat; always null while not connected. */
    @JvmStatic
    fun selected(): Tab? = selected?.takeIf { Psst.active() && isHere(it) }

    /**
     * Opens a tab, null for global; Global and the custom tabs switch the server's chat channel to theirs, every
     * time, even onto the tab already open: the server's channel may have changed since (a /command, a new server).
     */
    fun select(tab: Tab?) {
        selected = tab
        read(tab)
        switchChannel(tab)
        refresh()
    }

    /** When the mod last sent a channel switch, whose "Enabled … Chat." answer stays out of the chat. */
    private var switchedAt = 0L
    private var switchSent = ""
    private const val SWITCH_ANSWER_MS = 5_000L

    /** Switch commands the server we are on refused, not sent again until another server: each one is a new level. */
    private val refusedHere = HashSet<String>()
    private var refusedOn: Any? = null

    private fun switchChannel(tab: Tab?) {
        if (!Psst.active() || tab?.isCustom == false) return
        val command = (if (tab == null) global()?.switch else tab.custom!!.switch).orEmpty().trim().removePrefix("/")
        if (command.isEmpty()) return
        val mc = Minecraft.getInstance()
        val connection = mc.player?.connection ?: return
        if (refusedOn !== mc.level) {
            refusedOn = mc.level
            refusedHere.clear()
        }
        if (command.substringBefore(' ').lowercase() in refusedHere) return
        Game.sendCommand(command)
        switchedAt = System.currentTimeMillis()
        switchSent = command.substringBefore(' ').lowercase()
    }

    /**
     * The server's answer to a channel switch the mod sent, hidden once; a refusal (a server without the channel:
     * no /global in the Nether) is remembered for this server. What they look like is the server's preset's.
     */
    @JvmStatic
    fun hidesSwitchAnswer(text: String): Boolean {
        if (System.currentTimeMillis() - switchedAt > SWITCH_ANSWER_MS) return false
        val profile = Psst.profile()
        val refused = profile.switchRefused(text)
        if (refused != null) {
            if (refused.lowercase() != switchSent) return false
            refusedHere += switchSent
        } else if (!profile.isSwitchAnswer(text)) {
            return false
        }
        switchedAt = 0L
        return true
    }

    /** Whether the tab's unread count stands out, in yellow: the config's own tabs each say, players unless muted; null for Global. */
    fun badge(tab: Tab?): Boolean = if (tab == null) {
        Psst.config.globalBadge
    } else if (tab.urgent) {
        true
    } else if (tab === server) {
        Psst.config.serverBadge
    } else if (tab === ads) {
        Psst.config.spamBadge
    } else if (tab.channel != null) {
        tab.channel.badge()
    } else tab.custom?.badge ?: !isMuted(tab.name)

    fun isMuted(name: String): Boolean = Psst.config.muted.any { it.equals(name, ignoreCase = true) }

    /** The player muted or not; saved in the config. */
    fun toggleMute(name: String) {
        val muted = Psst.config.muted
        if (!muted.removeIf { it.equals(name, ignoreCase = true) }) muted += name.lowercase()
        Psst.config.save()
    }

    /** Whether the tab is another mod's channel. */
    fun isChannel(tab: Tab?): Boolean = tab?.channel != null

    /** The channel's right-click menu, for another mod's channel. */
    fun channelMenu(tab: Tab) = tab.channel?.menu().orEmpty().map(Plugins::item)

    /** Global, the config's tabs, then the players': as Ctrl+1-9 and Ctrl+Tab go through them. */
    fun order(): List<Tab?> = listOf<Tab?>(null) + channels() + tabs()

    /** Favorites stay, and the config's tabs. */
    fun close(tab: Tab) {
        if (tab.isCustom || isFavorite(tab)) return
        tabs -= tab
        // its conversation stays in the file, back when the tab opens again
        History.setOpen(tab.name, false)
        if (selected === tab) select(null)
    }

    /** The next tab, or the one before: Global, Local, then the players. */
    @JvmStatic
    fun cycle(by: Int) {
        val all = order()
        select(all[Math.floorMod(all.indexOf(selected()) + by, all.size)])
    }

    /** The nth tab, counted from 1: Global, Local, then the players. False if there's none. */
    @JvmStatic
    fun jump(n: Int): Boolean {
        val all = order()
        if (n < 1 || n > all.size) return false
        select(all[n - 1])
        return true
    }

    /** Whether the chat shows one conversation only: a tab is open, and so is the chat. */
    @JvmStatic
    fun filtering(): Boolean = isChatOpen && selected() != null

    /** Whether the chat shows this message now: DMs in their tab, the rest everywhere else. */
    @JvmStatic
    fun shows(message: Component): Boolean {
        val line = dm(message)
        val tab = if (filtering()) selected!! else null
        // a DM is in its player's tab and nowhere else
        if (line != null) return tab != null && tab !== ads && tab !== server && !tab.isCustom && tab.channel == null &&
            tab.name.equals(line.username, ignoreCase = true)
        val route = route(ChatFormatting.stripFormatting(message.string) ?: "")
        return when {
            tab == null -> route.inGame
            tab === ads -> route.inSpam
            tab.channel != null -> route.inOwner(tab)
            tab === server -> route.inServer
            tab.isCustom -> route.inChannel(tab)
            else -> false
        }
    }

    /**
     * The channel a line of Global's or the compact chat's is from, formatting stripped: one of the config's here
     * (Local) or another mod's shown (Arena's news); null for none.
     */
    fun channelOf(text: String): Tab? =
        here().firstOrNull { it.regex!!.containsMatchIn(text) } ?: channelTabs().firstOrNull { val c = it.channel!!; c.shown() && c.owns(text) }

    /** A channel's color, see [ChannelColors]; null for Global, Server and Spam unless the settings give them one. */
    fun color(tab: Tab?): Int? = when {
        tab == null -> ChannelColors.named(Psst.config.globalColor)
        tab === server -> ChannelColors.named(Psst.config.serverColor)
        tab === ads -> ChannelColors.named(Psst.config.spamColor)
        tab.channel != null -> tab.channel.color()
        else -> here().indexOf(tab).takeIf { it >= 0 }?.let { ChannelColors.of(tab.custom!!.color, it) }
    }

    /** How many characters of the line, formatting stripped, are the channel's tag at its start ("[L] "), to leave out. */
    fun tagLength(tab: Tab, text: String): Int = tab.regex?.find(text)?.range?.takeIf { it.first == 0 }?.let { it.last + 1 } ?: 0

    /** Whether a line, formatting stripped, is one of the channels' here (Local's), so not Global's. */
    fun inChannel(text: String): Boolean = here().any { it.regex?.containsMatchIn(text) == true }

    /** A line in # Server wants you: its badge red until read, unless it is open and so read already. */
    fun urgent() {
        if (serverOn() && !(server === selected && isChatOpen)) server.urgent = true
    }

    /** Whether a line, formatting stripped, is a player's chat, not the server's own. */
    private fun isPlayer(text: String): Boolean = ServerSenders.isPlayer(ChatLine.parse(text))

    /**
     * Whether a line, formatting stripped, is the channel's: [tab] null for Global; never a player's tab.
     * [isPlayer] for a player's chat; [isReply] for a server line answering a command just sent, which stays
     * in Global as well as in Server, so the answer is where it was asked.
     */
    fun belongs(text: String, isDm: Boolean, isPlayer: Boolean, isReply: Boolean, tab: Tab?): Boolean {
        if (isDm) return false
        val route = route(text, isPlayer)
        return when {
            tab == null -> route.inGlobal(serverOn(), isReply)
            tab.channel != null -> route.inOwner(tab)
            tab === server -> route.inServer
            tab === ads -> route.inSpam
            tab.isCustom -> route.inChannel(tab)
            else -> false
        }
    }

    /** Whether a line of the other chat belongs in the peek over the tabs: not when the open tab shows it already. */
    fun peeks(message: Component): Boolean {
        val tab = selected() ?: return true
        val route = route(ChatFormatting.stripFormatting(message.string) ?: "")
        if (route.ad) return false
        if (tab.channel != null) return !route.inOwner(tab)
        return !tab.isCustom || tab === ads || tab === server || tab !in route.matches
    }

    /** The chat opened or closed: it shows the open tab, or everything again. */
    @JvmStatic
    fun chatOpen(open: Boolean) {
        val was = filtering()
        isChatOpen = open
        // what came while it was closed is read now, on the channel it opens on
        if (open) read(selected())
        if (!open) {
            PopupMenu.close()
            ChatTabBar.letGo()
        }
        if (was != filtering()) refresh()
    }

    private fun refresh() = Minecraft.getInstance().gui.chat.rescaleChat()
}
