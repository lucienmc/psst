package dev.psst.chat

import org.sqlite.JDBC
import java.nio.file.Path
import java.sql.Connection
import java.util.Properties

/**
 * An account's history in one SQLite file: its chat's lines, its DMs, which DM tabs it had open, each under the server
 * they are of. Not thread-safe: one thread uses it. Other games may have the same file open, where
 * history is shared.
 */
class HistoryStore(file: Path) : AutoCloseable {
    /** A DM as the chat showed it: chat component JSON. */
    data class Row(val time: Long, val json: String)

    /** A line of the chat as it came: [session] when its connection began, [reply] an answer to a command. */
    data class ChatRow(val time: Long, val session: Long, val reply: Boolean, val json: String)

    // straight from the driver: DriverManager may not see it through the game's class loader
    private val db: Connection = JDBC().connect("jdbc:sqlite:" + file.toAbsolutePath(), Properties())

    init {
        db.createStatement().use { s ->
            // another game writing: waited for, not an error
            s.execute("PRAGMA busy_timeout=5000")
            s.execute("PRAGMA journal_mode=WAL")
            s.execute(
                """
                CREATE TABLE IF NOT EXISTS messages (
                  id INTEGER PRIMARY KEY,
                  server TEXT NOT NULL,
                  partner TEXT NOT NULL COLLATE NOCASE,
                  time INTEGER NOT NULL,
                  json TEXT NOT NULL)
                """.trimIndent(),
            )
            s.execute("CREATE INDEX IF NOT EXISTS messages_by_server ON messages (server, partner, id)")
            s.execute(
                """
                CREATE TABLE IF NOT EXISTS chat (
                  id INTEGER PRIMARY KEY,
                  server TEXT NOT NULL,
                  time INTEGER NOT NULL,
                  session INTEGER NOT NULL,
                  reply INTEGER NOT NULL,
                  json TEXT NOT NULL)
                """.trimIndent(),
            )
            s.execute("CREATE INDEX IF NOT EXISTS chat_by_time ON chat (time)")
            s.execute("CREATE INDEX IF NOT EXISTS chat_by_server ON chat (server, id)")
            s.execute(
                """
                CREATE TABLE IF NOT EXISTS open_tabs (
                  server TEXT NOT NULL,
                  name TEXT NOT NULL COLLATE NOCASE,
                  opened INTEGER NOT NULL,
                  PRIMARY KEY (server, name))
                """.trimIndent(),
            )
        }
    }

    fun add(server: String, partner: String, time: Long, json: String) {
        db.prepareStatement("INSERT INTO messages (server, partner, time, json) VALUES (?, ?, ?, ?)").use { s ->
            s.setString(1, server)
            s.setString(2, partner)
            s.setLong(3, time)
            s.setString(4, json)
            s.executeUpdate()
        }
    }

    /** The last [limit] messages with that player, oldest first. */
    fun last(server: String, partner: String, limit: Int): List<Row> {
        val rows = ArrayList<Row>()
        db.prepareStatement("SELECT time, json FROM messages WHERE server = ? AND partner = ? ORDER BY id DESC LIMIT ?").use { s ->
            s.setString(1, server)
            s.setString(2, partner)
            s.setInt(3, limit)
            s.executeQuery().use { r -> while (r.next()) rows += Row(r.getLong(1), r.getString(2)) }
        }
        return rows.asReversed()
    }

    fun addChat(server: String, rows: List<ChatRow>) {
        db.autoCommit = false
        try {
            db.prepareStatement("INSERT INTO chat (server, time, session, reply, json) VALUES (?, ?, ?, ?, ?)").use { s ->
                for (r in rows) {
                    s.setString(1, server)
                    s.setLong(2, r.time)
                    s.setLong(3, r.session)
                    s.setInt(4, if (r.reply) 1 else 0)
                    s.setString(5, r.json)
                    s.executeUpdate()
                }
            }
            db.commit()
        } finally {
            db.autoCommit = true
        }
    }

    /** The chat's last [limit] lines, oldest first. */
    fun lastChat(server: String, limit: Int): List<ChatRow> {
        val rows = ArrayList<ChatRow>()
        db.prepareStatement("SELECT time, session, reply, json FROM chat WHERE server = ? ORDER BY id DESC LIMIT ?").use { s ->
            s.setString(1, server)
            s.setInt(2, limit)
            s.executeQuery().use { r -> while (r.next()) rows += ChatRow(r.getLong(1), r.getLong(2), r.getInt(3) != 0, r.getString(4)) }
        }
        return rows.asReversed()
    }

    /** How many chat lines and DMs it holds. */
    fun counts(): Pair<Long, Long> = db.createStatement().use { s ->
        val chat = s.executeQuery("SELECT COUNT(*) FROM chat").use { it.next(); it.getLong(1) }
        val dms = s.executeQuery("SELECT COUNT(*) FROM messages").use { it.next(); it.getLong(1) }
        chat to dms
    }

    /** Chat lines older than [time] gone; DMs too if [dms]. The file shrinks to what is left. */
    fun forget(time: Long, dms: Boolean) {
        db.prepareStatement("DELETE FROM chat WHERE time < ?").use { it.setLong(1, time); it.executeUpdate() }
        if (dms) db.prepareStatement("DELETE FROM messages WHERE time < ?").use { it.setLong(1, time); it.executeUpdate() }
        db.createStatement().use {
            it.execute("PRAGMA wal_checkpoint(TRUNCATE)")
            it.execute("VACUUM")
        }
    }

    fun setOpen(server: String, name: String, open: Boolean, time: Long) {
        val sql = if (open) {
            "INSERT OR IGNORE INTO open_tabs (server, name, opened) VALUES (?, ?, ?)"
        } else {
            "DELETE FROM open_tabs WHERE server = ? AND name = ?"
        }
        db.prepareStatement(sql).use { s ->
            s.setString(1, server)
            s.setString(2, name)
            if (open) s.setLong(3, time)
            s.executeUpdate()
        }
    }

    /** The tabs open when last played, in the order they opened. */
    fun openTabs(server: String): List<String> {
        val names = ArrayList<String>()
        db.prepareStatement("SELECT name FROM open_tabs WHERE server = ? ORDER BY opened, rowid").use { s ->
            s.setString(1, server)
            s.executeQuery().use { r ->
                while (r.next()) names += r.getString(1)
            }
        }
        return names
    }

    override fun close() = db.close()
}
