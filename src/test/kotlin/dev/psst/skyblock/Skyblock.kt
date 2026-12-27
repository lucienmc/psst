package dev.psst.skyblock

import dev.psst.server.Pack
import dev.psst.server.PresetProfile
import dev.psst.server.ServerPreset
import java.nio.file.Path

/** skyblock.net's pack, `packs/skyblock.net/`, as Psst reads it. */
object Skyblock {
    val pack: Pack = Pack.read(Path.of(System.getProperty("psst.packs"), "skyblock.net"))
    val preset: ServerPreset = pack.preset!!
    val profile = PresetProfile(preset, pack)
}
