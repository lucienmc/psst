package dev.parley.ui

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Test

class ChatFrameTest {
    @Test
    fun inTheScreensMiddle() {
        assertArrayEquals(intArrayOf(200, 100, 560, 340), ChatFrame.window(960, 540, 560, 340, null))
    }

    @Test
    fun neverLeavesTheScreen() {
        assertArrayEquals(intArrayOf(4, 4, 472, 262), ChatFrame.window(480, 270, 1200, 800, null))
    }

    @Test
    fun betweenTheLists() {
        assertArrayEquals(intArrayOf(100, 4, 266, 262), ChatFrame.window(480, 270, 560, 340, 100 until 366))
        assertArrayEquals(intArrayOf(200, 100, 560, 340), ChatFrame.window(960, 540, 560, 340, 100 until 846))
    }
}
