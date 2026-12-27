package dev.psst.api

import java.util.concurrent.CopyOnWriteArrayList

/** What was registered, to take away again. */
fun interface Registration : AutoCloseable {
    override fun close()
}

/** One kind of thing added to Psst, each entry with whose it is and where it applies, in the order added. */
internal class Registry<T> {
    private class Entry<T>(val owner: String, val scope: Scope, val value: T)

    private val entries = CopyOnWriteArrayList<Entry<T>>()

    fun add(owner: String, scope: Scope, value: T): Registration {
        val entry = Entry(owner, scope, value)
        entries += entry
        return Registration { entries.remove(entry) }
    }

    /** Those that apply at [address], null for not on a server. */
    fun at(address: String?): List<T> = if (entries.isEmpty()) emptyList() else entries.filter { it.scope.covers(address) }.map { it.value }

    /** Every entry of an owner [whose] says, gone. */
    fun remove(whose: (String) -> Boolean) {
        entries.removeIf { whose(it.owner) }
    }
}
