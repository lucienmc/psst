package dev.psst.script

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class TimersTest {
    @Test
    fun onceAndRepeated() {
        val timers = Timers<String>()
        timers.add(0, 1_000, false, "once")
        val stop = timers.add(0, 500, true, "often")
        assertEquals(emptyList<String>(), timers.due(400))
        assertEquals(listOf("often"), timers.due(600))
        assertEquals(listOf("once", "often"), timers.due(1_200))
        stop()
        assertEquals(emptyList<String>(), timers.due(10_000))
    }

    @Test
    fun aScriptsStoreKeepsItsValuesWithinALimit(@TempDir dir: Path) {
        val file = dir.resolve("a.json")
        assertTrue(ScriptStore(file).set("name", "Bob"))
        assertEquals("Bob", ScriptStore(file)["name"])
        assertFalse(ScriptStore(file).set("big", "x".repeat(ScriptStore.LIMIT)))
        assertTrue(ScriptStore(file).set("name", null))
        assertEquals(null, ScriptStore(file)["name"])
    }
}
