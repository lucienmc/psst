package dev.psst.api

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RegistryTest {
    @Test
    fun entriesApplyWhereTheirScopeSays() {
        val registry = Registry<String>()
        registry.add("a", Scope.EVERYWHERE, "everywhere")
        registry.add("b", Scope(listOf("Skyblock.net")), "there")
        assertEquals(listOf("everywhere", "there"), registry.at("play.skyblock.net"))
        assertEquals(listOf("everywhere"), registry.at("example.net"))
        assertEquals(listOf("everywhere"), registry.at(null))
    }

    @Test
    fun entriesAreTakenAwayOneByOneOrByOwner() {
        val registry = Registry<String>()
        val first = registry.add("script:a.js", Scope.EVERYWHERE, "1")
        registry.add("script:a.js", Scope.EVERYWHERE, "2")
        registry.add("mod", Scope.EVERYWHERE, "3")
        first.close()
        assertEquals(listOf("2", "3"), registry.at(null))
        registry.remove { it.startsWith("script:") }
        assertEquals(listOf("3"), registry.at(null))
    }
}
