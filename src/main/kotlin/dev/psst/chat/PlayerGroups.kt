package dev.psst.chat

import dev.psst.api.ListedPlayer
import dev.psst.api.Plugins
import dev.psst.ui.ChannelColors
import dev.psst.ui.NameColors
import net.minecraft.ChatFormatting
import net.minecraft.client.multiplayer.PlayerInfo
import net.minecraft.network.chat.Component
import net.minecraft.world.scores.PlayerTeam

/**
 * Which group a player is listed in, the same in the members panel and the player list: one a pack, script or plugin
 * gives, else the rank before their name as the server shows it, else none. Favorites and who is offline are the
 * lists' own, above and below these.
 */
object PlayerGroups {
    /** [title] the group's name, null for none; [sort] orders the groups; [color] its heading's. */
    class Listed(val title: String?, val sort: String, val color: Int?)

    private class Cached(val key: String, val at: Long, val listed: Listed)

    /** Asked again after this, so a group told by more than the name and team follows. */
    private const val KEPT_MS = 5_000L

    private val cache = HashMap<String, Cached>()

    /** After what gives groups changed. */
    fun clear() = cache.clear()

    /** The name as the server's player list shows it, the team's prefix and all. */
    fun shownAs(info: PlayerInfo): Component = info.tabListDisplayName ?: PlayerTeam.formatNameForTeam(info.team, Component.literal(info.profile.name))

    fun of(info: PlayerInfo): Listed {
        val name = info.profile.name
        val component = shownAs(info)
        val shown = ChatFormatting.stripFormatting(component.string) ?: ""
        val tab = DmTabs.playerTab(name)
        val favorite = tab != null && DmTabs.isFavorite(tab)
        val key = "$shown\u0000${info.team?.name}\u0000$favorite"
        val now = System.currentTimeMillis()
        cache[name]?.takeIf { it.key == key && now - it.at < KEPT_MS }?.let { return it.listed }
        val color = NameColors.listColors(component, name)?.first()
        val given = Plugins.group(ListedPlayer(name, shown, info.team?.name, info.latency, favorite))
        val listed = if (given != null) {
            Listed(given.name, "1" + order(given.order) + given.name, ChannelColors.named(given.color) ?: color)
        } else {
            val rank = rankOf(shown, name)
            if (rank == null) Listed(null, "3", color) else Listed(rank, "2" + info.team?.name.orEmpty() + "\u0000" + rank.uppercase(), color)
        }
        cache[name] = Cached(key, now, listed)
        return listed
    }

    /** Every Int as text that sorts as it does. */
    internal fun order(order: Int): String = (order.toLong() - Int.MIN_VALUE).toString().padStart(10, '0')

    private val SEPARATORS = Regex("""[\[\]()|»>:\-]""")
    private val SPACES = Regex("""\s+""")

    /** "[VIP] Bob" → VIP: what comes before the name, without brackets or separators; null for none. */
    fun rankOf(shown: String, name: String): String? {
        val at = shown.indexOf(name, ignoreCase = true)
        val before = when {
            at >= 0 -> shown.substring(0, at)
            // a nick hides the name: all but its last word
            ' ' in shown.trim() -> shown.trim().substringBeforeLast(' ')
            else -> ""
        }
        return before.replace(SEPARATORS, " ").trim().replace(SPACES, " ").ifEmpty { null }
    }
}
