package dev.psst.skyblock

import dev.psst.server.Pack
import dev.psst.server.Packs
import dev.psst.server.PresetProfile
import dev.psst.server.ServerPreset
import java.nio.file.Path

/** The pack this mod ships, as Psst reads it. */
object Skyblock {
    val pack: Pack = Pack.read(Path.of(javaClass.getResource("/psst/packs/skyblock.net/pack.json")!!.toURI()).parent)
    val preset: ServerPreset = pack.preset!!
    val profile = PresetProfile(preset, pack)

    fun defaults() = Packs.defaults(listOf(preset))
}
