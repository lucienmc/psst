package dev.psst.script

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dev.psst.Psst
import dev.psst.api.Channel
import dev.psst.api.LineEvent
import dev.psst.api.Plugins
import dev.psst.api.Scope
import dev.psst.chat.ChatFilters
import dev.psst.chat.ChatLine
import dev.psst.compat.Game
import dev.psst.server.Packs
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Context
import org.mozilla.javascript.Function
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.Undefined
import java.nio.file.Files
import java.nio.file.Path
import java.util.regex.Pattern

/**
 * The scripts: the `.js` files of `config/psst/scripts/`, which run everywhere, and the packs', which run on their
 * pack's addresses. Each is a plugin written in JavaScript, given a `psst` object of what
 * [dev.psst.api.PsstApi] offers and no Java. What sends a command or shows a message must be allowed per script
 * in `config/psst/scripts.json` (`{"allow": {"hello.js": ["send", "notify"]}}`); nothing is by default. A script
 * that fails is logged and left out, the others carry on. Read at start and again by `/psst reload`.
 */
object Scripts {
    private val dir: Path get() = FabricLoader.getInstance().configDir.resolve("psst/scripts")
    private val permissions: Path get() = FabricLoader.getInstance().configDir.resolve("psst/scripts.json")

    /** What a script has asked of Psst, kept to take away again on a reload. */
    private class Loaded(val file: String, val scope: Scriptable, val where: Scope) {
        /** Whether it applies on the server we are on: what it is told of, and what it adds. */
        fun here() = where.covers(Packs.address())

        val onLine = ArrayList<Function>()
        val onDm = ArrayList<Function>()
        val onSent = ArrayList<Function>()
        val channels = ArrayList<Channel>()
        val hides = ArrayList<Pair<Pattern, Scope>>()
    }

    private val loaded = ArrayList<Loaded>()

    /** The last things that went wrong in scripts, newest last: the file and what. */
    val errors = ArrayList<Pair<String, String>>()
    private var hooked = false

    /** Reads every script, after taking away what the earlier ones added. */
    fun reload() {
        unload()
        errors.clear()
        val allowed = allowed()
        val files = runCatching { Files.list(dir).use { s -> s.filter { it.fileName.toString().endsWith(".js") }.sorted().toList() } }
            .getOrDefault(emptyList())
        for (f in files) {
            val name = f.fileName.toString()
            load(name, { Files.readString(f) }, Scope.EVERYWHERE, allowed[name].orEmpty().toSet())
        }
        for (pack in Packs.all) {
            for ((script, source) in pack.scripts) {
                // "<pack>/<file>", apart from the player's own of the same name
                val name = "${pack.id}/$script"
                // accepting a pack of your own grants what it asks; a mod's is allowed by hand, as your scripts are
                val asked = if (pack.from == null) pack.manifest.permissions.toSet() else emptySet()
                load(name, { source }, Scope(pack.manifest.addresses), allowed[name].orEmpty().toSet() + asked)
            }
        }
        if (!hooked) {
            hooked = true
            Plugins.onLine { e -> dispatchLine(e) }
            Plugins.onDm { from, message -> dispatch({ it.onDm }, arrayOf(from, message)) }
            Plugins.onSent { dispatch({ it.onSent }, emptyArray()) }
        }
        Psst.LOG.info("Scripts: {} read, {} failed", loaded.size, errors.size)
    }

    private fun unload() {
        for (l in loaded) {
            Plugins.channels.removeAll(l.channels.toSet())
            ChatFilters.plugins.removeAll(l.hides.toSet())
        }
        loaded.clear()
    }

    /** The scripts allowed by hand: yours, and the mods' packs'. */
    fun allowable(): List<String> = files() + Packs.all.filter { it.from != null }.flatMap { p -> p.scripts.keys.map { "${p.id}/$it" } }

    private fun allowed(): Map<String, List<String>> = runCatching {
        if (!Files.exists(permissions)) return emptyMap()
        val type = object : TypeToken<Map<String, Map<String, List<String>>>>() {}.type
        Gson().fromJson<Map<String, Map<String, List<String>>>>(Files.readString(permissions), type)?.get("allow").orEmpty()
    }.getOrElse {
        Psst.LOG.warn("Could not read {}: {}", permissions, it.toString())
        emptyMap()
    }

    /** What a script may be allowed: sending commands or chat, writing a line of its own in the chat. */
    val PERMISSIONS = listOf("send", "notify")

    /** The scripts' files, read or not, by name. */
    fun files(): List<String> = runCatching {
        Files.list(dir).use { s -> s.map { it.fileName.toString() }.filter { it.endsWith(".js") }.sorted().toList() }
    }.getOrDefault(emptyList())

    /** Whether [file] read without failing. */
    fun running(file: String): Boolean = loaded.any { it.file == file }

    /** Whether [file] may do [what]. */
    fun allows(file: String, what: String): Boolean = what in allowed()[file].orEmpty()

    /** [file] allowed [what] or not, written to `scripts.json`, the scripts read again. */
    fun allow(file: String, what: String, on: Boolean) {
        val all = allowed().mapValues { it.value.toMutableList() }.toMutableMap()
        val list = all.getOrPut(file) { ArrayList() }
        list.remove(what)
        if (on) list += what
        if (list.isEmpty()) all.remove(file)
        runCatching {
            Files.createDirectories(permissions.parent)
            Files.writeString(permissions, com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(mapOf("allow" to all)))
        }.onFailure { Psst.LOG.warn("Could not write {}: {}", permissions, it.toString()) }
        reload()
    }

    /** Where scripts go, made if missing. */
    fun folder(): Path = dir.also { runCatching { Files.createDirectories(it) } }

