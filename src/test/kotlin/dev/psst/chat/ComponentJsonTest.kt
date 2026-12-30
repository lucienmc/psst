package dev.psst.chat

import com.google.gson.JsonParser
import dev.psst.PsstConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class ComponentJsonTest {
    private val old =
        """{"text":"a","extra":[
          {"text":"b","clickEvent":{"action":"run_command","value":"/msg Bob "},
           "hoverEvent":{"action":"show_text","contents":{"text":"c","clickEvent":{"action":"open_url","value":"https://example.com"}}}},
          {"text":"d","hoverEvent":{"action":"show_item","contents":{"id":"minecraft:stone","count":3}}},
          {"text":"e","hoverEvent":{"action":"show_entity","contents":{"type":"minecraft:pig","id":"00000000-0000-0000-0000-000000000001","name":"f"}}}]}"""

    private val modern =
        """{"text":"a","extra":[
          {"text":"b","click_event":{"action":"run_command","command":"/msg Bob "},
           "hover_event":{"action":"show_text","value":{"text":"c","click_event":{"action":"open_url","url":"https://example.com"}}}},
          {"text":"d","hover_event":{"action":"show_item","id":"minecraft:stone","count":3}},
          {"text":"e","hover_event":{"action":"show_entity","id":"minecraft:pig","uuid":"00000000-0000-0000-0000-000000000001","name":"f"}}]}"""

    private fun same(expected: String, actual: String) = assertEquals(JsonParser.parseString(expected), JsonParser.parseString(actual))

    @Test
    fun `old clicks and hovers are written as a modern game does`() = same(modern, ComponentJson.adapt(old, true))

    @Test
    fun `modern clicks and hovers are written as an old game does`() = same(old, ComponentJson.adapt(modern, false))

    @Test
    fun `a line of the game's own way is left as it is`() {
        same(old, ComponentJson.adapt(old, false))
        same(modern, ComponentJson.adapt(modern, true))
    }

    @Test
    fun `plain has neither`() =
        same("""{"text":"a","extra":[{"text":"b"}]}""", ComponentJson.plain("""{"text":"a","extra":[{"text":"b","click_event":{},"hoverEvent":{}}]}"""))

    @Test
    fun `the shared folder is the system's for a user's data`() {
        val home = Path.of("/home/a")
        assertEquals(home.resolve(".local/share/psst"), SharedHistory.locate("Linux", emptyMap(), home))
        assertEquals(Path.of("/data/psst"), SharedHistory.locate("Linux", mapOf("XDG_DATA_HOME" to "/data"), home))
        assertEquals(home.resolve("Library/Application Support/psst"), SharedHistory.locate("Mac OS X", emptyMap(), home))
        assertEquals(Path.of("/r/psst"), SharedHistory.locate("Windows 11", mapOf("APPDATA" to "/r"), home))
    }

    @Test
    fun `days kept are the folder's, for always until set`(@TempDir dir: Path) {
        assertEquals(0, SharedHistory.read(dir))
        SharedHistory.write(dir, 30)
        assertEquals(30, SharedHistory.read(dir))
        assertEquals(0, PsstConfig().keepDays)
    }
}
