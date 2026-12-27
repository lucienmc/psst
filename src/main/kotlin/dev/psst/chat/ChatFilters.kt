package dev.psst.chat

import dev.psst.Psst
import dev.psst.PsstConfig
import dev.psst.api.Scope
import dev.psst.server.Pack
import dev.psst.server.Packs
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/**
 * Server spam hidden from the chat, by the config's regexes. Hidden lines are dropped before the chat keeps
 * them, so they don't push real lines out of its history; the log still has them, and handlers still see them.
 */
object ChatFilters {
    private var patterns: List<Pattern> = emptyList()

    /** What plugins and scripts hide besides the config's ([dev.psst.api.PsstApi.hideLines]), each where it applies. */
    val plugins: MutableList<Pair<Pattern, Scope>> = java.util.concurrent.CopyOnWriteArrayList()

    /** After the config changed. */
    fun reload(config: PsstConfig, packs: List<Pack> = Packs.here()) {
        patterns = compile(active(config, packs))
    }

    /** What tells a pack's filter in [PsstConfig.packFilters]. */
    fun key(pack: Pack, filter: PsstConfig.ChatFilter): String = "${pack.id}/${filter.name}"

    /** The config's filters and those of the [packs] we are with, the ones that are on. */
    fun active(config: PsstConfig, packs: List<Pack>): List<PsstConfig.ChatFilter> = config.chatFilters.filter { it.enabled } +
        packs.flatMap { pack -> pack.preset?.filters.orEmpty().filter { config.packFilters[key(pack, it)] ?: it.enabled } }

    fun compile(filters: List<PsstConfig.ChatFilter>): List<Pattern> = filters.mapNotNull { f ->
        val source = f.pattern
        if (source.isNullOrBlank()) return@mapNotNull null
        try {
            Pattern.compile(source)
        } catch (e: PatternSyntaxException) {
            Psst.LOG.warn("Chat filter {} is not a valid regex, skipped: {}", source, e.description)
            null
        }
    }

    /** Whether the line stays out of the chat. Only while connected. */
    @JvmStatic
    fun hides(message: Component): Boolean {
        if (!Psst.active()) return false
        val text = ChatFormatting.stripFormatting(message.string) ?: return false
        // the answer to a chat tab's channel switch, which the mod sent, not you
        if (DmTabs.hidesSwitchAnswer(text)) return true
        // a passing status: in the action bar instead
        if (ActionBarLines.takes(message, text)) return true
        // every line seen once, as it comes: ads are told by how often they are said
        if (Ads.observe(text) && Ads.hide()) return true
        if (patterns.isNotEmpty() && matches(patterns, text)) return true
        if (plugins.isEmpty()) return false
        val address = Packs.address()
        return plugins.any { (pattern, scope) -> scope.covers(address) && pattern.matcher(text).find() }
    }

    fun matches(patterns: List<Pattern>, text: String): Boolean = patterns.any { it.matcher(text).find() }

    /** For the settings screen: why a regex is refused, if it is. */
    fun invalid(regex: String): String? = try {
        Pattern.compile(regex)
        null
    } catch (e: PatternSyntaxException) {
        e.description
    }
}
