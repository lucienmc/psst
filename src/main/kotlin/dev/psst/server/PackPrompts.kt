package dev.psst.server

import dev.pane.Theme
import dev.psst.Psst
import dev.psst.api.Prompt
import dev.psst.api.PromptAction
import dev.psst.chat.DmAlerts
import dev.psst.chat.DmTabs
import dev.psst.chat.Prompts
import dev.psst.compat.Game
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents

/** The packs' prompts: a server's request taken out of the chat and shown as a banner with its buttons. */
object PackPrompts {
    private class Rule(val pack: Pack, val rule: ServerPreset.PromptRule) {
        val tracker = PromptTracker(rule)
        var shown: Prompt? = null
        var name = ""
        var text = ""
        var askedAt = 0L

        fun clear() {
            shown?.let(Prompts::dismiss)
            shown = null
        }
    }

    private var rules: List<Rule> = emptyList()

    /** What tells a pack's prompt in [dev.psst.PsstConfig.packFilters], which turns it off. */
    fun key(pack: Pack, rule: ServerPreset.PromptRule): String = "${pack.id}/prompt:${rule.title}"

    /** Those of the packs we are with that are on; what stands of the others goes. */
    fun reload(packs: List<Pack> = Packs.here()) {
        rules.forEach { it.clear() }
        rules = packs.flatMap { pack ->
            pack.preset?.prompts.orEmpty().filter { Psst.config.packFilters[key(pack, it)] ?: true }.map { Rule(pack, it) }
        }
    }

    /** Whether the line is a request's, and so not the chat's: its prompt shown, timed or taken away. */
    fun takes(message: Component, text: String): Boolean {
        val now = System.currentTimeMillis()
        for (r in rules) {
            when (val line = r.tracker.read(text, now)) {
                null -> continue
                is PromptTracker.Line.Asked -> {
                    r.name = line.name
                    r.text = line.text
                    r.askedAt = now
                    show(r, line.ms)
                    alert(r)
                }
                is PromptTracker.Line.Timed -> if (r.shown != null) show(r, line.ms - (now - r.askedAt))
                PromptTracker.Line.Follow -> {}
                PromptTracker.Line.Done -> {
                    r.clear()
                    Minecraft.getInstance().gui.setOverlayMessage(message, false)
                }
            }
            return true
        }
        return false
    }

    private fun show(r: Rule, ms: Long) {
        r.clear()
        val buttons = r.rule.buttons.map { b ->
            PromptAction(b.label, b.primary) { Game.sendCommand(PackRules.command(b.command, r.name)) }
        }
        val nick = DmTabs.nick(r.name)
        val text = if (nick != null) r.text.replace(r.name, nick) else r.text
        val prompt = Prompt(r.rule.title, text, Theme.ORANGE, buttons, r.name.ifEmpty { null }, ms.coerceAtLeast(1))
        r.shown = prompt
        Prompts.show(prompt)
    }

    /** A sound, and a desktop notification while the game isn't the focused window, if asked for in the settings. */
    private fun alert(r: Rule) {
        if (!Psst.config.promptAlerts) return
        Game.uiSound(SoundEvents.NOTE_BLOCK_BELL, 1.2f)
        if (!Minecraft.getInstance().isWindowActive) DmAlerts.notify(r.rule.title, r.text)
    }
}
