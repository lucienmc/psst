package dev.parley.ui

import dev.pane.Theme
import dev.parley.Parley
import dev.parley.ParleyConfig
import dev.parley.chat.DmTabs
import dev.parley.compat.Game
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.util.Mth

/**
 * Where the open chat app lies: most of the screen, a window in its middle with the game around it, or, in the game's
 * look, where the game's own chat is. Its columns
 * are laid out as if it were the screen: drawn translated by [x], [y], given the mouse less those.
 */
object ChatFrame {
    @JvmField var x = 0

    @JvmField var y = 0

    @JvmField var w = 0

    @JvmField var h = 0

    /** Whether it is a window now, not most of the screen. */
    @JvmStatic
    fun windowed(): Boolean = ChatApp.focused() && Parley.config.chatWindow && !gameLook()

    /** Whether the chat app is in the game's own look, open or not. */
    @JvmStatic
    fun gameLook(): Boolean = Parley.config.chatApp && Parley.config.chatLook == ParleyConfig.ChatLook.GAME

    /** Whether the chat is open in the game's own look: over the hotbar's left, tabs over the lines, the game's input. */
    @JvmStatic
    fun inGame(): Boolean = gameLook() && ChatApp.focused()

    /** Behind the game look's lines: black, as opaque as the game's options have its chat's, times [fade]. */
    fun gameBack(fade: Double = 1.0): Int =
        Theme.alpha(0, (255 * Minecraft.getInstance().options.textBackgroundOpacity().get() * fade).toInt().coerceIn(0, 255))

    /** Between the app's columns, and over its input: the game shows there. */
    const val GAP = 4

    /** One of the app's columns: flat and dark, as opaque as the settings say. The lists are only this, whatever is open. */
    fun panel(g: GuiGraphics, x0: Int, y0: Int, x1: Int, y1: Int) =
        g.fill(x0, y0, x1, y1, Theme.alpha(Theme.PANEL, 255 * Parley.config.chatOpacity.coerceIn(0, 100) * 4 / 500))

    /** The messages' column: a [panel] in the open channel's color, a bar of it along the top, to know it at a glance. */
    fun messagePanel(g: GuiGraphics, x0: Int, y0: Int, x1: Int, y1: Int) {
        panel(g, x0, y0, x1, y1)
        tint()?.let { g.fill(x0, y0, x1, y1, Theme.alpha(it, 0x18)) }
        g.fill(x0, y0, x1, y0 + 2, color())
    }

    /** The open channel's color, a DM's purple; null for one that has none (Global, unless the settings give it one). */
    private fun tint(): Int? = DmTabs.selected().let { if (it != null && !it.isCustom) Theme.PURPLE else DmTabs.color(it) }

    /** Whether the channels and the members are at the screen's sides, the window between them only the messages. */
    @JvmStatic
    fun snapped(): Boolean = windowed() && Parley.config.chatWindowSnap

    /** The window's place while [lists] has the screen's; null outside it. */
    private var pane: IntArray? = null

    /** Snapped, the frame is the whole screen, for the channels and the members, until [messages]. */
    @JvmStatic
    fun lists() {
        if (!snapped() || pane != null) return
        pane = intArrayOf(x, y, w, h)
        x = 0
        y = 0
        w = screenW
        h = screenH
    }

    /** The frame back to the messages' window, after [lists]. */
    @JvmStatic
    fun messages() {
        val (px, py, pw, ph) = pane ?: return
        pane = null
        x = px
        y = py
        w = pw
        h = ph
    }

    private var screenW = 0
    private var screenH = 0

