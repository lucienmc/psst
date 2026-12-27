package dev.psst.chat

import dev.psst.Psst

/** What you wrote down about a player, by their lowercased name. Kept in the config. */
object Notes {
    fun get(name: String): String? = Psst.config.notes[name.lowercase()]?.ifBlank { null }

    /** Blank takes the note away. */
    fun set(name: String, note: String) {
        val key = name.lowercase()
        if (note.isBlank()) Psst.config.notes -= key else Psst.config.notes[key] = note.trim()
        Psst.config.save()
    }
}
