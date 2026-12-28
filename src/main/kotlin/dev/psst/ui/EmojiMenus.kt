package dev.psst.ui

import com.mojang.blaze3d.platform.InputConstants
import dev.pane.FlatField
import dev.pane.Hits
import dev.pane.Input
import dev.pane.PopupMenu
import dev.pane.Theme
import dev.psst.Psst
import dev.psst.chat.ChatKeys
import dev.psst.chat.Emoji
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.EditBox

/**
 * Symbols into the open chat's input, two ways: a `:name` typed there lists what it finds over the input (arrows,
 * Tab or Enter take one, Esc leaves it), and the picker, by Ctrl+E or the face at the field's end, has them all.
 */
object EmojiMenus {
    // ---- the list under a `:name`

    /** Listed now, and for which name: none while there is nothing to complete. */
    private var found: List<Emoji.Symbol> = emptyList()
    private var token: Emoji.Token? = null
    private var picked = 0

    /** The colon Esc was pressed on: nothing is listed for it again. */
    private var dismissed = -1
    private val rows = Hits()
    private var listBox: IntArray? = null

    // ---- the picker

    private var field: FlatField? = null
    private var cell = 0
    private var topRow = 0
    private var shown: List<Emoji.Symbol> = emptyList()
    private val cells = Hits()
    private var box = IntArray(4)
    private val button = Hits()

    private val on get() = Psst.config.emoji

    /** The width the button takes of the input's field. */
    fun room(): Int = if (on) BUTTON else 0

    @JvmStatic
    fun isOpen(): Boolean = field != null

    /** Whether the mouse is on the list or the picker, so what is under them sees none. */
    @JvmStatic
    fun covers(mx: Int, my: Int): Boolean = isOpen() || listBox?.let { mx >= it[0] && mx < it[2] && my >= it[1] && my < it[3] } == true

    @JvmStatic
    fun toggle() = if (isOpen()) close() else open()

    private fun open() {
        if (!on) return
        PopupMenu.close()
        val f = FlatField(Minecraft.getInstance().font, 0, 0, COLS * CELL, FIELD_H, "Search symbols")
        f.setMaxLength(30)
        f.focus(true)
        f.setResponder {
            cell = 0
            topRow = 0
            shown = Emoji.matches(it.trim().trim(':'))
        }
        field = f
        shown = Emoji.all
        cell = 0
        topRow = 0
        ChatApp.keysElsewhere(true)
    }

    @JvmStatic
    fun close() {
        if (field == null) return
        field = null
        ChatApp.keysElsewhere(false)
    }

    @JvmStatic
    fun closed() {
        field = null
        forget()
        dismissed = -1
    }

    private fun forget() {
        found = emptyList()
        token = null
        listBox = null
        rows.clear()
    }

    /** What the list is for, read from [input] as it is now: a key may come before the next frame. */
    private fun read(input: EditBox) {
        val now = if (on && input.isFocused && !isOpen()) Emoji.token(input.value, input.cursorPosition) else null
        if (now == null || now.start != dismissed) dismissed = -1
        if (now == null || dismissed >= 0) {
            forget()
            return
        }
        if (now != token) {
            token = now
            picked = 0
            found = Emoji.matches(now.query).take(ROWS)
        }
    }

    /** [symbol] in the place of what is typed from [start] to the cursor. */
    private fun replace(input: EditBox, start: Int, symbol: Emoji.Symbol) {
        input.deleteChars(start - input.cursorPosition)
        input.insertText(symbol.char)
        forget()
    }

    /** Each frame, first: a `:name:` just closed becomes its symbol. */
    @JvmStatic
    fun typed(input: EditBox) {
        if (!on || !input.isFocused) return
        val (start, symbol) = Emoji.closed(input.value, input.cursorPosition) ?: return
        replace(input, start, symbol)
    }

    @JvmStatic
    fun render(g: GuiGraphics, font: Font, input: EditBox, width: Int, mx: Int, my: Int) {
        button.clear()
        cells.clear()
        rows.clear()
        listBox = null
        if (!on || ChannelPalette.isOpen()) return
        if (ChatApp.ownInput()) drawButton(g, font, input, mx, my)
        read(input)
        g.pose().pushPose()
        g.pose().translate(0f, 0f, 400f)
        if (isOpen()) {
            picker(g, font, input, width, mx, my)
        } else if (found.isNotEmpty()) {
            list(g, font, input, width, mx, my)
        }
        g.pose().popPose()
    }

