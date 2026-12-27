package dev.psst.script

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dev.pane.Theme
import dev.psst.Psst
import dev.psst.api.Channel
import dev.psst.api.ChatLine
import dev.psst.api.LineEvent
import dev.psst.api.ListedPlayer
import dev.psst.api.MenuItem
import dev.psst.api.PlayerGroup
import dev.psst.api.Plugins
import dev.psst.api.Prompt
import dev.psst.api.PromptAction
import dev.psst.api.PsstApi
import dev.psst.api.Scope
import dev.psst.chat.Prompts
import dev.psst.compat.Game
import dev.psst.server.Pack
import dev.psst.server.Packs
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Context
import org.mozilla.javascript.Function
import org.mozilla.javascript.ScriptRuntime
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

    /** Who a script's registrations are kept under. */
    private const val OWNER = "script:"

    private class Loaded(val file: String, val scope: Scriptable, val api: PsstApi, val where: Scope) {
        val store = ScriptStore(FabricLoader.getInstance().configDir.resolve("psst/script-data/" + file.replace('/', '_') + ".json"))

        /** The prompts it showed, to take away with it. */
        val prompts = ArrayList<Prompt>()

        /** The toggles it asked for in the settings: key, label and how it starts. */
        val settings = ArrayList<Setting>()

        fun on(s: Setting): Boolean = store[SETTING + s.key]?.toBoolean() ?: s.start
    }

    private class Setting(val key: String, val label: String, val start: Boolean)

    private const val SETTING = "setting:"
    private const val MAX_TIMERS = 32

    private val timers = Timers<Pair<Loaded, Function>>()

    /** A toggle of a script's, for the settings' Plugins page. */
    class Toggle(val label: String, val start: Boolean, val get: () -> Boolean, val set: (Boolean) -> Unit)

    fun toggles(file: String): List<Toggle> = loaded.firstOrNull { it.file == file }?.let { l ->
        l.settings.map { s -> Toggle(s.label, s.start, { l.on(s) }, { l.store[SETTING + s.key] = it.toString() }) }
    }.orEmpty()

    /** The timers that are due, of the scripts that apply where we are. */
    fun tick(now: Long) {
        if (timers.size == 0) return
        for ((l, f) in timers.due(now)) if (l.where.covers(Packs.address())) call(l, f, { emptyArray() })
    }

    private val loaded = ArrayList<Loaded>()

    /** The last things that went wrong in scripts, newest last: the file and what. */
    val errors = ArrayList<Pair<String, String>>()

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
                load(name, { source }, pack.scope, allowed[name].orEmpty().toSet() + asked)
            }
        }
        Psst.LOG.info("Scripts: {} read, {} failed", loaded.size, errors.size)
    }

    private fun unload() {
        Plugins.remove { it.startsWith(OWNER) }
        loaded.forEach { l -> l.prompts.forEach(Prompts::dismiss) }
        timers.clear()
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
            val l = Loaded(file, scope, Plugins.api(OWNER + file, where), where)
            ScriptableObject.putProperty(scope, "psst", api(cx, scope, l, allow))
            try {
                cx.evaluateString(scope, source(), file, 1, null)
                loaded += l
            } catch (e: Throwable) {
                // what it added before failing goes too: a script is all or nothing
                Plugins.remove { it == OWNER + file }
                l.prompts.forEach(Prompts::dismiss)
                timers.removeIf { it.first === l }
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
        define("onLine") { a -> (a.firstOrNull() as? Function)?.let { f -> l.api.onLine { e -> call(l, f, { cx -> arrayOf(line(cx, l, e)) }) } }; null }
        define("onDm") { a -> (a.firstOrNull() as? Function)?.let { f -> l.api.onDm { from, message -> call(l, f, { arrayOf(from, message) }) } }; null }
        define("onSent") { a -> (a.firstOrNull() as? Function)?.let { f -> l.api.onSent { call(l, f, { emptyArray() }) } }; null }
        define("hide") { a ->
            regex(a.firstOrNull())?.let { l.api.hideLines(it.toRegex()) }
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
                l.api.channel(ScriptChannel(name, short, pattern, regex(prop(spec, "news")), text(spec, "prefix")))
            }
            null
        }
        if (l.file.substringAfter('/', "") != "") declarations(l, ::define)
        define("notify") { a ->
            if (l.where.covers(Packs.address()) && need("notify")) {
                Game.show(
                    Component.literal(Psst.PREFIX + a.firstOrNull()?.let(Context::toString)).withStyle(ChatFormatting.GRAY),
                )
            }
            null
        }
        fun function(body: () -> Any?): Function {
            val f = object : BaseFunction() {
                override fun call(cx: Context, scope: Scriptable, thisObj: Scriptable?, args: Array<Any?>): Any? = body() ?: Undefined.instance
            }
            ScriptRuntime.setFunctionProtoAndParent(f, scope)
            return f
        }

        fun menuItem(a: Array<Any?>, items: (String, Function) -> Unit) {
            val label = a.getOrNull(0)?.let(Context::toString)
            val f = a.getOrNull(1) as? Function
            // one declared ({label, command}) was read with its pack
            if (a.size == 1 && l.file.endsWith("/${Pack.MAIN}")) return
            if (label == null || f == null) fail(l.file, "a menu item needs a label and a function") else items(label, f)
        }
        define("group") { a ->
            (a.firstOrNull() as? Function)?.let { f -> l.api.groupPlayers { p -> group(l, f, p) } }
            null
        }
        define("playerMenu") { a ->
            menuItem(a) { label, f -> l.api.playerMenu { name -> listOf(MenuItem(label) { call(l, f, { arrayOf(name) }) }) } }
            null
        }
        define("serverMenu") { a ->
            menuItem(a) { label, f -> l.api.serverMenu { listOf(MenuItem(label) { call(l, f, { emptyArray() }) }) } }
            null
        }
        define("command") { a ->
            val name = a.getOrNull(0)?.let(Context::toString)?.removePrefix("/")
            val f = a.getOrNull(1) as? Function
            if (name.isNullOrBlank() || f == null) {
                fail(l.file, "psst.command needs a name and a function")
            } else {
                l.api.command(name) { args -> call(l, f, { arrayOf(args) }) }
            }
            null
        }
        define("prompt") { a ->
            val spec = a.firstOrNull() as? Scriptable ?: return@define null
            // a pack's script shows nothing on other servers, its top-level code included
            if (!l.where.covers(Packs.address())) return@define function { null }
            val buttons = (prop(spec, "buttons") as? Scriptable)?.let { list ->
                list.ids.filterIsInstance<Int>().mapNotNull { i ->
                    val b = ScriptableObject.getProperty(list, i) as? Scriptable ?: return@mapNotNull null
                    val run = prop(b, "run") as? Function
                    PromptAction(text(b, "label") ?: "OK", prop(b, "primary") == true) { if (run != null) call(l, run, { emptyArray() }) }
                }
            }.orEmpty()
            val seconds = (prop(spec, "seconds") as? Number)?.toLong() ?: 0
            val prompt = Prompt(text(spec, "title") ?: l.file, text(spec, "text").orEmpty(), Theme.ACCENT, buttons, text(spec, "face"), seconds * 1_000)
            l.prompts.removeIf { it.expired() }
            l.prompts += prompt
            Prompts.show(prompt)
            function { Prompts.dismiss(prompt) }
        }
        fun timer(a: Array<Any?>, repeat: Boolean): Function? {
            val ms = (a.getOrNull(0) as? Number)?.toLong()
            val f = a.getOrNull(1) as? Function
            if (ms == null || f == null) {
                fail(l.file, "a timer needs milliseconds and a function")
                return null
            }
            if (timers.size >= MAX_TIMERS) {
                fail(l.file, "too many timers")
                return null
            }
            val cancel = timers.add(System.currentTimeMillis(), ms, repeat, l to f)
            return function { cancel() }
        }
        define("after") { a -> timer(a, false) }
        define("every") { a -> timer(a, true) }
        define("save") { a ->
            val key = a.getOrNull(0)?.let(Context::toString)
            val value = a.getOrNull(1)?.takeIf { it !is Undefined }?.let(Context::toString)
            if (key != null && !key.startsWith(SETTING) && !l.store.set(key, value)) fail(l.file, "psst.save: its file is full")
            null
        }
        define("load") { a -> a.firstOrNull()?.let(Context::toString)?.let { l.store[it] } }
        define("setting") { a ->
            val key = a.getOrNull(0)?.let(Context::toString) ?: return@define null
            val s = Setting(key, a.getOrNull(1)?.let(Context::toString) ?: key, a.getOrNull(2) == true)
            l.settings.removeIf { it.key == key }
            l.settings += s
            function { l.on(s) }
        }
        define("server") { _ ->
            Packs.address()?.let { address ->
                val server = cx.newObject(scope)
                ScriptableObject.putProperty(server, "address", address)
                ScriptableObject.putProperty(server, "subServer", Psst.profile().subServer())
                server
            }
        }
        define("send") { a ->
            val mc = Minecraft.getInstance()
            val text = a.firstOrNull()?.let(Context::toString)
            if (l.where.covers(Packs.address()) && need("send") && text != null && mc.player != null) {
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
        val source = plain(v)?.toString()?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { Pattern.compile(source) }.getOrNull()
    }

    /** A channel a script added: the lines [pattern] finds are its, and [news] ones stay in the chat too. */
    private class ScriptChannel(name: String, short: String, val pattern: Pattern, val news: Pattern?, val prefix: String?) : Channel(name, short) {
        override fun owns(text: String) = pattern.matcher(text).find()
        override fun news(text: String) = news?.matcher(text)?.find() == true
        override fun shown() = true
        override fun prefix(): String? = prefix
    }

    /**
     * The calls a pack's `pack.js` declares with ([dev.psst.server.PackScript]): read with the pack, so running it
     * passes over them. In its `scripts/` they would do nothing, which is said.
     */
    private fun declarations(l: Loaded, define: (String, (Array<Any?>) -> Any?) -> Unit) {
        val main = l.file.endsWith("/${Pack.MAIN}")
        for (call in listOf("pack", "chat", "commands", "serverLines", "servers", "channel", "filter", "replace", "actionBar", "request")) {
            define(call) { _ ->
                if (!main) fail(l.file, "psst.$call is declared in ${Pack.MAIN}")
                null
            }
        }
    }

    // ---- what a script is told

    private fun line(cx: Context, l: Loaded, e: LineEvent): Scriptable {
        val o = cx.newObject(l.scope)
        val chat: ChatLine? = e.chat
        ScriptableObject.putProperty(o, "text", e.text)
        ScriptableObject.putProperty(o, "player", chat != null)
        ScriptableObject.putProperty(o, "name", chat?.username)
        ScriptableObject.putProperty(o, "rank", chat?.rank)
        ScriptableObject.putProperty(o, "message", chat?.message)
        ScriptableObject.putProperty(o, "dm", chat?.dm == true)
        ScriptableObject.putProperty(o, "sent", chat?.type == ChatLine.Type.SENT)
        return o
    }

    /** What the script's grouping says of a player: `{name, order, color}`, or nothing. */
    private fun group(l: Loaded, f: Function, p: ListedPlayer): PlayerGroup? {
        var said: Any? = null
        call(l, f, { cx ->
            val o = cx.newObject(l.scope)
            for ((key, value) in listOf("name" to p.name, "displayName" to p.displayName, "team" to p.team, "ping" to p.ping, "favorite" to p.favorite)) {
                ScriptableObject.putProperty(o, key, value)
            }
            arrayOf(o)
        }) { said = plain(it) }
        val group = said as? Map<*, *> ?: return null
        val name = group["name"] as? String ?: return null
        return PlayerGroup(name, (group["order"] as? Number)?.toInt() ?: 0, group["color"] as? String ?: "")
    }

    private fun call(l: Loaded, f: Function, args: (Context) -> Array<Any?>, result: (Any?) -> Unit = {}) {
        Sandbox.call { cx ->
            try {
                result(f.call(cx, l.scope, l.scope, args(cx)))
            } catch (e: Throwable) {
                fail(l.file, e.message ?: e.toString(), e)
            }
        }
    }
}
