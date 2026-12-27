package dev.psst.server

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PromptTrackerTest {
    private val tracker = PromptTracker(
        ServerPreset.PromptRule(
            title = "Teleport request",
            asks = listOf(ServerPreset.Ask("""^(?<name>\w+) has requested to teleport to you\.$""", "{name} wants to come")),
            follow = listOf("""^To teleport, type /tpaccept\.$"""),
            timeout = """^This request will timeout after (?<seconds>\d+) seconds?\.$""",
            done = listOf("""^Teleport request accepted\.$"""),
        ),
    )

    @Test
    fun readsARequestAndItsLines() {
        val asked = tracker.read("Bob has requested to teleport to you.", 10_000) as PromptTracker.Line.Asked
        assertEquals("Bob", asked.name)
        assertEquals("Bob wants to come", asked.text)
        assertEquals(PromptTracker.Line.Follow, tracker.read("To teleport, type /tpaccept.", 10_100))
        assertEquals(30_000L, (tracker.read("This request will timeout after 30 seconds.", 10_200) as PromptTracker.Line.Timed).ms)
        assertEquals(PromptTracker.Line.Done, tracker.read("Teleport request accepted.", 20_000))
    }

    @Test
    fun aLaterLineOfThoseIsNotItsOwn() {
        assertNull(tracker.read("To teleport, type /tpaccept.", 50_000))
        tracker.read("Bob has requested to teleport to you.", 60_000)
        assertNull(tracker.read("To teleport, type /tpaccept.", 70_000))
    }
}
