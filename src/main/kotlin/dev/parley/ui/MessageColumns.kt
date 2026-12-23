package dev.parley.ui

import dev.parley.ParleyConfig.MessageLayout
import dev.parley.ParleyConfig.MessageTime
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Where a message's parts go in the chat app, from the pane's left: what the settings' layout, time, faces and [size] (percent) make. */
internal data class MessageColumns(val layout: MessageLayout, val time: MessageTime, val faces: Boolean, val size: Int = 100) {
    /** One line each: the sender before the text, on its first line. */
    val inline = layout == MessageLayout.COMPACT

    /** The sender's scale: beside the text, never taller than its line. */
    val scale = size.coerceIn(50, if (inline) 100 else 150) / 100f

    /** Where the face goes: after the time, if that is before every message. */
    val face = PAD + if (inline && time == MessageTime.LEFT) TIME_W + 3 else 0

    val faceSize = ((if (layout == MessageLayout.GROUPED) 16 else 8) * scale).roundToInt()

    /** Where the name goes, after the face if it shows. */
    val name = face + if (!faces) 0 else faceSize + if (layout == MessageLayout.GROUPED) 6 else 4

    /** Over a header, and the header's height; none in one line each. */
    val gap = when (layout) {
        MessageLayout.GROUPED -> 6
        MessageLayout.SMALL -> 4
        MessageLayout.COMPACT -> 0
    }
    val header = when (layout) {
        MessageLayout.GROUPED -> ceil(12 * scale).toInt()
        MessageLayout.SMALL -> ceil(8 * scale).toInt() + 2
        MessageLayout.COMPACT -> 0
    }

    /** Where the text starts, after a name [nameW] wide in one line each; null for the server's lines. */
    fun text(nameW: Int?): Int = when (layout) {
        MessageLayout.GROUPED -> name
        MessageLayout.SMALL -> PAD
        MessageLayout.COMPACT -> name + if (nameW != null) nameW + 4 else 0
    }

    /** What the text leaves free at the pane's right: the time's room where they share a line. */
    val right = PAD + if (inline && time == MessageTime.RIGHT) TIME_W + 3 else 0

    companion object {
        const val PAD = 6

        /** A time's width, small. */
        const val TIME_W = 22
    }
}
