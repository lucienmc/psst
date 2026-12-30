package dev.psst.chat

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.TextColor
import net.minecraft.network.chat.contents.TranslatableContents

/** The game's own /msg lines, which it writes gray and italic, made to read as any line. */
object Whispers {
    private const val KEY = "commands.message.display."

    @JvmStatic
    fun readable(line: Component): Component {
        val key = (line.contents as? TranslatableContents)?.key
        if (key?.startsWith(KEY) != true) return line
        return line.copy().withStyle { it.withColor(null as TextColor?).withItalic(false) }
    }
}
