package dev.psst.chat

import dev.psst.Psst
import java.nio.file.Files
import java.nio.file.Path

/**
 * The folder several game folders keep their history in, one per user of the computer: a folder per account in it, as
 * in a game folder's psst/. What is about the shared files as a whole is here too, not in a game folder's config.
 */
object SharedHistory {
    private const val KEEP_DAYS = "keep-days"

    val root: Path by lazy { locate(System.getProperty("os.name"), System.getenv(), Path.of(System.getProperty("user.home"))) }

    /** Where the system has programs keep a user's data. */
    fun locate(os: String, env: Map<String, String>, home: Path): Path {
        val base = when {
            os.startsWith("Windows") -> env["APPDATA"]?.let(Path::of) ?: home.resolve("AppData/Roaming")
            os.startsWith("Mac") -> home.resolve("Library/Application Support")
            // a relative XDG_DATA_HOME is to be ignored
            else -> env["XDG_DATA_HOME"]?.let(Path::of)?.takeIf { it.isAbsolute } ?: home.resolve(".local/share")
        }
        return base.resolve("psst")
    }

    private var days: Int? = null

    /** How many days chat lines are kept there; 0 for always, as it is until set. */
    var keepDays: Int
        get() = days ?: read(root).also { days = it }
        set(value) {
            days = value
            try {
                write(root, value)
            } catch (e: Exception) {
                Psst.LOG.warn("Could not write to {}: {}", root, e.toString())
            }
        }

    fun read(root: Path): Int = runCatching { Files.readString(root.resolve(KEEP_DAYS)).trim().toInt() }.getOrDefault(0)

    fun write(root: Path, days: Int) {
        Files.createDirectories(root)
        Files.writeString(root.resolve(KEEP_DAYS), days.toString())
    }
}
