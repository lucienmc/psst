package dev.psst.chat

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Kept chat components, between the two ways the game writes their clicks and hovers: `clickEvent` and `hoverEvent`
 * before 1.21.5, `click_event` and `hover_event` with other fields inside from then. A history shared by game versions
 * holds both, and each version reads only its own, dropping the other's without a word.
 */
object ComponentJson {
    /** [json] with its clicks and hovers as a game from 1.21.5 ([modern]) or before writes them. */
    fun adapt(json: String, modern: Boolean): String = rewrite(json) { o ->
        val click = o.remove(if (modern) "clickEvent" else "click_event") as? JsonObject
        click?.let { click(it, modern) }?.let { o.add(if (modern) "click_event" else "clickEvent", it) }
        val hover = o.remove(if (modern) "hoverEvent" else "hover_event") as? JsonObject
        hover?.let { hover(it, modern) }?.let { o.add(if (modern) "hover_event" else "hoverEvent", it) }
    }

    /** [json] with no clicks or hovers: for a line whose own this version can't read. */
    fun plain(json: String): String = rewrite(json) { o ->
        for (key in listOf("clickEvent", "click_event", "hoverEvent", "hover_event")) o.remove(key)
    }

    private fun rewrite(json: String, change: (JsonObject) -> Unit): String {
        val root = JsonParser.parseString(json)
        walk(root, change)
        return root.toString()
    }

    /** [change] made to a component and all the components in it. */
    private fun walk(e: JsonElement, change: (JsonObject) -> Unit) {
        if (e is JsonArray) e.forEach { walk(it, change) }
        if (e !is JsonObject) return
        change(e)
        for (key in listOf("extra", "with", "separator")) e.get(key)?.let { walk(it, change) }
        for (key in listOf("hoverEvent", "hover_event")) {
            val hover = e.get(key) as? JsonObject ?: continue
            if (hover.string("action") != "show_text") continue
            (hover.get("contents") ?: hover.get("value"))?.let { walk(it, change) }
        }
    }

    /** The field a click's text is in from 1.21.5, by its action; before, always `value`. */
    private val CLICK_FIELDS = mapOf(
        "open_url" to "url",
        "open_file" to "path",
        "run_command" to "command",
        "suggest_command" to "command",
        "change_page" to "page",
        "copy_to_clipboard" to "value",
    )

    /** A click in the other way of writing it, null for one the older way has no name for. */
    private fun click(click: JsonObject, modern: Boolean): JsonObject? {
        val action = click.string("action") ?: return null
        val field = CLICK_FIELDS[action] ?: return null
        val value = click.string(if (modern) "value" else field) ?: return null
        val out = JsonObject()
        out.addProperty("action", action)
        when {
            !modern -> out.addProperty("value", value)
            action == "change_page" -> out.addProperty(field, value.toIntOrNull() ?: return null)
            else -> out.addProperty(field, value)
        }
        return out
    }

    /**
     * A hover in the other way of writing it, null if it can't be carried over. An item's `tag` (before 1.20.5) is
     * left out: its contents became components, which the text of a tag doesn't turn into.
     */
    private fun hover(hover: JsonObject, modern: Boolean): JsonObject? {
        val action = hover.string("action") ?: return null
        val contents = hover.get("contents")
        val out = JsonObject()
        out.addProperty("action", action)
        when (action) {
            "show_text" -> out.add(if (modern) "value" else "contents", contents ?: hover.get("value") ?: return null)
            "show_item" -> {
                val from = if (modern) contents ?: return null else hover
                val item = JsonObject()
                if (from is JsonObject) {
                    for (key in listOf("id", "count", "components")) from.get(key)?.let { item.add(key, it) }
                } else {
                    item.add("id", from)
                }
                if (!item.has("id")) return null
                if (modern) item.entrySet().forEach { (key, v) -> out.add(key, v) } else out.add("contents", item)
            }
            // the entity's type is `type` then `id`, its UUID `id` then `uuid`
            "show_entity" -> {
                val from = if (modern) contents as? JsonObject ?: return null else hover
                val entity = if (modern) out else JsonObject().also { out.add("contents", it) }
                entity.add(if (modern) "id" else "type", from.get(if (modern) "type" else "id") ?: return null)
                entity.add(if (modern) "uuid" else "id", from.get(if (modern) "id" else "uuid") ?: return null)
                from.get("name")?.let { entity.add("name", it) }
            }
            else -> return null
        }
        return out
    }

    private fun JsonObject.string(key: String): String? = get(key)?.takeIf { it.isJsonPrimitive }?.asString
}
