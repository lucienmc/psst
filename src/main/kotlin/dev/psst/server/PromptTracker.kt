package dev.psst.server

/**
 * One [ServerPreset.PromptRule] read line by line: what a server asks, over several lines, and waits on. Told the
 * time, so it is tested without the game.
 */
class PromptTracker(private val rule: ServerPreset.PromptRule) {
    /** What a line of the request's is. */
    sealed interface Line {
        /** Its first: [name] who asks, "" for no one, [text] what, [ms] how long it stands. */
        class Asked(val name: String, val text: String, val ms: Long) : Line

        /** One saying how long it stands, from when it was asked. */
        class Timed(val ms: Long) : Line

        /** One of the lines that come with it. */
        object Follow : Line

        /** The server's word that it is over. */
        object Done : Line
    }

    private val asks = rule.asks.mapNotNull { ask -> compile(ask.pattern)?.let { it to ask.text } }
    private val follow = rule.follow.mapNotNull(::compile)
    private val timeout = compile(rule.timeout)
    private val done = rule.done.mapNotNull(::compile)
    private var askedAt = 0L

    /** What the line, formatting stripped, is to the request; null when nothing. */
    fun read(text: String, now: Long): Line? {
        for ((pattern, say) in asks) {
            val m = pattern.find(text) ?: continue
            val name = group(m, "name").orEmpty()
            askedAt = now
            return Line.Asked(name, say.replace("{name}", name), rule.seconds * 1_000L)
        }
        if (done.any { it.containsMatchIn(text) }) return Line.Done
        // the rest come right after the first, and are anyone's lines at any other time
        if (now - askedAt > FOLLOW_MS) return null
        timeout?.find(text)?.let { m -> group(m, "seconds")?.toLongOrNull()?.let { return Line.Timed(it * 1_000) } }
        return if (follow.any { it.containsMatchIn(text) }) Line.Follow else null
    }

    private fun compile(pattern: String?): Regex? = pattern?.takeIf { it.isNotBlank() }?.let { runCatching { Regex(it) }.getOrNull() }

    private fun group(m: MatchResult, name: String): String? = runCatching { (m.groups as MatchNamedGroupCollection)[name]?.value }.getOrNull()

    private companion object {
        const val FOLLOW_MS = 2_000L
    }
}
