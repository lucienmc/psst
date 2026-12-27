package dev.psst.script

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.nio.file.Files
import java.nio.file.Path

/** What a script keeps between sessions: strings by key, in one small file, written at each change. */
internal class ScriptStore(private val file: Path) {
    private val values: HashMap<String, String> by lazy {
        runCatching {
            Gson().fromJson<HashMap<String, String>>(Files.readString(file), object : TypeToken<HashMap<String, String>>() {}.type)
        }.getOrNull() ?: HashMap()
    }

    operator fun get(key: String): String? = values[key]

    /** [value] kept under [key], or what is there gone with null. False when it would pass the file's limit. */
    operator fun set(key: String, value: String?): Boolean {
        if (value == values[key]) return true
        val size = values.entries.filter { it.key != key }.sumOf { it.key.length + it.value.length }
        if (value != null && size + key.length + value.length > LIMIT) return false
        if (value == null) values.remove(key) else values[key] = value
        runCatching {
            Files.createDirectories(file.parent)
            Files.writeString(file, Gson().toJson(values))
        }
        return true
    }

    companion object {
        /** Characters of keys and values a script's file holds at most. */
        const val LIMIT = 64 * 1024
    }
}