    private fun drawButton(g: GuiGraphics, font: Font, input: EditBox, mx: Int, my: Int) {
        val x = ChatApp.fieldRight(0) - BUTTON + 4
        val y = input.y - 2
        val over = mx in x until x + BUTTON - 2 && my in y until y + 12
        g.pose().pushPose()
        g.pose().translate(0f, 0f, 200f)
        g.drawString(font, "☺", x + 2, input.y, if (over || isOpen()) Theme.YELLOW else Theme.MUTED, false)
        g.pose().popPose()
        button.add(x, y, BUTTON - 2, 12) { toggle() }
    }

    private fun list(g: GuiGraphics, font: Font, input: EditBox, width: Int, mx: Int, my: Int) {
        val start = token?.start ?: return
        val w = found.maxOf { font.width(":${it.name}:") } + 28
        val h = found.size * ROW + 6
        // over its colon, as far as that is on the screen
        val at = input.x + font.width(input.value.substring(0, start))
        val x = at.coerceAtMost(input.x + input.width - w).coerceAtMost(width - w - 2).coerceAtLeast(2)
        val y = input.y - 6 - h
        listBox = intArrayOf(x, y, x + w, y + h)
        Theme.tooltip(g, x, y, w, h)
        found.forEachIndexed { i, symbol ->
            val ry = y + 3 + i * ROW
            val over = mx in x until x + w && my in ry until ry + ROW
            if (i == picked) Theme.well(g, x + 3, ry, w - 6, ROW) else if (over) g.fill(x + 3, ry, x + w - 3, ry + ROW, Theme.HOVER)
            g.drawString(font, symbol.char, x + 8, ry + 2, Theme.TEXT, false)
            g.drawString(font, ":${symbol.name}:", x + 22, ry + 2, if (i == picked) Theme.TEXT else Theme.MUTED, false)
            rows.add(x, ry, w, ROW) { replace(input, start, symbol) }
        }
    }

    private fun picker(g: GuiGraphics, font: Font, input: EditBox, width: Int, mx: Int, my: Int) {
        val f = field ?: return
        val w = COLS * CELL + PAD * 2
        val h = PAD + FIELD_H + 4 + GRID_ROWS * CELL + 4 + 10 + PAD
        // over the input's end in the app's field, over its start where the game has it
        val x = (if (ChatApp.ownInput()) ChatApp.fieldRight(width) + 6 - w else input.x).coerceIn(2, maxOf(2, width - w - 2))
        val y = maxOf(2, input.y - 6 - h)
        box = intArrayOf(x, y, x + w, y + h)
        Theme.tooltip(g, x, y, w, h)
        f.place(x + PAD, y + PAD, w - PAD * 2, FIELD_H)
        f.render(g, mx, my, 0f)

        cell = if (shown.isEmpty()) 0 else cell.coerceIn(0, shown.size - 1)
        topRow = topRow.coerceIn(0, maxOf(0, rowsOf(shown.size) - GRID_ROWS))
        val gy = y + PAD + FIELD_H + 4
        if (shown.isEmpty()) g.drawString(font, "No symbol by that name", x + PAD + 4, gy + 4, Theme.FAINT, false)
        var under: Emoji.Symbol? = null
        for (i in topRow * COLS until minOf(shown.size, (topRow + GRID_ROWS) * COLS)) {
            val symbol = shown[i]
            val cx = x + PAD + i % COLS * CELL
            val cy = gy + (i / COLS - topRow) * CELL
            val over = mx in cx until cx + CELL && my in cy until cy + CELL
            if (over) under = symbol
            if (i == cell) Theme.well(g, cx, cy, CELL, CELL) else if (over) g.fill(cx, cy, cx + CELL, cy + CELL, Theme.HOVER)
            g.drawString(font, symbol.char, cx + (CELL - font.width(symbol.char) + 1) / 2, cy + (CELL - 8) / 2, Theme.TEXT, false)
            cells.add(cx, cy, CELL, CELL) { pick(symbol) }
        }
        val named = under ?: shown.getOrNull(cell)
        val foot = named?.let { ":${it.name}:" } ?: "Esc close"
        Theme.big(g, font, foot, x + PAD + 2f, gy + GRID_ROWS * CELL + 5f, Theme.FAINT, 0.75f, false)
    }

