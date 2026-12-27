package dev.psst.ui

import dev.pane.FlatButton
import dev.pane.Input
import dev.pane.PaneScreen
import dev.pane.Theme
import dev.psst.Psst
import dev.psst.server.Consent
import dev.psst.server.Pack
import dev.psst.server.Packs
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/** What a pack of yours does, as [Consent] tells it, to accept it or turn it off. */
class PackScreen(private val parent: Screen?, private val pack: Pack) : PaneScreen(Component.literal("Server pack: " + pack.name)) {
    private var scroll = 0

    private val w get() = minOf(360, width - 20)
    private val left get() = (width - w) / 2

    override fun init() {
        val on = Packs.all.any { it.id == pack.id && it.digest == pack.digest }
        addRenderableWidget(
            FlatButton(width / 2 - 104, height - 28, 100, 20, Component.literal(if (on) "Turn off" else "Accept")) {
                if (on) Packs.refuse(pack) else Packs.accept(pack)
                Psst.reread()
                onClose()
            }.also { it.primary = !on },
        )
        addRenderableWidget(FlatButton(width / 2 + 4, height - 28, 100, 20, Component.literal(if (on) "Close" else "Not now")) { onClose() })
    }

    override fun mouseScrolled(x: Double, y: Double, delta: Double): Boolean {
        scroll = (scroll - (delta * LINE * 2).toInt()).coerceAtLeast(0)
        return true
    }

    override fun render(g: GuiGraphics, mx: Int, my: Int, delta: Float) {
        renderBackground(g)
        g.drawCenteredString(font, title, width / 2, 12, Theme.TEXT)
        g.drawString(font, Theme.fit(font, "For " + pack.manifest.addresses.joinToString() + ". It does this:", w), left, 30, Theme.MUTED, false)
        val lines = Consent.summary(pack).flatMap { font.split(Component.literal(it), w) }
        val bottom = height - 36
        scroll = scroll.coerceAtMost(maxOf(0, lines.size * LINE - (bottom - TOP)))
        var y = TOP - scroll
        for (line in lines) {
            if (y >= TOP && y + LINE <= bottom) g.drawString(font, line, left, y, Theme.TEXT)
            y += LINE
        }
        super.render(g, mx, my, delta)
    }

    override fun onClose() {
        Input.open(parent)
    }

    override fun isPauseScreen(): Boolean = false

    private companion object {
        const val TOP = 46
        const val LINE = 11
    }
}
