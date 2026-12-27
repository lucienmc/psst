package dev.psst.ui

import dev.pane.FlatButton
import dev.pane.Input
import dev.pane.PaneScreen
import dev.pane.Theme
import dev.psst.Psst
import dev.psst.compat.Game
import dev.psst.server.Consent
import dev.psst.server.Pack
import dev.psst.server.Packs
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import java.nio.file.Files

/**
 * A pack read: what it does, as [Consent] tells it, or its files. One of yours is accepted or turned off here; a
 * mod's is copied into your folder to be edited.
 */
class PackScreen(private val parent: Screen?, private val pack: Pack) : PaneScreen(Component.literal("Server pack: " + pack.name)) {
    private var scroll = 0
    private var files = false

    private val w get() = minOf(360, width - 20)
    private val left get() = (width - w) / 2

    override fun init() {
        val on = Packs.all.any { it.id == pack.id && it.digest == pack.digest }
        val buttons = ArrayList<FlatButton>()
        fun button(label: String, run: () -> Unit) = FlatButton(0, height - 28, BUTTON, 20, Component.literal(label)) { run() }.also { buttons += it }
        if (pack.from == null) {
            button(if (on) "Turn off" else "Accept") {
                if (on) Packs.refuse(pack) else Packs.accept(pack)
                Psst.reread()
                onClose()
            }.primary = !on
        }
        button(if (files) "What it does" else "Show files") {
            files = !files
            scroll = 0
            rebuildWidgets()
        }
        button(if (pack.from == null) "Open folder" else "Edit a copy") { edit() }
        button("Close") { onClose() }
        var x = (width - buttons.size * (BUTTON + GAP) + GAP) / 2
        for (b in buttons) {
            b.x = x
            addRenderableWidget(b)
            x += BUTTON + GAP
        }
    }

    /** Its folder opened (a zip's, the one it is in); a mod's is first copied into yours. */
    private fun edit() {
        if (pack.from == null) {
            Game.open((if (Files.isDirectory(pack.path)) pack.path else pack.path.parent).toFile())
            return
        }
        val copy = Packs.copyToEdit(pack) ?: return
        Psst.reread()
        Game.open(copy.toFile())
        onClose()
    }

    /** What is shown: a line each, the files' under their names. */
    private fun text(): List<String> {
        if (!files) return Consent.summary(pack)
        val shown = listOf(Pack.MANIFEST to Pack.write(pack.manifest)) +
            listOfNotNull(pack.server?.let { Pack.SERVER to it }) +
            pack.scripts.map { (name, source) -> "${Pack.SCRIPTS}/$name" to source }
        return shown.flatMap { (name, source) -> listOf("== $name ==") + source.replace("\t", "  ").lines() + "" }
    }

    override fun mouseScrolled(x: Double, y: Double, delta: Double): Boolean {
        scroll = (scroll - (delta * LINE * 2).toInt()).coerceAtLeast(0)
        return true
    }

    override fun render(g: GuiGraphics, mx: Int, my: Int, delta: Float) {
        renderBackground(g)
        g.drawCenteredString(font, title, width / 2, 12, Theme.TEXT)
        val where = if (pack.global) "every server" else pack.manifest.addresses.joinToString()
        g.drawString(font, Theme.fit(font, "For $where. " + if (files) "Its files:" else "It does this:", w), left, 30, Theme.MUTED, false)
        val lines = text().flatMap { if (it.isEmpty()) listOf(FormattedCharSequence.EMPTY) else font.split(Component.literal(it), w) }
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
        const val BUTTON = 86
        const val GAP = 6
        const val LINE = 11
    }
}
