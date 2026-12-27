package dev.psst.chat

/**
 * Where a line that is no DM goes, told once from what it is: the one rule the unread counts, the game's chat and
 * the chat app all follow. [C] stands for a channel.
 */
class Route<C>(
    /** Said again and again, or marked so: in Spam. */
    val ad: Boolean,
    /** A player's, not the server's own. */
    val player: Boolean,
    /** Channels that keep their lines apart and own it: a mod's, a script's, or one set so. */
    val owners: List<C> = emptyList(),
    /** Whether it is theirs only: out of everything else, unless every owner takes it for news. */
    val theirs: Boolean = false,
    /** The config's and the pack's channels whose lines it is. */
    val matches: List<C> = emptyList(),
    /** Whether it is out of Global for being theirs, unless each of those takes it for news. */
    val elsewhere: Boolean = matches.isNotEmpty(),
) {
    /** In the channel of a mod's or a script's. */
    fun inOwner(channel: C) = channel in owners

    /** In a channel of the config's or the pack's. */
    fun inChannel(channel: C) = !ad && (channel in owners || !theirs && channel in matches)

    /** In # Server: the server's own lines. */
    val inServer get() = !theirs && !player

    val inSpam get() = !theirs && ad

    /**
     * In Global: a player's line in no channel, and the server's where # Server is off or it answers a command just
     * sent ([reply]).
     */
    fun inGlobal(serverOn: Boolean, reply: Boolean) = !theirs && !ad && !elsewhere && (player || reply || !serverOn)

    /** In the game's own chat with no tab open, which has all that no channel took away. */
    val inGame get() = !theirs && !ad

    /** Where it is counted unread: a mod's channels, then Spam alone, else Server, the channels and Global. */
    class Counted<C>(val owners: List<C>, val spam: Boolean, val server: Boolean, val channels: List<C>, val global: Boolean)

    fun counted(serverOn: Boolean): Counted<C> = if (theirs || ad) {
        Counted(owners, spam = !theirs && ad, server = false, channels = emptyList(), global = false)
    } else {
        Counted(owners, spam = false, server = serverOn && !player, channels = matches, global = inGlobal(serverOn, false))
    }
}