    private fun rowsOf(size: Int) = (size + COLS - 1) / COLS

    /** [symbol] into the input; the picker stays with Shift held, for more. */
    private fun pick(symbol: Emoji.Symbol) {
        val stay = Input.shift()
        ChatApp.insert(symbol.char)
        if (stay) ChatApp.keysElsewhere(true) else field = null
    }

    // ---- input: the picker takes every key and click while open, the list only its own

    @JvmStatic
    fun key(input: EditBox, key: Int, scan: Int, mods: Int): Boolean {
        val f = field
        if (f != null) {
            when (key) {
                InputConstants.KEY_ESCAPE -> if (f.value.isNotEmpty()) f.value = "" else close()
                InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> shown.getOrNull(cell)?.let(::pick)
                InputConstants.KEY_LEFT -> move(-1)
                InputConstants.KEY_RIGHT, InputConstants.KEY_TAB -> move(1)
                InputConstants.KEY_UP -> move(-COLS)
                InputConstants.KEY_DOWN -> move(COLS)
                else -> if (key == InputConstants.KEY_E && ChatKeys.ctrlOnly(mods)) {
                    ChatKeys.swallowChar = true
                    close()
                } else {
                    f.keyPressed(key, scan, mods)
                }
            }
            return true
        }
        if (on && key == InputConstants.KEY_E && ChatKeys.ctrlOnly(mods)) {
            ChatKeys.swallowChar = true
            open()
            return true
        }
        read(input)
        val start = token?.start ?: return false
        if (found.isEmpty()) return false
        when (key) {
            InputConstants.KEY_UP -> picked = Math.floorMod(picked - 1, found.size)
            InputConstants.KEY_DOWN -> picked = Math.floorMod(picked + 1, found.size)
            // with Ctrl, Tab is the tabs'
            InputConstants.KEY_TAB -> if (Input.ctrl()) return false else replace(input, start, found[picked])
            InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> replace(input, start, found[picked])
            InputConstants.KEY_ESCAPE -> {
                dismissed = start
                forget()
            }
            else -> return false
        }
        return true
    }

    private fun move(by: Int) {
        if (shown.isEmpty()) return
        cell = (cell + by).coerceIn(0, shown.size - 1)
        val row = cell / COLS
        topRow = topRow.coerceIn(row - GRID_ROWS + 1, row)
    }

    @JvmStatic
    fun charTyped(codePoint: Int, mods: Int): Boolean {
        val f = field ?: return false
        for (c in Character.toChars(codePoint)) f.charTyped(c, mods)
        return true
    }

    @JvmStatic
    fun click(mx: Double, my: Double, button: Int): Boolean {
        val left = button == InputConstants.MOUSE_BUTTON_LEFT
        if (left && this.button.click(mx, my)) return true
        val f = field
        if (f == null) return left && rows.click(mx, my)
        if (left && cells.click(mx, my)) return true
        val (x0, y0, x1, y1) = box
        if (mx < x0 || mx >= x1 || my < y0 || my >= y1) {
            close()
        } else {
            f.mouseClicked(mx, my, button)
            f.focus(true)
        }
        return true
    }

    /** The wheel while the picker is open: through its rows. */
    @JvmStatic
    fun scroll(delta: Double): Boolean {
        if (field == null) return false
        topRow = (topRow + if (delta > 0) -1 else 1).coerceIn(0, maxOf(0, rowsOf(shown.size) - GRID_ROWS))
        // the picked one stays among those seen
        if (shown.isNotEmpty()) cell = cell.coerceIn(topRow * COLS, minOf(shown.size, (topRow + GRID_ROWS) * COLS) - 1)
        return true
    }

    private const val BUTTON = 14
    private const val ROW = 12
    private const val ROWS = 8
    private const val COLS = 11
    private const val GRID_ROWS = 6
    private const val CELL = 15
    private const val FIELD_H = 18
    private const val PAD = 6
}
