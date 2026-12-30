package dev.psst

import dev.pane.Input
import dev.pane.Theme
import dev.psst.api.Plugins
import dev.psst.api.ServerProfile
import dev.psst.chat.SharedHistory
import dev.psst.chat.ActionBarLines
import dev.psst.chat.ChatFilters
import dev.psst.chat.ChatHistory
import dev.psst.api.ChatLine
import dev.psst.chat.DmAlerts
import dev.psst.chat.DmTabs
import dev.psst.chat.History
import dev.psst.chat.PlayerGroups
import dev.psst.chat.Players
import dev.psst.chat.Replacements
import dev.psst.compat.Game
import dev.psst.compat.PsstSettings
import dev.psst.script.EditorTypes
import dev.psst.script.Scripts
import dev.psst.server.PackPrompts
import dev.psst.server.PackRules
import dev.psst.server.Packs
import dev.psst.server.VanillaProfile
import dev.psst.ui.ChatApp
import dev.psst.ui.ChatFrame
import dev.psst.ui.ChatTabBar
import dev.psst.ui.DmFeed
import dev.psst.ui.PackScreen
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/**
 * Psst: the chat as a chat app. Tabs for DMs and channels, filters, spam, history, alerts, nicknames and notes,
 * the members list. Works on any server with vanilla's chat; a server's own is a pack ([Packs]), or a
 * [ServerProfile] a plugin registers. Plugins add channels, menu items and listeners through [dev.psst.api.PsstApi].
 */
object Psst : ClientModInitializer {
    @JvmField
    val LOG: Logger = LoggerFactory.getLogger("psst")

    private val loader get() = FabricLoader.getInstance()

    val config: PsstConfig by lazy { PsstConfig.load(loader.configDir.resolve("psst.json")) }

    /** The game folder's psst/: what is kept across accounts. Per account, see [accountDir]. */
    val dataRoot: Path by lazy {
        val root = loader.gameDir.resolve("psst")
        Files.createDirectories(root)
        root
    }

    /** Where the accounts' histories are: [dataRoot], or the folder game folders share. */
    val historyRoot: Path get() = if (config.sharedHistory) SharedHistory.root else dataRoot

    // ---- the server and its chat

    /** The chat of the server we are on: a pack's ([Packs]), a plugin's, else vanilla's. */
    fun profile(): ServerProfile {
        val address = Minecraft.getInstance().currentServer?.ip?.lowercase() ?: return VanillaProfile
        return Packs.profiles.firstOrNull { it.matches(address) } ?: Plugins.profile(address) ?: VanillaProfile
    }

    /** Psst's settings, a screen of its own whatever other mods are there: from the chat's gear, Mod Menu, /psst. */
    fun settings(parent: Screen?): Screen = PsstSettings.create(parent)

    /** /psst was typed: the settings open next tick, once the chat it was typed in has closed. */
    private var openSettings = false

    /** In a world, on a server or not: where the chat app, its tabs and DMs work. */
    @JvmStatic
    fun active(): Boolean = Minecraft.getInstance().connection != null

    // ---- the account

    /** UUID of the current (or last) account, null before the first login. */
    var account: String? = null
        private set

    /** The account's own folder, <uuid>/ in [historyRoot]. */
    fun accountDir(): Path {
        val dir = historyRoot.resolve(account!!)
        try {
            Files.createDirectories(dir)
        } catch (e: IOException) {
            LOG.error("Could not create {}", dir, e)
        }
        return dir
    }

    /** What is made from the config (filters, action bar lines, replacements, tabs) made again: after changing it. */
    fun reload() {
        val c = config
        val packs = Packs.here()
        ChatFilters.reload(c, packs)
        ActionBarLines.reload(c, packs)
        Replacements.reload(c, packs)
        PackPrompts.reload(packs)
        PlayerGroups.clear()
        DmTabs.reload()
    }

    /** The packs and scripts read from their files again, and all that is made of them. */
    fun reread() {
        Packs.load()
        PackRules.register()
        reload()
        Scripts.reload()
        PlayerGroups.clear()
    }

    /** /psst packs was typed: the first waiting pack is shown next tick. */
    private var openPack = false

    override fun onInitializeClient() {
        // the mods' packs are all there at this point: their jars are, whatever order mods start in
        Packs.load()
        EditorTypes.write()
        reload()
        Theme.gameLook = ChatFrame::inGame
        PackRules.register()
        Plugins.start()
        Scripts.reload()
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                ClientCommandManager.literal("psst").executes {
                    openSettings = true
                    1
                }.then(
                    ClientCommandManager.literal("reload").executes {
                        reread()
                        it.source.sendFeedback(Component.literal(PREFIX + "Packs and scripts read again: " + Scripts.errors.size + " scripts failed"))
                        1
                    },
                ).then(
                    ClientCommandManager.literal("packs").executes {
                        if (Packs.pending.isEmpty()) openSettings = true else openPack = true
                        1
                    },
                ),
            )
        }
        ChatApp.register()
        ChatHistory.register()
        DmAlerts.register()
        ClientPlayConnectionEvents.JOIN.register { _, _, _ ->
            ChatApp.session = System.currentTimeMillis()
            DmTabs.connected()
            // another server, other packs
            reload()
            // before the server's first line, so it is kept as this server's
            Minecraft.getInstance().player?.let { account = it.uuid.toString() }
            History.tick()
            if (Packs.pending.any { it.matches(Packs.address()) }) {
                Game.show(Component.literal(PREFIX + "A server pack is waiting for you: /psst packs").withStyle(ChatFormatting.GRAY))
            }
        }
        Game.hud("dm_feed", DmFeed::render)
        Game.hud("compact_chat", ChatApp::renderHud)
        Game.hud("dm_widget", ChatTabBar::renderHud)
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            mc.player?.let { account = it.uuid.toString() }
            if (openPack) {
                openPack = false
                Packs.pending.firstOrNull()?.let { Input.open(PackScreen(null, it)) }
            }
            if (openSettings) {
                openSettings = false
                Input.open(settings(null))
            }
            History.tick()
            DmAlerts.tick()
            Players.tick(mc)
            // the preset we are on finds which of its network's servers we are on
            val here = profile()
            for (p in Packs.profiles) p.lists?.tick(mc, p === here && mc.level != null)
            ChatHistory.tick(System.currentTimeMillis())
            Scripts.tick(System.currentTimeMillis())
        }
        ClientLifecycleEvents.CLIENT_STOPPING.register {
            ChatHistory.saveNow()
            Players.save()
        }
    }

    /** Whether a line, formatting stripped, is one Psst must not take for a player's. */
    internal fun isOwnLine(text: String): Boolean = text.startsWith(PREFIX) || Plugins.owns(text)

    /** What Psst's own lines in the chat start with. */
    const val PREFIX = "[Psst] "

    /** Parses with the server's profile; another mod's own lines are no one's. */
    fun parse(text: String): ChatLine? = if (isOwnLine(text)) null else profile().parse(text)
}
