package dev.parley.ui

import dev.parley.ParleyConfig.MessageLayout
import dev.parley.ParleyConfig.MessageTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MessageColumnsTest {
    @Test
    fun timeOnTheLeftTakesAColumn() {
        val c = MessageColumns(MessageLayout.COMPACT, MessageTime.LEFT, true)
        assertEquals(31, c.face)
        assertEquals(43 + 20 + 4, c.text(20))
        assertEquals(43, c.text(null))
        assertEquals(6, c.right)
    }

    @Test
    fun timeOnTheRightGivesItsColumnBack() {
        val c = MessageColumns(MessageLayout.COMPACT, MessageTime.RIGHT, true)
        assertEquals(6, c.face)
        assertEquals(18, c.name)
        assertEquals(31, c.right)
    }

    @Test
    fun noFaces() {
        assertEquals(6, MessageColumns(MessageLayout.COMPACT, MessageTime.HOVER, false).name)
        assertEquals(6, MessageColumns(MessageLayout.GROUPED, MessageTime.LEFT, false).text(20))
        assertEquals(28, MessageColumns(MessageLayout.GROUPED, MessageTime.LEFT, true).text(20))
    }

    @Test
    fun smallHeaderLeavesTheTextTheWholeWidth() {
        val c = MessageColumns(MessageLayout.SMALL, MessageTime.RIGHT, true)
        assertEquals(6, c.text(20))
        assertEquals(6, c.right)
    }

    @Test
    fun sizeScalesTheSender() {
        val c = MessageColumns(MessageLayout.GROUPED, MessageTime.RIGHT, true, 50)
        assertEquals(8, c.faceSize)
        assertEquals(6, c.header)
        assertEquals(20, c.text(null))
        assertEquals(14, MessageColumns(MessageLayout.SMALL, MessageTime.RIGHT, true, 150).header)
        // beside the text it never outgrows its line
        assertEquals(8, MessageColumns(MessageLayout.COMPACT, MessageTime.RIGHT, true, 150).faceSize)
    }
}
