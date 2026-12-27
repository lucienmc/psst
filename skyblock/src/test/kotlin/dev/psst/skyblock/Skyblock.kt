package dev.psst.skyblock

import dev.psst.server.PresetProfile
import dev.psst.server.Presets
import dev.psst.server.ServerPreset

/** The preset this mod ships, as Psst reads it. */
object Skyblock {
    val preset: ServerPreset = ServerPreset.read(javaClass.getResource("/psst/servers/skyblock.net.json")!!.readText())
    val profile = PresetProfile(preset)

    fun defaults() = Presets.defaults(listOf(preset))
}