    /** Each frame, from the screen's size. */
    @JvmStatic
    fun update(width: Int, height: Int) {
        pane = null
        screenW = width
        screenH = height
        if (inGame()) {
            place(gameBox(width, height))
            return
        }
        if (!windowed()) {
            // without the app, the screen
            place(if (ChatApp.focused()) most(width, height) else intArrayOf(0, 0, width, height))
            return
        }
        val left = ChatTabBar.sideWidth() + GAP
        val right = width - MembersPanel.width(width).let { if (it > 0) it + GAP else 0 }
        place(window(width, height, Parley.config.windowWidth, Parley.config.windowHeight, if (snapped()) left until right else null))
    }

    private fun place(box: IntArray) {
        x = box[0]
        y = box[1]
        w = box[2]
        h = box[3]
    }

    /** In the game's look: the closed chat's lines, as wide and in the same place, up to the open chat's height. */
    private fun gameBox(width: Int, height: Int): IntArray {
        val scale = ChatApp.feedScale()
        val w = Mth.ceil(ChatApp.feedWidth() * scale).coerceIn(minOf(width, GAME_MIN_W), width)
        // a third taller than the game's, for the room its lines are given; Global's preview has its place over it
        val h = ((Game.chatHeight() * scale * 4 / 3).toInt() + ChatApp.CHAT_BOTTOM + HEADER)
            .coerceAtMost(height - ChatApp.PEEK_ROOM).coerceIn(minOf(height, GAME_MIN_H), height)
        return intArrayOf(0, height - h, w, h)
    }

    /** Most of the screen: a margin all round, so it lies over the game as its menus do. */
    internal fun most(width: Int, height: Int): IntArray {
        val m = if (width < 420 || height < 240) 3 else 8
        return intArrayOf(m, m, width - 2 * m, height - 2 * m)
    }

    /** A window [w] by [h] in the screen's middle, as its x, y, width and height; kept [between] the lists at its sides. */
    internal fun window(width: Int, height: Int, w: Int, h: Int, between: IntRange?): IntArray {
        val ww = w.coerceAtLeast(MIN_W).coerceAtMost(width - 2 * GAP)
        val wh = h.coerceAtLeast(MIN_H).coerceAtMost(height - 2 * GAP)
        val x = (width - ww) / 2
        val y = (height - wh) / 2
        if (between == null) return intArrayOf(x, y, ww, wh)
        val left = between.first
        val right = between.last + 1
        val fit = minOf(ww, right - left)
        return intArrayOf(x.coerceIn(left, right - fit), y, fit, wh)
    }

    /** The game behind the settings' previews: a sky and some ground. */
    fun backdrop(g: GuiGraphics, x: Int, y: Int, width: Int, height: Int) {
        val ground = y + height * 2 / 3
        g.fill(x, y, x + width, y + height, Theme.PANEL)
        g.fill(x, y, x + width, ground, Theme.alpha(Theme.CYAN, 0x70))
        g.fill(x, ground, x + width, y + height, Theme.alpha(Theme.GREEN, 0x60))
    }

