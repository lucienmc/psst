package dev.psst.api

import dev.pane.PopupMenu
import dev.psst.Psst
import dev.psst.chat.DmTabs
import dev.psst.chat.Prompts
import dev.psst.api.ChatLine
import dev.psst.server.Packs
import net.fabricmc.loader.api.FabricLoader
import java.util.regex.Pattern

/**
 * What plugins and scripts added, in one [Registry] a kind, and the plugins started. Each registers through an
 * [api] of its own, which knows whose it is and where it applies. Finding plugins is the one place the loader is
 * asked: the `psst` entrypoint of each mod.
 */
internal object Plugins {
    private val profiles = Registry<ServerProfile>()
    private val channels = Registry<Channel>()
    private val playerMenus = Registry<(String) -> List<MenuItem>>()
    private val serverMenus = Registry<() -> List<MenuItem>>()
    private val groups = Registry<(ListedPlayer) -> PlayerGroup?>()
    private val ownLines = Registry<(String) -> Boolean>()
    private val hides = Registry<Pattern>()
    private val commands = Registry<Pair<String, (String) -> Unit>>()
    private val lineListeners = Registry<(LineEvent) -> Unit>()
    private val dmListeners = Registry<(String, String) -> Unit>()
    private val sentListeners = Registry<() -> Unit>()
    private val tabHiders = Registry<() -> Boolean>()
    private val all = listOf(
        profiles, channels, playerMenus, serverMenus, ownLines, hides, lineListeners, dmListeners, sentListeners, tabHiders, commands, groups,
    )

    /** The mods whose plugin was found: their name, and whether it started. */
    val started = ArrayList<Pair<String, Boolean>>()

    /** Starts every plugin; one that fails is logged and skipped. */
    fun start() {
        for (container in FabricLoader.getInstance().getEntrypointContainers("psst", PsstPlugin::class.java)) {
            val id = container.provider.metadata.id
            val ok = runCatching { container.entrypoint.onPsst(api(id)) }
                .onFailure { Psst.LOG.error("The plugin of {} failed to start", id, it) }
                .isSuccess
            started += container.provider.metadata.name to ok
        }
    }

    /** The [PsstApi] of [owner], what it registers applying where [scope] says. */
    fun api(owner: String, scope: Scope = Scope.EVERYWHERE): PsstApi = Api(owner, scope)

    /** Everything of the owners [whose] says, gone. */
    fun remove(whose: (String) -> Boolean) {
        for (registry in all) registry.remove(whose)
    }

    private class Api(private val owner: String, private val scope: Scope) : PsstApi {
        override fun forServers(vararg addresses: String): PsstApi = Api(owner, Scope(addresses.toList()))

        override fun profile(profile: ServerProfile) = profiles.add(owner, scope, profile)

        override fun channel(channel: Channel) = channels.add(owner, scope, channel)

        override fun playerMenu(items: (String) -> List<MenuItem>) = playerMenus.add(owner, scope, items)

        override fun serverMenu(items: () -> List<MenuItem>) = serverMenus.add(owner, scope, items)

        override fun groupPlayers(group: (ListedPlayer) -> PlayerGroup?) = groups.add(owner, scope, group)

        override fun ownLines(owns: (String) -> Boolean) = ownLines.add(owner, scope, owns)

        override fun hideLines(pattern: Regex) = hides.add(owner, scope, pattern.toPattern())

        override fun prompt(prompt: Prompt): Registration {
            Prompts.show(prompt)
            return Registration { Prompts.dismiss(prompt) }
        }

        override fun prompts(): List<Prompt> = Prompts.live()

        override fun subServer(): String? = Psst.profile().subServer()

        override fun refresh() = DmTabs.channelsChanged()

        override fun command(name: String, run: (String) -> Unit) = commands.add(owner, scope, name.lowercase() to run)

        override fun onLine(listener: (LineEvent) -> Unit) = lineListeners.add(owner, scope, listener)

        override fun onDm(listener: (String, String) -> Unit) = dmListeners.add(owner, scope, listener)

        override fun onSent(listener: () -> Unit) = sentListeners.add(owner, scope, listener)

        override fun hideTabList(hides: () -> Boolean) = tabHiders.add(owner, scope, hides)
    }

    // ---- what Psst asks of them, of those that apply on the server we are on

    /** The plugin's profile for a server by its [address], lowercased. */
    fun profile(address: String): ServerProfile? = profiles.at(address).firstOrNull { it.matches(address) }

    /** The channels plugins and scripts add here, after the config's own. */
    fun channels(): List<Channel> = channels.at(Packs.address())

    /** Items for a player's right-click menu, wherever it opens. */
    fun playerItems(name: String): List<PopupMenu.Item> = playerMenus.at(Packs.address()).flatMap { m -> m(name).map(::item) }

    /** Items for # Server's right-click menu. */
    fun serverItems(): List<PopupMenu.Item> = serverMenus.at(Packs.address()).flatMap { m -> m().map(::item) }

    /** The group a plugin or script puts a listed player in here, or null. */
    fun group(player: ListedPlayer): PlayerGroup? = groups.at(Packs.address()).firstNotNullOfOrNull { group ->
        runCatching { group(player) }.onFailure { Psst.LOG.warn("A plugin's grouping failed", it) }.getOrNull()
    }

    /** Whether a line, formatting stripped, is a plugin's own: no player's whatever it looks like. */
    fun owns(text: String): Boolean = ownLines.at(Packs.address()).any { it(text) }

    /** Whether a plugin or script keeps a line, formatting stripped, out of the chat. */
    fun hides(text: String): Boolean = hides.at(Packs.address()).any { it.matcher(text).find() }

    /** Whether a plugin shows something else on the player list's key. */
    @JvmStatic
    fun hidesTabList(): Boolean = tabHiders.at(Packs.address()).any { it() }

    /** Runs the command typed, without its "/", if a plugin or script has it here: then it isn't the server's. */
    @JvmStatic
    fun command(typed: String): Boolean {
        val name = typed.substringBefore(' ').lowercase()
        val run = commands.at(Packs.address()).firstOrNull { it.first == name }?.second ?: return false
        runCatching { run(typed.substringAfter(' ', "")) }.onFailure { Psst.LOG.warn("A plugin's command failed", it) }
        return true
    }

    /** You sent a chat message (not a command). */
    @JvmStatic
    fun sent() = notify(sentListeners) { it() }

    /** A DM came in from [from]. */
    fun dm(from: String, message: String) = notify(dmListeners) { it(from, message) }

    /** A new line, to those listening. */
    fun line(text: String, chat: ChatLine?) {
        val event = LineEvent(text, chat)
        notify(lineListeners) { it(event) }
    }

    /** A listener that throws is logged and skipped, not let into the chat. */
    private fun <T> notify(listeners: Registry<T>, call: (T) -> Unit) {
        for (l in listeners.at(Packs.address())) runCatching { call(l) }.onFailure { Psst.LOG.warn("A plugin's listener failed", it) }
    }

    fun item(i: MenuItem) = PopupMenu.Item(i.label, i.icon, checked = i.checked, danger = i.danger) { i.action() }
}
