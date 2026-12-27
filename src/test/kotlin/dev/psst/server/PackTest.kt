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
    private val manifest = """{"id":"ex","name":"Example","format":1,"addresses":["Example.net"]}"""
    private val files = mapOf("pack.json" to manifest, "server.json" to """{"actionBar":["gg = good game"]}""", "scripts/a.js" to "psst.log('a')")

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
        assertEquals(listOf("gg = good game"), pack.preset!!.actionBar)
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
        folder(dir, mapOf("pack.json" to """{"id":"ex","format":2}"""))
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
        folder(dir, files + ("server.json" to """{"channels":[{"name":"Local","switch":"local"}]}"""))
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
    fun aCopyOfAModsPackAsksNoPermissions() {
        val copy = Packs.withoutPermissions(Pack.Manifest(id = "a", addresses = listOf("a.net"), permissions = listOf("send", "notify")))
        assertEquals(emptyList<String>(), copy.permissions)
        assertEquals(listOf("a.net"), copy.addresses)
    }

    @Test
    fun aPackForEveryServerMatchesAllAndOffOne() {
        fun pack(vararg addresses: String) = Pack(Pack.Manifest(id = "a", addresses = addresses.toList()), null, emptyMap(), Path.of("a"), null, "")
        assertTrue(pack("*").matches(null) && pack("*").matches("mc.example.net") && pack("*").scope.covers(null))
        assertTrue(pack("example.net").matches("mc.example.net") && !pack("example.net").matches(null))
        // no address is nowhere, not everywhere
        assertTrue(!pack().matches("mc.example.net") && !pack().scope.covers("mc.example.net"))
    }
}
