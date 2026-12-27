package dev.psst.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class HistoryStoreTest {
    @Test
    fun keepsConversationsAndOpenTabs(@TempDir dir: Path) {
        val file = dir.resolve("history.db")
        HistoryStore(file).use { store ->
            for (i in 1..5) store.add("a", "Lexi", i.toLong(), """{"text":"$i"}""")
            store.add("a", "bob", 9, """{"text":"hi"}""")
            store.setOpen("a", "Lexi", true, 1)
            store.setOpen("a", "bob", true, 2)
            store.setOpen("a", "LEXI", true, 3)
            store.setOpen("a", "bob", false, 4)
        }
        // as on the next login
        HistoryStore(file).use { store ->
            val last = store.last("a", "lexi", 3)
            assertEquals(listOf(3L, 4L, 5L), last.map { it.time })
            assertEquals("""{"text":"5"}""", last[2].json)
            assertEquals(listOf("Lexi"), store.openTabs("a"))
            // another server's Lexi is someone else
            assertEquals(emptyList<HistoryStore.Row>(), store.last("b", "Lexi", 3))
            assertEquals(emptyList<String>(), store.openTabs("b"))
        }
    }

    @Test
    fun keepsTheChatAndForgets(@TempDir dir: Path) {
        val file = dir.resolve("history.db")
        HistoryStore(file).use { store ->
            store.addChat("a", (1..5).map { HistoryStore.ChatRow(it * 1000L, 7, it == 2, """{"text":"$it"}""") })
            store.add("a", "Lexi", 1500, """{"text":"dm"}""")
        }
        HistoryStore(file).use { store ->
            val last = store.lastChat("a", 2)
            assertEquals(listOf(4000L, 5000L), last.map { it.time })
            assertEquals(7L, last[0].session)
            assertEquals(true, store.lastChat("a", 5)[1].reply)
            assertEquals(5L to 1L, store.counts())
            store.forget(3000, dms = false)
            assertEquals(3L to 1L, store.counts())
            store.forget(Long.MAX_VALUE, dms = true)
            assertEquals(0L to 0L, store.counts())
        }
    }
}
