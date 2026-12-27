package dev.psst.script

import org.mozilla.javascript.Function
import org.mozilla.javascript.NativeArray
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.Undefined

/**
 * A script's value as a plain one: maps, lists, strings, numbers and booleans, a RegExp as its source (for Java's
 * regexes, with its "i" kept); null for undefined and for what is none of these.
 */
internal fun plain(v: Any?): Any? = when {
    v == null || v is Undefined || v === Scriptable.NOT_FOUND || v is Function && (v as Scriptable).className != "RegExp" -> null
    v is CharSequence -> v.toString()
    v is Boolean -> v
    v is Number -> if (v.toDouble() % 1.0 == 0.0) v.toLong() else v.toDouble()
    v is NativeArray -> (0 until v.length.toInt()).map { plain(ScriptableObject.getProperty(v, it)) }
    v is Scriptable && v.className == "RegExp" -> {
        val flags = if (ScriptableObject.getProperty(v, "ignoreCase") == true) "(?i)" else ""
        flags + ScriptableObject.getProperty(v, "source").toString()
    }
    v is Scriptable -> v.ids.filterIsInstance<String>().associateWith { plain(ScriptableObject.getProperty(v, it)) }.filterValues { it != null }
    else -> null
}
