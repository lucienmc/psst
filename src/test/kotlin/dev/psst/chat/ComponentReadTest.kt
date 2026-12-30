package dev.psst.chat

import com.google.gson.JsonParser
import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

/** A line kept by a game of the other way, read by this version's own reader. */
class ComponentReadTest {
    private fun read(json: String): Component {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
        //? if <1.20.5 {
        return Component.Serializer.fromJson(ComponentJson.adapt(json, false))!!
        //?} else if <1.21.5 {
        /*return Component.Serializer.fromJson(ComponentJson.adapt(json, false), net.minecraft.core.RegistryAccess.EMPTY)!!
        *///?} else if <1.21.9 {
        /*return Component.Serializer.fromJson(ComponentJson.adapt(json, true), net.minecraft.core.RegistryAccess.EMPTY)!!
        *///?} else {
        /*return net.minecraft.network.chat.ComponentSerialization.CODEC
            .parse(com.mojang.serialization.JsonOps.INSTANCE, JsonParser.parseString(ComponentJson.adapt(json, true))).getOrThrow()
        *///?}
    }

    @Test
    fun `old clicks and hovers are read`() = check(
        """{"text":"a","clickEvent":{"action":"run_command","value":"/msg Bob "},"hoverEvent":{"action":"show_text","contents":"c"}}""",
    )

    @Test
    fun `modern clicks and hovers are read`() = check(
        """{"text":"a","click_event":{"action":"run_command","command":"/msg Bob "},"hover_event":{"action":"show_text","value":"c"}}""",
    )

    private fun check(json: String) {
        val style = read(json).style
        assertNotNull(style.clickEvent)
        assertNotNull(style.hoverEvent)
    }
}
