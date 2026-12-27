package dev.psst.script

import dev.psst.Psst
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files

/**
 * What an editor needs to complete and explain `psst.` in packs and scripts: `psst.d.ts` and a `jsconfig.json` in
 * `config/psst/`, the folder to open there.
 */
object EditorTypes {
    private const val TYPES = "psst.d.ts"
    private const val CONFIG = "jsconfig.json"

    /** Written at start: the types again, as this version has them; the jsconfig only if there is none, being yours. */
    fun write() {
        runCatching {
            val dir = Files.createDirectories(FabricLoader.getInstance().configDir.resolve("psst"))
            Files.write(dir.resolve(TYPES), resource(TYPES))
            if (!Files.exists(dir.resolve(CONFIG))) Files.write(dir.resolve(CONFIG), resource(CONFIG))
        }.onFailure { Psst.LOG.warn("Could not write the editor's files: {}", it.toString()) }
    }

    private fun resource(name: String): ByteArray = requireNotNull(EditorTypes::class.java.getResourceAsStream("/psst/editor/$name")) { "no $name" }.use { it.readBytes() }
}
