package dev.psst.chat

import dev.pane.Input
import dev.psst.Psst
import dev.psst.api.ChatLine
import dev.psst.compat.Game
import dev.psst.server.VanillaProfile
import dev.psst.ui.DmToast
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.sounds.SoundEvents
import java.util.concurrent.ConcurrentHashMap

/**
 * Another player saying your name, or one of the other names you go by: their line is lit, and alerts if asked.
 * Where no pack knows the server, a line in a format Psst can't read counts too, when a player we have seen heads it.
 */
object Mentions {
    private const val SOUND_EVERY_MS = 1_500L
    private const val HEAD_MAX = 64

    private val SEPARATOR = Regex("""[:»›|>➤➜→]|\s-\s""")
    private val WORD = Regex("""\.?\w{1,16}""")
    private val words = ConcurrentHashMap<String, Regex>()

    private var lastAlert = 0L

    class Mention(val from: String, val message: String)

    private fun names(): List<String> = listOf(Minecraft.getInstance().user.name) + Psst.config.mentionNames

    /** The mention [text], a line read as [line], makes of you; null if none, or theirs is muted. */
    fun of(text: String, line: ChatLine?): Mention? {
        val names = names()
        // most lines don't have your name: told first, and cheaply
        if (names.none { it.isNotBlank() && text.contains(it.trim(), ignoreCase = true) }) return null
        val said = when {
            line != null -> {
                val from = line.username?.takeIf { ServerSenders.isPlayer(line) } ?: return null
                if (names.first().equals(from, ignoreCase = true)) return null
                Mention(from, line.message ?: return null)
            }
            Psst.profile() === VanillaProfile -> unread(text, names.first(), Players::everSeen) ?: return null
            else -> return null
        }
        return said.takeIf { has(it.message, names) && !DmTabs.isMuted(it.from) }
    }

    /** Whether one of [names] is in [message], as a word of its own. */
    fun has(message: String, names: List<String>): Boolean = names.any { name ->
        name.isNotBlank() && words.getOrPut(name.trim()) {
            Regex("""(?<![\w.])${Regex.escape(name.trim())}(?!\w)""", RegexOption.IGNORE_CASE)
        }.containsMatchIn(message)
    }

    /**
     * A line of no known format as someone's chat: the last word before a separator is a player [known] to us, and not
     * [me]. "Bob | hi" is Bob's, "Bob paid you: 5" nobody's.
     */
    fun unread(text: String, me: String, known: (String) -> Boolean): Mention? {
        for (at in SEPARATOR.findAll(text)) {
            if (at.range.first > HEAD_MAX) break
            val head = text.substring(0, at.range.first).trimEnd { !it.isLetterOrDigit() && it != '_' }
            val name = WORD.findAll(head).lastOrNull()?.takeIf { it.range.last == head.lastIndex }?.value ?: continue
            if (!known(name)) continue
            if (name.equals(me, ignoreCase = true)) return null
            return Mention(name, text.substring(at.range.last + 1).trim())
        }
        return null
    }

    /** A new line, not yet seen: a toast, a sound and a desktop notification, each if turned on. */
    internal fun received(text: String) {
        val c = Psst.config
        if (!c.mentionToast && !c.mentionSound && !c.mentionDesktop) return
        val now = System.currentTimeMillis()
        // what the server hands over on joining, and ads, are no one calling you
        if (DmAlerts.quiet(now) || Ads.isAd(text)) return
        val said = of(text, ChatLine.parse(text)) ?: return
        // once for a burst
        if (now - lastAlert < SOUND_EVERY_MS) return
        lastAlert = now
        val mc = Minecraft.getInstance()
        val who = DmTabs.nick(said.from) ?: said.from
        // with the chat open it is in front of you
        if (c.mentionToast && Input.screen() !is ChatScreen) DmToast.notice("$who mentioned you", said.message)
        if (c.mentionSound) Game.uiSound(SoundEvents.NOTE_BLOCK_PLING, 1.6f)
        if (c.mentionDesktop && !mc.isWindowActive) DmAlerts.notify("$who mentioned you", said.message)
    }
}
