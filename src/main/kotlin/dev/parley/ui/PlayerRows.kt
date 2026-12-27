package dev.parley.ui

import dev.pane.Slots
import dev.pane.Theme
import dev.parley.Parley
import dev.parley.ParleyConfig.PingStyle
import dev.parley.compat.Game
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics

/** What the player list (Tab), the members list and the sidebar say about a player the same way: their ping, and that they are offline. */
object PlayerRows {
    /** The color of someone offline: [color], faded. */
    fun offline(color: Int): Int = Theme.alpha(color, 0x70)

    /** Someone's face, faded while they are offline. */
    fun face(g: GuiGraphics, name: String, x: Int, y: Int, size: Int, online: Boolean) {
        if (!online) {
            Game.blend(true)
            g.setColor(1f, 1f, 1f, 0.4f)
        }
        Slots.face(g, name, x, y, size)
        g.setColor(1f, 1f, 1f, 1f)
    }

    /** The ping as shown: "?" while unknown, capped at "9999+". */
    fun pingText(ms: Int): String = if (ms <= 0) "?" else if (ms > 9999) "9999+" else ms.toString()

    /** The ping bars' width. */
    private const val BARS_W = 8

    private fun bars() = Parley.config.pingStyle == PingStyle.BARS

    /** How wide [ping] draws, at full size. */
    fun pingWidth(font: Font, ms: Int): Int = if (bars()) BARS_W else font.width(pingText(ms))

    /**
     * The ping as the settings say, its right edge at [right], on the text line at [y]. The number at [numberScale],
     * [numberDrop] lower; the bars always at full size, as smaller ones blur.
     */
    fun ping(g: GuiGraphics, font: Font, right: Int, y: Int, ms: Int, numberScale: Float = 1f, numberDrop: Int = 0) {
        if (bars()) {
            UserCards.bars(g, right - BARS_W, y, ms.takeIf { it > 0 })
        } else {
            val x = right - (font.width(pingText(ms)) * numberScale).toInt()
            Theme.big(g, font, pingText(ms), x.toFloat(), (y + numberDrop).toFloat(), pingColor(ms), numberScale, false)
        }
    }

    /** The ping's color, by how bad it is; grey while unknown. A [Theme] token. */
    fun pingColor(ms: Int): Int = when {
        ms <= 0 -> Theme.FAINT
        ms < 80 -> Theme.GREEN
        ms < 150 -> Theme.YELLOW
        ms < 300 -> Theme.ORANGE
        else -> Theme.RED
    }
}
