package dev.psst.script

/** Calls waiting for their time, told what time it is. */
internal class Timers<T> {
    private class Timer<T>(var at: Long, val every: Long, val value: T)

    private val timers = ArrayList<Timer<T>>()

    val size get() = timers.size

    /** [value] due [ms] from [now], and every [ms] after with [repeat]; what it returns takes it away. */
    fun add(now: Long, ms: Long, repeat: Boolean, value: T): () -> Unit {
        val wait = ms.coerceAtLeast(MIN_MS)
        val timer = Timer(now + wait, if (repeat) wait else 0, value)
        timers += timer
        return { timers.remove(timer) }
    }

    /** Those due at [now]: a repeated one waits again from now, however late it is. */
    fun due(now: Long): List<T> {
        val due = timers.filter { it.at <= now }
        for (t in due) if (t.every > 0) t.at = now + t.every else timers.remove(t)
        return due.map { it.value }
    }

    fun removeIf(which: (T) -> Boolean) {
        timers.removeIf { which(it.value) }
    }

    fun clear() = timers.clear()

    companion object {
        /** The shortest wait, so a script can't run every tick. */
        const val MIN_MS = 250L
    }
}
