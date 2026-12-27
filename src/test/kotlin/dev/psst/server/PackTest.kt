package dev.psst.server

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PackTest {
    private val main = """
        psst.pack({id: 'ex', name: 'Example', addresses: ['Example.net']});
        psst.actionBar(String.raw`^\[tip\] `);
    """.trimIndent()
    private val files = mapOf("pack.js" to main, "scripts/a.js" to "psst.log('a')")

    private fun folder(dir: Path, files: Map<String, String> = this.files): Path {
        for ((name, text) in files) dir.resolve(name).also { Files.createDirectories(it.parent) }.let { Files.writeString(it, text) }
        return dir
    }

    private fun zip(file: Path, under: String): Path {
        ZipOutputStream(Files.newOutputStream(file)).use { out ->
            for ((name, text) in files) {
                out.putNextEntry(ZipEntry(under + name))
                out.write(text.toByteArray())
            }
        }
        return file
    }

    @Test
    fun readsAFolder(@TempDir dir: Path) {
        val pack = Pack.read(folder(dir))
        assertEquals("Example", pack.name)
        assertEquals("Example", pack.preset!!.name)
        assertEquals(listOf("^\\[tip\\] "), pack.preset!!.actionBar)
        assertEquals(setOf("a.js"), pack.scripts.keys)
        assertTrue(pack.matches("play.example.net"))
    }

    @Test
    fun readsAZipWithOrWithoutItsFolder(@TempDir dir: Path) {
        val flat = Pack.read(zip(dir.resolve("flat.zip"), ""))
        val nested = Pack.read(zip(dir.resolve("nested.zip"), "ex/"))
        val unzipped = Pack.read(folder(dir.resolve("ex")))
        for (pack in listOf(flat, nested)) {
            assertEquals(unzipped.digest, pack.digest)
            assertEquals(unzipped.scripts, pack.scripts)
        }
    }

    @Test
    fun digestFollowsTheContent(@TempDir dir: Path) {
        val before = Pack.read(folder(dir)).digest
        Files.writeString(dir.resolve("scripts/a.js"), "psst.log('b')")
        assertNotEquals(before, Pack.read(dir).digest)
    }

    @Test
    fun refusesAnotherFormat(@TempDir dir: Path) {
        folder(dir, mapOf("pack.js" to "psst.pack({id: 'ex', format: 2})"))
        assertThrows(IllegalArgumentException::class.java) { Pack.read(dir) }
    }

    @Test
    fun oneOfYoursWaitsUntilAcceptedAsItIs(@TempDir dir: Path) {
        val yours = Pack.read(folder(dir.resolve("yours")))
        val mods = Pack.read(folder(dir.resolve("mods")), "Some mod")
        assertEquals(listOf(mods) to listOf(yours), Packs.choose(listOf(yours, mods), emptyMap()))
        assertEquals(listOf(yours) to emptyList<Pack>(), Packs.choose(listOf(yours, mods), mapOf("ex" to yours.digest)))
        assertEquals(listOf(mods) to listOf(yours), Packs.choose(listOf(yours, mods), mapOf("ex" to "as it was")))
    }

    @Test
    fun saysWhatItSends(@TempDir dir: Path) {
        folder(dir, files + ("pack.js" to "$main\npsst.channel({name: 'Local', switch: 'local'});"))
        val summary = Consent.summary(Pack.read(dir))
        assertTrue("Sends /local when you open #Local" in summary, summary.toString())
        assertTrue("Runs the script a.js" in summary)
    }

    @Test
    fun menuCommandsTakeThePlayersName() {
        assertEquals("is visit Bob", PackRules.command("/is visit {name}", "Bob"))
        assertEquals("spawn", PackRules.command("spawn", null))
    }

    @Test
    fun declaresItsServersChat(@TempDir dir: Path) {
        val pack = Pack.read(
            folder(
                dir,
                mapOf(
                    "pack.js" to """
                        psst.pack({addresses: ['a.net']});
                        psst.chat({line: /^(\w+): /i});
                        psst.playerMenu({label: 'Visit', command: 'visit {name}'});
                        psst.request({title: 'Trade', seconds: 30, buttons: [{label: 'Yes', command: 'trade yes', primary: true}]});
                    """.trimIndent(),
                ),
            ),
        )
        assertEquals(dir.fileName.toString(), pack.id)
        assertEquals("(?i)^(\\w+): ", pack.preset!!.chat.line)
        assertEquals("visit {name}", pack.preset!!.menus!!.player.single().command)
        assertEquals(30, pack.preset!!.prompts.single().seconds)
        // declaring only: nothing of it is run
        assertEquals(emptySet<String>(), pack.scripts.keys)
    }

    @Test
    fun runsAPackThatDoesMoreThanDeclare(@TempDir dir: Path) {
        val pack = Pack.read(folder(dir, mapOf("pack.js" to "psst.pack({addresses: ['a.net']}); psst.onDm((from, text) => psst.send('/r hi'));")))
        assertEquals(setOf("pack.js"), pack.scripts.keys)
        assertTrue("Runs the script pack.js" in Consent.summary(pack))
    }

    @Test
    fun aPackForEveryServerMatchesAllAndOffOne() {
        fun pack(vararg addresses: String) = Pack(Pack.Manifest(id = "a", addresses = addresses.toList()), null, emptyMap(), Path.of("a"), null, "")
        assertTrue(pack("*").matches(null) && pack("*").matches("mc.example.net") && pack("*").scope.covers(null))
        assertTrue(pack("example.net").matches("mc.example.net") && !pack("example.net").matches(null))
        // no address is nowhere, not everywhere
        assertTrue(!pack().matches("mc.example.net") && !pack().scope.covers("mc.example.net"))
    }

    @Test
    fun groupingPlayersIsRunNotDeclared(@TempDir dir: Path) {
        val pack = Pack.read(folder(dir, mapOf("pack.js" to "psst.pack({addresses: ['a.net']}); psst.group((p) => ({name: p.name}));")))
        assertEquals(setOf("pack.js"), pack.scripts.keys)
    }
}