    /** The settings' preview: the whole screen, small, with the open chat where the settings put it. */
    fun preview(g: GuiGraphics, x: Int, y: Int, width: Int, height: Int) {
        val window = Minecraft.getInstance().window
        val sw = window.guiScaledWidth
        val sh = window.guiScaledHeight
        val scale = minOf(width / sw.toFloat(), height / sh.toFloat())
        g.pose().pushPose()
        g.pose().translate(x + (width - sw * scale) / 2, y.toFloat(), 0f)
        g.pose().scale(scale, scale, 1f)
        backdrop(g, 0, 0, sw, sh)
        if (gameLook()) {
            val (bx, by, bw, bh) = gameBox(sw, sh)
            val bottom = by + bh - ChatApp.CHAT_BOTTOM
            g.fill(bx, by, bx + bw, bottom, gameBack())
            for (i in 0 until 4) g.fill(bx + 4 + i * 30, by + 4, bx + 28 + i * 30, by + 12, Theme.alpha(Theme.TEXT, if (i == 0) 0xC0 else 0x50))
            scribble(g, bx + 6, by + HEADER + 4, bx + bw - 6, bottom - 4)
            g.fill(2, sh - 14, sw - 2, sh - 2, gameBack())
        } else {
            val c = Parley.config
            val members = if (c.membersList) MembersPanel.WIDE + GAP else 0
            val side = ChatTabBar.SIDE + GAP
            val snap = c.chatWindow && c.chatWindowSnap
            if (!c.chatWindow) g.fill(0, 0, sw, sh, Theme.alpha(0, 0x70))
            val box = if (c.chatWindow) window(sw, sh, c.windowWidth, c.windowHeight, if (snap) side until sw - members else null) else most(sw, sh)
            val (lx, ly, lw, lh) = if (snap) intArrayOf(0, 0, sw, sh) else box
            panel(g, lx, ly, lx + ChatTabBar.SIDE, ly + lh)
            scribble(g, lx + 6, ly + HEADER, lx + ChatTabBar.SIDE - 8, ly + lh - 4)
            if (members > 0) {
                panel(g, lx + lw - MembersPanel.WIDE, ly, lx + lw, ly + lh)
                scribble(g, lx + lw - MembersPanel.WIDE + 6, ly + HEADER, lx + lw - 8, ly + lh - 4)
            }
            val x0 = if (snap) box[0] else box[0] + side
            val x1 = box[0] + box[2] - if (snap) 0 else members
            val end = box[1] + box[3]
            panel(g, x0, box[1], x1, end - 18 - GAP)
            g.fill(x0, box[1], x1, box[1] + 3, Theme.TEXT)
            scribble(g, x0 + 6, box[1] + HEADER, x1 - 8, end - 18 - GAP - 4)
            g.fill(x0, end - 18, x1, end, Theme.alpha(0, 0xFF))
        }
        g.pose().popPose()
    }

    /** Rows too small to read, in a preview: a face and a line each, some longer than others. */
    private fun scribble(g: GuiGraphics, x0: Int, y0: Int, x1: Int, y1: Int) {
        var y = y0
        var i = 0
        while (y + 8 <= y1) {
            g.fill(x0, y, x0 + 8, y + 8, Theme.alpha(Theme.TEXT, 0x80))
            g.fill(x0 + 12, y + 2, x0 + 12 + (x1 - x0 - 12) * ROWS[i++ % ROWS.size] / 100, y + 6, Theme.alpha(Theme.TEXT, 0x60))
            y += 14
        }
    }

    private val ROWS = intArrayOf(62, 85, 40, 74, 53)

    /**
     * The channel open, as a color, to know it at a glance: a DM's purple, a channel's own color (Global's, Server's
     * and Spam's from the settings), else white.
     */
    @JvmStatic
    fun color(): Int = tint() ?: Theme.TEXT

    /** The game dimmed behind the app, as behind the game's menus; not behind a window or in the game's look. */
    @JvmStatic
    fun background(g: GuiGraphics) {
        if (ChatApp.focused() && !windowed() && !inGame()) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Theme.alpha(0, 0x70))
    }

    /** The columns' shared header: as tall in each, the same line under it, their boxes at the same height. */
    const val HEADER = 18
    const val BOX_TOP = 3
    const val BOX_BOTTOM = HEADER - 3

    /** The line under a column's header, from [x0] to [x1]. */
    @JvmStatic
    fun headerLine(g: GuiGraphics, x0: Int, x1: Int) = g.fill(x0 + 1, HEADER - 1, x1 - 1, HEADER, Theme.alpha(Theme.TEXT, 0x18))

    /** A scissor in the frame's coordinates: the game's own takes the screen's, whatever the pose. */
    fun scissor(g: GuiGraphics, x0: Int, y0: Int, x1: Int, y1: Int) = g.enableScissor(x0 + x, y0 + y, x1 + x, y1 + y)

    private const val GAME_MIN_W = 220
    private const val GAME_MIN_H = 130
    private const val MIN_W = 360
    private const val MIN_H = 200
}
