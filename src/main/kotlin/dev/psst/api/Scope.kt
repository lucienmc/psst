package dev.psst.api

/** Where something applies: on servers whose address has one of [addresses] in it; everywhere with none. */
class Scope(val addresses: List<String> = emptyList()) {
    /** Whether it applies at [address]; null for not on a server. */
    fun covers(address: String?): Boolean =
        addresses.isEmpty() || (address != null && addresses.any { it.isNotBlank() && address.lowercase().contains(it.lowercase()) })

    companion object {
        val EVERYWHERE = Scope()
    }
}
