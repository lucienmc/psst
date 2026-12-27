package dev.psst.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlayerGroupsTest {
    @Test
    fun groupOrdersSortAsNumbersDo() {
        val orders = listOf(5, -3, 0, 100, Int.MIN_VALUE, Int.MAX_VALUE)
        assertEquals(orders.sorted(), orders.sortedBy(PlayerGroups::order))
    }
}
