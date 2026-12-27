package dev.psst.server

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dev.psst.api.Scope
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/**
 * Everything about one server, to drop in: a folder, or a zip of it, with `pack.json` (the [Manifest]),
 * `server.json` (a [ServerPreset]) and `scripts/` (`.js` files). Read whole, so nothing of it stays open.
 */
class Pack(
    val manifest: Manifest,
    /** Its server.json, named and addressed by the manifest; null for a pack of scripts alone. */
    val preset: ServerPreset?,
    /** Its scripts' sources, by file name. */
    val scripts: Map<String, String>,
    /** Where it was read: its folder or zip. */
    val path: Path,
    /** The mod that ships it, or null for one of the player's. */
    val from: String?,
    /** A hash of all its files, to tell when it changed. */
    val digest: String,
    /** Its server.json as written, to be read in the settings; null without one. */
    val server: String? = null,
) {
    /** `pack.json`. */
    class Manifest(
        /** What tells it from the others: the player's takes a mod's place by it. */
        var id: String = "",
        /** What it is called where it is shown. */
        var name: String = "",
        /** The pack format it is written for. */
        var format: Int = FORMAT,
        var version: String = "",
        /** Parts of the address it is for ("skyblock.net"), any of them; [EVERYWHERE] among them for every server. */
        var addresses: List<String> = emptyList(),
        /** What its scripts ask to do: "send" (commands and chat), "notify" (a line only you see). */
        var permissions: List<String> = emptyList(),
    )

    val id get() = manifest.id
    val name get() = manifest.name.ifBlank { manifest.id }

    /**
     * For every server and singleplayer. What tells one server's chat from another's (its formats, commands,
     * channels) isn't taken from such a pack: its filters, replacements, menus, prompts and scripts are.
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

        const val MANIFEST = "pack.json"
        const val SERVER = "server.json"
        const val SCRIPTS = "scripts"

        private val GSON = Gson()
        private val PRETTY = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

        /** Whether [path] looks like a pack: a folder with a manifest, or a zip. */
        fun looksLike(path: Path): Boolean =
            (Files.isDirectory(path) && Files.exists(path.resolve(MANIFEST))) || path.fileName.toString().endsWith(".zip")

        /** The pack at [path], a folder or a zip. Throws, saying why, when it can't be read. */
        fun read(path: Path, from: String? = null): Pack {
            if (Files.isDirectory(path)) return folder(path, path, from)
            FileSystems.newFileSystem(path, null as ClassLoader?).use { zip ->
                val root = zip.getPath("/")
                // zipped with its folder around it, or without
                val inside = if (Files.exists(root.resolve(MANIFEST))) {
                    root
                } else {
                    Files.list(root).use { s -> s.filter { Files.exists(it.resolve(MANIFEST)) }.findFirst().orElse(root) }
                }
                return folder(inside, path, from)
            }
        }

        /** The manifest as the JSON a file holds. */
        fun write(manifest: Manifest): String = PRETTY.toJson(manifest)

        private fun folder(root: Path, path: Path, from: String?): Pack {
            val files = files(root)
            val json = requireNotNull(files[MANIFEST]) { "no $MANIFEST" }
            val manifest = requireNotNull(GSON.fromJson(json.decodeToString(), Manifest::class.java)) { "$MANIFEST is empty" }
            require(manifest.id.isNotBlank()) { "$MANIFEST has no id" }
            require(manifest.format == FORMAT) { "made for pack format ${manifest.format}, this Psst reads $FORMAT" }
            val preset = files[SERVER]?.let { ServerPreset.read(it.decodeToString()) }?.also {
                it.name = manifest.name.ifBlank { manifest.id }
                it.addresses = manifest.addresses
            }
            val scripts = files.filterKeys { it.startsWith("$SCRIPTS/") && it.endsWith(".js") }
                .map { (name, bytes) -> name.removePrefix("$SCRIPTS/") to bytes.decodeToString() }.toMap()
            return Pack(manifest, preset, scripts, path, from, digest(files), files[SERVER]?.decodeToString())
        }

        /** The pack's own files, by their path in it: the manifest, the server's and the scripts. */
        private fun files(root: Path): Map<String, ByteArray> {
            val files = sortedMapOf<String, ByteArray>()
            for (name in listOf(MANIFEST, SERVER)) {
                val f = root.resolve(name)
                if (Files.isRegularFile(f)) files[name] = Files.readAllBytes(f)
            }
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
