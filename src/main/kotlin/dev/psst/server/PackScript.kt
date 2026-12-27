package dev.psst.server

import com.google.gson.Gson
import dev.psst.script.Sandbox
import dev.psst.script.plain
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Context
import org.mozilla.javascript.Function
import org.mozilla.javascript.ScriptRuntime
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.Undefined

/**
 * A pack's `pack.js` run to hear what it declares: who it is and what its server's chat is like. Nothing it asks for
 * is done here, so a pack not yet accepted can be read. What it does beyond declaring ([code]) is for
 * [dev.psst.script.Scripts] to run, once the pack is on.
 */
internal class PackScript private constructor() {
    private var declared: Map<String, Any?>? = null

    /** The `server` half: the fields of a [ServerPreset], as plain values. */
    private val server = LinkedHashMap<String, Any?>()

    /** Whether it has behaviour of its own, to be run while the pack is on. */
    var code = false
        private set

    val manifest: Pack.Manifest get() = GSON.fromJson(GSON.toJsonTree(requireNotNull(declared) { "no psst.pack" }), Pack.Manifest::class.java)

    /** What it declares of a server, or null when nothing. */
    val preset: ServerPreset? get() = if (server.isEmpty()) null else GSON.fromJson(GSON.toJsonTree(server), ServerPreset::class.java)

    private fun add(list: String, value: Any?) {
        @Suppress("UNCHECKED_CAST")
        (server.getOrPut(list) { ArrayList<Any?>() } as MutableList<Any?>) += value
    }

    private fun menu(which: String, value: Any?) {
        @Suppress("UNCHECKED_CAST")
        val menus = server.getOrPut("menus") { LinkedHashMap<String, Any?>() } as MutableMap<String, Any?>
        @Suppress("UNCHECKED_CAST")
        (menus.getOrPut(which) { ArrayList<Any?>() } as MutableList<Any?>) += value
    }

    private fun api(cx: Context, scope: Scriptable): Scriptable {
        val o = cx.newObject(scope)
        fun function(body: (Array<Any?>) -> Any?): Function {
            val f = object : BaseFunction() {
                override fun call(cx: Context, scope: Scriptable, thisObj: Scriptable?, args: Array<Any?>): Any? = body(args) ?: Undefined.instance
            }
            ScriptRuntime.setFunctionProtoAndParent(f, scope)
            return f
        }
        fun define(name: String, body: (Array<Any?>) -> Any?) = ScriptableObject.putProperty(o, name, function(body))
        fun first(a: Array<Any?>) = plain(a.firstOrNull())

        define("pack") { a ->
            @Suppress("UNCHECKED_CAST")
            declared = first(a) as? Map<String, Any?>
            null
        }
        for (field in listOf("chat", "commands", "serverLines", "servers")) {
            define(field) { a ->
                server[field] = first(a)
                null
            }
        }
        for ((call, list) in listOf("channel" to "channels", "filter" to "filters", "replace" to "replacements", "actionBar" to "actionBar", "request" to "prompts")) {
            define(call) { a ->
                add(list, first(a))
                null
            }
        }
        // an item declared ({label, command}) is data; one with a function is behaviour
        for ((call, which) in listOf("playerMenu" to "player", "serverMenu" to "server")) {
            define(call) { a ->
                if (a.size == 1) menu(which, first(a)) else code = true
                null
            }
        }
        for (behaviour in listOf("onLine", "onDm", "onSent", "group", "hide", "command", "send", "notify")) {
            define(behaviour) { _ ->
                code = true
                null
            }
        }
        for (behaviour in listOf("prompt", "after", "every")) {
            define(behaviour) { _ ->
                code = true
                function { null }
            }
        }
        define("setting") { a ->
            code = true
            val start = a.getOrNull(2) == true
            function { start }
        }
        for (nothing in listOf("log", "save", "load", "server")) define(nothing) { _ -> null }
        return o
    }

    companion object {
        private val GSON = Gson()

        /** What [source] declares. Throws when it fails, or runs too long. */
        fun read(source: String): PackScript {
            val read = PackScript()
            Sandbox.call { cx ->
                val scope = Sandbox.scope(cx)
                ScriptableObject.putProperty(scope, "psst", read.api(cx, scope))
                cx.evaluateString(scope, source, Pack.MAIN, 1, null)
            }
            return read
        }
    }
}
