package dev.psst.chat

import dev.psst.api.ChatLine
/**
 * Who the server says sent a chat message, from the player chat packets (a signed message names its sender), kept
 * a moment to be matched with the line that shows it: this is how a server with no preset still has its senders,
 * whatever its lines look like.
 */
object PacketSenders {
    private class Sent(val name: String, val content: String, val at: Long)

    private val recent = ArrayDeque<Sent>()

    /** The lines already matched, oldest first: a line is parsed again and again (its filters, its tab, a redraw). */
    private val matched = object : LinkedHashMap<String, ChatLine>() {
        override fun removeEldestEntry(eldest: Map.Entry<String, ChatLine>) = size > MATCHED
    }

    /** How long a packet's message waits for its line: it is shown after the client has checked it. */
    private const val KEEP_MS = 10_000L
    private const val MAX = 32

    /** As many as the chat keeps. */
    private const val MATCHED = 2_000

    /** [name] sent [content], just now. */
    @JvmStatic
    @Synchronized
    fun note(name: String, content: String, now: Long = System.currentTimeMillis()) {
        if (content.isEmpty()) return
        recent.addLast(Sent(name, content, now))
        while (recent.size > MAX) recent.removeFirst()
    }

    /**
     * The line, formatting stripped, as the chat of someone who just sent a message: it has their name and ends with
     * what they said, and what comes before their name is their rank. Each message matches one line, read the same from
     * then on. Null otherwise.
     */
    @Synchronized
    fun read(text: String, now: Long = System.currentTimeMillis()): ChatLine? {
        matched[text]?.let { return it }
        recent.removeAll { now - it.at > KEEP_MS }
        val sent = recent.lastOrNull { text.length > it.content.length && text.endsWith(it.content) && text.contains(it.name, ignoreCase = true) }
            ?: return null
        recent.remove(sent)
        val before = text.substring(0, text.length - sent.content.length)
        val at = before.indexOf(sent.name, ignoreCase = true)
        val rank = if (at > 0) before.substring(0, at).trim().ifEmpty { null } else null
        return ChatLine(ChatLine.Type.CHAT, sent.name, rank, sent.content, false).also { matched[text] = it }
    }

    @Synchronized
    fun clear() {
        recent.clear()
        matched.clear()
    }
}
