package dev.psst.server

import dev.psst.Psst
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import java.nio.file.Files
import java.nio.file.Path

/**
 * The server packs there are: the player's (`config/psst/packs/`), which come first and take a mod's place by id,
 * then the mods' own (`psst/packs/<id>/` in their jars). A mod's is on as it is, as its code would be; one of the
 * player's only once accepted as it is now ([accept]), and meanwhile a mod's of the same id stays.
 */
object Packs {
    const val FOLDER = "psst/packs"

    /** Those that are on: the player's own, then the mods'. */
    var all: List<Pack> = emptyList()
        private set

    /** The player's that wait to be accepted, new or changed. */
    var pending: List<Pack> = emptyList()
        private set

    /** The server chats of those with a server.json, in the same order. */
    var profiles: List<PresetProfile> = emptyList()
        private set

    /** The player's own folder of packs. */
    val userDir: Path get() = FabricLoader.getInstance().configDir.resolve(FOLDER)

    fun load() {
        val found = ArrayList<Pack>()
        read(userDir, null, found)
        for (mod in FabricLoader.getInstance().allMods) mod.findPath(FOLDER).orElse(null)?.let { read(it, mod.metadata.name, found) }
        val (on, waiting) = choose(found, Psst.config.acceptedPacks)
        all = on
        pending = waiting
        profiles = all.filterNot { it.global }.mapNotNull { p -> p.preset?.let { PresetProfile(it, p) } }
        if (all.isNotEmpty()) Psst.LOG.info("Server packs: {}", all.joinToString { it.id })
    }

    /** Of the packs [found], the player's first: those that are on, one an id, and those waiting to be accepted. */
    fun choose(found: List<Pack>, accepted: Map<String, String>): Pair<List<Pack>, List<Pack>> {
        val (on, waiting) = found.partition { it.from != null || accepted[it.id] == it.digest }
        return on.distinctBy { it.id } to waiting.distinctBy { it.id }
    }

    /** The player's pack on, as it is now: then [load] again. */
    fun accept(pack: Pack) {
        Psst.config.acceptedPacks[pack.id] = pack.digest
        Psst.config.save()
    }

    /** The player's pack off again: then [load] again. */
    fun refuse(pack: Pack) {
        Psst.config.acceptedPacks.remove(pack.id)
        Psst.config.save()
    }

    private fun read(dir: Path, from: String?, into: MutableList<Pack>) {
        if (!Files.isDirectory(dir)) return
        runCatching {
            Files.list(dir).use { entries ->
                for (path in entries.sorted()) {
                    if (!Pack.looksLike(path)) continue
                    runCatching { Pack.read(path, from) }
                        .onSuccess { into += it }
                        .onFailure { Psst.LOG.warn("Could not read the server pack {}: {}", path, it.toString()) }
                }
            }
        }.onFailure { Psst.LOG.warn("Could not list {}: {}", dir, it.toString()) }
    }

    /** The packs for the server connected to, only those for everywhere while not on one. */
    fun here(): List<Pack> {
        val address = address()
        return all.filter { it.matches(address) }
    }

    /** The address connected to, lowercased; null while not on a server. */
    fun address(): String? = Minecraft.getInstance().currentServer?.ip?.lowercase()

    /**
     * A mod's pack copied into the player's folder, to edit there: the copy takes its place once read again.
     * The copy's folder; an existing one is kept as it is.
     */
    fun copyToEdit(p: Pack): Path? = runCatching {
        val to = userDir.resolve(safe(p.id))
        if (!Files.exists(to)) {
            Files.createDirectories(to.resolve(Pack.SCRIPTS))
            Files.writeString(to.resolve(Pack.MANIFEST), Pack.write(withoutPermissions(p.manifest)))
            // from the files themselves, so what the preset's class doesn't know of is kept
            val server = p.path.resolve(Pack.SERVER)
            if (Files.exists(server)) Files.copy(server, to.resolve(Pack.SERVER))
            for ((name, source) in p.scripts) Files.writeString(to.resolve(Pack.SCRIPTS).resolve(name), source)
            // the mod's as it was, which was on
            accept(Pack.read(to))
        }
        to
    }.onFailure { Psst.LOG.warn("Could not copy the pack {}: {}", p.id, it.toString()) }.getOrNull()

    /**
     * A mod's manifest for its copy. A mod's scripts are allowed to send and notify by hand, while accepting a pack
     * of yours grants what it asks: a copy asks nothing, so it keeps only what you had allowed.
     */
    fun withoutPermissions(m: Pack.Manifest): Pack.Manifest = Pack.Manifest(m.id, m.name, m.format, m.version, m.addresses, emptyList())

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
        // made here, by you
        accept(Pack.read(folder))
        load()
        folder
    }.onFailure { Psst.LOG.warn("Could not save the pack {}: {}", name, it.toString()) }.getOrNull()

    private fun safe(name: String): String = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.').ifEmpty { "server" }
}
