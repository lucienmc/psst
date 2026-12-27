package dev.psst.server

import dev.psst.Psst
import dev.psst.PsstConfig
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path

/**
 * The server packs there are: the player's (`config/psst/packs/`), which come first and take a mod's place by id,
 * then the mods' own (`psst/packs/<id>/` in their jars).
 */
object Packs {
    const val FOLDER = "psst/packs"

    /** The player's own, then the mods'. */
    var all: List<Pack> = emptyList()
        private set

    /** The server chats of those with a server.json, in the same order. */
    var profiles: List<PresetProfile> = emptyList()
        private set

    /** The player's own folder of packs. */
    val userDir: Path get() = FabricLoader.getInstance().configDir.resolve(FOLDER)

    fun load() {
        val byId = LinkedHashMap<String, Pack>()
        read(userDir, null, byId)
        for (mod in FabricLoader.getInstance().allMods) mod.findPath(FOLDER).orElse(null)?.let { read(it, mod.metadata.name, byId) }
        all = byId.values.toList()
        profiles = all.mapNotNull { p -> p.preset?.let { PresetProfile(it, p) } }
        if (all.isNotEmpty()) Psst.LOG.info("Server packs: {}", byId.keys.joinToString())
    }

    private fun read(dir: Path, from: String?, into: MutableMap<String, Pack>) {
        if (!Files.isDirectory(dir)) return
        runCatching {
            Files.list(dir).use { entries ->
                for (path in entries.sorted()) {
                    if (!Pack.looksLike(path)) continue
                    runCatching { Pack.read(path, from) }
                        .onSuccess { into.putIfAbsent(it.id, it) }
                        .onFailure { Psst.LOG.warn("Could not read the server pack {}: {}", path, it.toString()) }
                }
            }
        }.onFailure { Psst.LOG.warn("Could not list {}: {}", dir, it.toString()) }
    }

    /** Psst's settings as the packs want them: their filters and replacements, one after another. */
    fun defaults(presets: List<ServerPreset> = all.mapNotNull { it.preset }): PsstConfig = PsstConfig().apply {
        for (p in presets) {
            val d = p.defaults ?: continue
            chatFilters.addAll(d.chatFilters.map { it.copy() })
            replacements.addAll(d.replacements)
        }
    }

    /**
     * A mod's pack copied into the player's folder, to edit there: the copy takes its place once read again.
     * The copy's folder; an existing one is kept as it is.
     */
    fun copyToEdit(p: Pack): Path? = runCatching {
        val to = userDir.resolve(safe(p.id))
        if (!Files.exists(to)) {
            Files.createDirectories(to.resolve(Pack.SCRIPTS))
            Files.writeString(to.resolve(Pack.MANIFEST), Pack.write(p.manifest))
            // from the files themselves, so what the preset's class doesn't know of is kept
            val server = p.path.resolve(Pack.SERVER)
            if (Files.exists(server)) Files.copy(server, to.resolve(Pack.SERVER))
            for ((name, source) in p.scripts) Files.writeString(to.resolve(Pack.SCRIPTS).resolve(name), source)
        }
        to
    }.onFailure { Psst.LOG.warn("Could not copy the pack {}: {}", p.id, it.toString()) }.getOrNull()

    /**
     * A preset made in game, saved as a pack of the player's own under [name] (made safe as a folder's; a taken one
     * gets a number) and read at once. The folder written, or null when it could not be.
     */
    fun save(preset: ServerPreset, name: String): Path? = runCatching {
        Files.createDirectories(userDir)
        val base = safe(name)
        var id = base
        var n = 2
        while (Files.exists(userDir.resolve(id)) || all.any { it.id == id }) id = "$base-${n++}"
        val folder = Files.createDirectories(userDir.resolve(id))
        Files.writeString(folder.resolve(Pack.MANIFEST), Pack.write(Pack.Manifest(id = id, name = preset.name, addresses = preset.addresses)))
        Files.writeString(folder.resolve(Pack.SERVER), ServerPreset.write(preset))
        load()
        folder
    }.onFailure { Psst.LOG.warn("Could not save the pack {}: {}", name, it.toString()) }.getOrNull()

    private fun safe(name: String): String = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.').ifEmpty { "server" }
}
