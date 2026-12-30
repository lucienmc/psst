package dev.psst.ui

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import java.util.Optional

/** Vanilla's "<Bob> hi" as "Bob: hi", for where a line is shown as the server wrote it. */
object Brackets {
    /**
     * [line], which ends in [message], without the angle brackets around its sender and with a colon after them,
     * styles and legacy § codes kept. As it was if it isn't of that shape.
     */
    fun unbracket(line: Component, message: String): Component {
        val plain = ChatFormatting.stripFormatting(line.string) ?: return line
        if (!plain.startsWith("<") || !plain.endsWith("> $message")) return line
        val close = plain.length - message.length - 2
        val out = Component.empty()
        var seen = 0
        line.visit<Unit>({ style, s ->
            val kept = StringBuilder()
            var i = 0
            while (i < s.length) {
                if (s[i] == '§' && i + 1 < s.length) {
                    kept.append(s, i, i + 2)
                    i += 2
                    continue
                }
                if (seen == close) {
                    kept.append(':')
                } else if (seen != 0) {
                    kept.append(s[i])
                }
                seen++
                i++
            }
            if (kept.isNotEmpty()) out.append(Component.literal(kept.toString()).withStyle(style))
            Optional.empty()
        }, Style.EMPTY)
        return out
    }
}