    private fun fail(file: String, what: String, e: Throwable? = null) {
        errors += file to what
        if (errors.size > 50) errors.removeAt(0)
        Psst.LOG.warn("Script {}: {}", file, what, e)
    }

    private fun load(file: String, source: () -> String, where: Scope, allow: Set<String>) {
        Sandbox.call { cx ->
            val scope = Sandbox.scope(cx)
            val l = Loaded(file, scope, where)
            ScriptableObject.putProperty(scope, "psst", api(cx, scope, l, allow))
            try {
                cx.evaluateString(scope, source(), file, 1, null)
                loaded += l
            } catch (e: Throwable) {
                // what it added before failing goes too: a script is all or nothing
                Plugins.channels.removeAll(l.channels.toSet())
                ChatFilters.plugins.removeAll(l.hides.toSet())
                fail(file, e.message ?: e.toString(), e)
            }
        }
    }

    // ---- what a script gets

    private fun api(cx: Context, scope: Scriptable, l: Loaded, allow: Set<String>): Scriptable {
        val o = cx.newObject(scope)
        fun define(name: String, body: (Array<Any?>) -> Any?) {
            ScriptableObject.putProperty(o, name, object : BaseFunction() {
                override fun call(cx: Context, scope: Scriptable, thisObj: Scriptable?, args: Array<Any?>): Any? =
                    body(args) ?: Undefined.instance
            })
        }

        fun need(what: String): Boolean {
            if (what in allow) return true
            fail(l.file, "psst.$what is not allowed: add \"$what\" for ${l.file} to scripts.json")
            return false
        }
        define("log") { a -> Psst.LOG.info("[{}] {}", l.file, a.firstOrNull()?.let(Context::toString)); null }
        define("onLine") { a -> (a.firstOrNull() as? Function)?.let { l.onLine += it }; null }
        define("onDm") { a -> (a.firstOrNull() as? Function)?.let { l.onDm += it }; null }
        define("onSent") { a -> (a.firstOrNull() as? Function)?.let { l.onSent += it }; null }
        define("hide") { a ->
            val p = regex(a.firstOrNull())
            if (p != null) {
                l.hides += p to l.where
                ChatFilters.plugins += p to l.where
            }
            null
        }
        define("channel") { a ->
            val spec = a.firstOrNull() as? Scriptable
            val name = spec?.let { text(it, "name") }
            val pattern = spec?.let { regex(prop(it, "pattern")) }
            if (spec == null || name.isNullOrBlank() || pattern == null) {
                fail(l.file, "psst.channel needs a name and a pattern")
            } else {
                val short = text(spec, "short") ?: name.take(1).uppercase()
                val c = ScriptChannel(name, short, l::here, pattern, regex(prop(spec, "news")), text(spec, "prefix"))
                l.channels += c
                Plugins.channels += c
            }
            null
        }
        define("notify") { a ->
            if (need("notify")) {
                Game.show(
                    Component.literal(Psst.PREFIX + a.firstOrNull()?.let(Context::toString)).withStyle(ChatFormatting.GRAY),
                )
            }
            null
        }
        define("send") { a ->
            val mc = Minecraft.getInstance()
            val text = a.firstOrNull()?.let(Context::toString)
            if (need("send") && text != null && mc.player != null) {
                if (text.startsWith("/")) Game.sendCommand(text.substring(1)) else Game.sendChat(text)
            }
            null
        }
        return o
    }

    private fun prop(o: Scriptable, key: String): Any? =
        ScriptableObject.getProperty(o, key).takeIf { it != Scriptable.NOT_FOUND && it !is Undefined }

    private fun text(o: Scriptable, key: String): String? = prop(o, key)?.let(Context::toString)

    /** A pattern from a string, or a null (logged by the caller's own message) when it is none. */
    private fun regex(v: Any?): Pattern? {
        val source = v?.takeIf { it !is Undefined }?.let(Context::toString)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { Pattern.compile(source) }.getOrNull()
    }

    /** A channel a script added: the lines [pattern] finds are its, and [news] ones stay in the chat too. */
    private class ScriptChannel(name: String, short: String, val here: () -> Boolean, val pattern: Pattern, val news: Pattern?, val prefix: String?) : Channel(name, short) {
        override fun owns(text: String) = pattern.matcher(text).find()
        override fun news(text: String) = news?.matcher(text)?.find() == true
        override fun shown() = here()
        override fun prefix(): String? = prefix
    }

    // ---- what a script is told

    private fun dispatchLine(e: LineEvent) {
        for (l in loaded.filter { it.here() }) {
            for (f in l.onLine) {
                call(l, f) { cx ->
                    val o = cx.newObject(l.scope)
                    val chat: ChatLine? = e.chat
                    ScriptableObject.putProperty(o, "text", e.text)
                    ScriptableObject.putProperty(o, "player", chat != null)
                    ScriptableObject.putProperty(o, "name", chat?.username)
                    ScriptableObject.putProperty(o, "rank", chat?.rank)
                    ScriptableObject.putProperty(o, "message", chat?.message)
                    ScriptableObject.putProperty(o, "dm", chat?.dm == true)
                    ScriptableObject.putProperty(o, "sent", chat?.type == ChatLine.Type.SENT)
                    arrayOf(o)
                }
            }
        }
    }

    private fun dispatch(handlers: (Loaded) -> List<Function>, args: Array<Any?>) {
        for (l in loaded.filter { it.here() }) for (f in handlers(l)) call(l, f) { args }
    }

    private fun call(l: Loaded, f: Function, args: (Context) -> Array<Any?>) {
        Sandbox.call { cx ->
            try {
                f.call(cx, l.scope, l.scope, args(cx))
            } catch (e: Throwable) {
                fail(l.file, e.message ?: e.toString(), e)
            }
        }
    }
}
