package dev.psst.server

import com.google.gson.Gson
import dev.psst.api.Scope
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/**
 * Everything about one server, to drop in: a folder, or a zip of it, with `pack.js`, which declares it ([PackScript]),
 * and maybe more `.js` files in `scripts/`. Read whole, so nothing of it stays open.
 */
class Pack(
    val manifest: Manifest,
    /** What it declares of its server, named and addressed by the manifest; null when nothing. */
    val preset: ServerPreset?,
    /** The sources to run while it is on, by file name: `pack.js` if it does more than declare, and `scripts/`. */
    val scripts: Map<String, String>,
    /** Where it was read: its folder or zip. */
    val path: Path,
    /** The mod that ships it, or null for one of the player's. */
    val from: String?,
    /** A hash of all its files and of what they declared, to tell when it changed. */
    val digest: String,
    /** Its pack.js as written, to be read in the settings. */
    val source: String = "",
) {
    /** What `psst.pack` is told. */
    class Manifest(
        /** What tells it from the others: the player's takes a mod's place by it. Its folder's name if not said. */
        var id: String = "",
        /** What it is called where it is shown. */
        var name: String = "",
        /** The pack format it is written for. */
        var format: Int = FORMAT,
        var version: String = "",
        /** Parts of the address it is for ("skyblock.net"), any of them; [EVERYWHERE] among them for every server. */
        var addresses: List<String> = emptyList(),
        /** What its code asks to do: "send" (commands and chat), "notify" (a line only you see). */
        var permissions: List<String> = emptyList(),
    )

    val id get() = manifest.id
    val name get() = manifest.name.ifBlank { manifest.id }

    /**
     * For every server and singleplayer. What tells one server's chat from another's (its formats, commands,
     * channels) isn't taken from such a pack: its filters, replacements, menus, prompts and code are.
     */
    val global get() = EVERYWHERE in manifest.addresses

    /** Whether it is for a server by its [address], lowercased; null while not on one. */
    fun matches(address: String?): Boolean =
        global || address != null && manifest.addresses.any { it.isNotBlank() && it.lowercase() in address }

    /** Where what it registers applies; nowhere for one with no address. */
    val scope get() = if (global) Scope.EVERYWHERE else Scope(manifest.addresses.ifEmpty { listOf("") })

    companion object {
        /** The address of a pack for every server. */
        const val EVERYWHERE = "*"

        /** The only pack format there is. */
        const val FORMAT = 1

        const val MAIN = "pack.js"
        const val SCRIPTS = "scripts"

        private val GSON = Gson()

        /** Whether [path] looks like a pack: a folder with a pack.js, or a zip. */
        fun looksLike(path: Path): Boolean =
            (Files.isDirectory(path) && Files.exists(path.resolve(MAIN))) || path.fileName.toString().endsWith(".zip")

        /** The pack at [path], a folder or a zip. Throws, saying why, when it can't be read. */
        fun read(path: Path, from: String? = null): Pack {
            if (Files.isDirectory(path)) return folder(path, path, from)
            FileSystems.newFileSystem(path, null as ClassLoader?).use { zip ->
                val root = zip.getPath("/")
                // zipped with its folder around it, or without
                val inside = if (Files.exists(root.resolve(MAIN))) {
                    root
                } else {
                    Files.list(root).use { s -> s.filter { Files.exists(it.resolve(MAIN)) }.findFirst().orElse(root) }
                }
                return folder(inside, path, from)
            }
        }

        /** The pack.js of a pack that only declares who it is and how its server's lines read. */
        fun source(manifest: Manifest, chat: ServerPreset.Chat): String =
            "// made by Psst from a line of the server's chat\npsst.pack(${GSON.toJson(manifest)});\npsst.chat(${GSON.toJson(chat)});\n"

        private fun folder(root: Path, path: Path, from: String?): Pack {
            val files = files(root)
            val source = requireNotNull(files[MAIN]) { "no $MAIN" }.decodeToString()
            val declared = PackScript.read(source)
            val manifest = declared.manifest
            // "skyblock.net" the folder, "skyblock.net.zip" the zip
            if (manifest.id.isBlank()) manifest.id = path.fileName.toString().removeSuffix(".zip")
            require(manifest.format == FORMAT) { "made for pack format ${manifest.format}, this Psst reads $FORMAT" }
            val preset = declared.preset?.also {
                it.name = manifest.name.ifBlank { manifest.id }
                it.addresses = manifest.addresses
            }
            val scripts = LinkedHashMap<String, String>()
            if (declared.code) scripts[MAIN] = source
            files.filterKeys { it.startsWith("$SCRIPTS/") && it.endsWith(".js") }
                .forEach { (name, bytes) -> scripts[name.removePrefix("$SCRIPTS/")] = bytes.decodeToString() }
            // what was declared too: a pack.js that declares otherwise another day is asked about again
            val digest = digest(files + ("declared" to (GSON.toJson(manifest) + GSON.toJson(preset)).toByteArray()))
            return Pack(manifest, preset, scripts, path, from, digest, source)
        }

        /** The pack's own files, by their path in it: pack.js and the scripts. */
        private fun files(root: Path): Map<String, ByteArray> {
            val files = sortedMapOf<String, ByteArray>()
            val main = root.resolve(MAIN)
            if (Files.isRegularFile(main)) files[MAIN] = Files.readAllBytes(main)
            val scripts = root.resolve(SCRIPTS)
            if (Files.isDirectory(scripts)) {
                Files.list(scripts).use { s ->
                    s.filter { Files.isRegularFile(it) }.forEach { files["$SCRIPTS/${it.fileName}"] = Files.readAllBytes(it) }
                }
            }
            return files
        }

        private fun digest(files: Map<String, ByteArray>): String {
            val sha = MessageDigest.getInstance("SHA-256")
            for ((name, bytes) in files) {
                sha.update("$name\u0000${bytes.size}\u0000".toByteArray())
                sha.update(bytes)
            }
            return sha.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
