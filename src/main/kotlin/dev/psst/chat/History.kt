package dev.psst.chat

import dev.psst.Psst
import dev.psst.ui.ChatApp
import net.minecraft.client.Minecraft
import java.util.concurrent.Executors

/**
 * Keeps the chat and the DM tabs across sessions: each account's in psst/<uuid>/history.db (see [HistoryStore]).
 * The file is used on a thread of its own, in the order things are asked, so that the game never waits on it;
 * answers come back on the game's.
 */
object History {
    private val IO = Executors.newSingleThreadExecutor { r -> Thread(r, "psst-dms").apply { isDaemon = true } }

    /** Only touched on the IO thread. */
    private var store: HistoryStore? = null

    /** The account whose file is open. */
    private var account: String? = null

    /** The server what is read and written is of, see [DmTabs.scope]; "" for a world of one's own. */
    var server = ""
        private set

    /** The address connected to when [server] was told: packs read again while on it don't move the history. */
    private var address: String? = null

    const val FILE = "history.db"

    /**
     * Opens the account's file when it logs in, and brings back the chat and the tabs it had open on the server it
     * is on, again on another server. Left as it is while not connected.
     */
    fun tick() {
        val uuid = Psst.account
        val mc = Minecraft.getInstance()
        if (uuid == null || mc.connection == null) return
        val connected = mc.currentServer?.ip?.lowercase().orEmpty()
        val opened = uuid != account
        if (!opened && connected == address) return
        address = connected
        val here = DmTabs.scope().removeSuffix(":25565")
        if (!opened && here == server) return
        // what waits to be written is the last server's
        ChatHistory.save()
        account = uuid
        server = here
        DmTabs.reset()
        ChatApp.forget()
        if (opened) open()
        use({ it.openTabs(here) }, DmTabs::restore)
        ChatHistory.restore()
    }

    private fun open() {
        val file = Psst.accountDir().resolve(FILE)
        val keepDays = Psst.config.chatKeepDays
        IO.execute {
            try {
                store?.close()
                store = null
                store = HistoryStore(file).also { s ->
                    if (keepDays > 0) s.forget(System.currentTimeMillis() - keepDays * 86_400_000L, dms = false)
                }
            } catch (e: Exception) {
                Psst.LOG.error("History off: could not open {}", file, e)
            }
        }
    }

    /** The game closing: what was asked written before it does. */
    fun close() {
        IO.execute { runCatching { store?.close() } }
        IO.shutdown()
        IO.awaitTermination(3, java.util.concurrent.TimeUnit.SECONDS)
    }

    internal fun run(job: (HistoryStore) -> Unit) {
        // the game closing: the file is shut already
        if (IO.isShutdown) return
        IO.execute {
            val s = store ?: return@execute
            try {
                job(s)
            } catch (e: Exception) {
                Psst.LOG.warn("History: {}", e.toString())
            }
        }
    }

    /** Reads from the file, then hands the result over on the game's thread. */
    internal fun <T> use(query: (HistoryStore) -> T, then: (T) -> Unit) {
        run { s ->
            val result = query(s)
            Minecraft.getInstance().execute { then(result) }
        }
    }

    internal fun save(partner: String, json: String) {
        val now = System.currentTimeMillis()
        val server = server
        run { it.add(server, partner, now, json) }
    }

    internal fun setOpen(name: String, open: Boolean) {
        val now = System.currentTimeMillis()
        val server = server
        run { it.setOpen(server, name, open, now) }
    }

    internal fun history(name: String, limit: Int, then: (List<HistoryStore.Row>) -> Unit) {
        val server = server
        use({ it.last(server, name, limit) }, then)
    }
}
