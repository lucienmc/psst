package dev.psst.chat

import dev.psst.api.Prompt
import dev.psst.api.PromptAction

/** The [Prompt]s standing: a pack's ([dev.psst.server.PackPrompts]), a plugin's or a script's. */
object Prompts {
    private val all = ArrayList<Prompt>()

    /** Shows [p], newest first. */
    fun show(p: Prompt) {
        all.add(0, p)
    }

    fun dismiss(p: Prompt) {
        all.remove(p)
    }

    /** Those still standing, newest first. */
    @JvmStatic
    fun live(): List<Prompt> {
        all.removeIf { it.expired() }
        return all.toList()
    }

    /** Runs [a] of [p]: the prompt goes, unless the button keeps it. */
    fun answer(p: Prompt, a: PromptAction) {
        if (!a.keep) dismiss(p)
        a.run()
    }
}
