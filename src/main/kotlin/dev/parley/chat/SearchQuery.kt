package dev.parley.chat

/**
 * What is typed in the message search: text to find, and who wrote it (`from:name`). Several names find any of
 * theirs.
 */
class SearchQuery private constructor(private val authors: List<Author>, private val text: String) {
    /** A name asked for: [whole] once a space follows it, else still being typed and found by its start. */
    private class Author(val name: String, val whole: Boolean)

    /** Someone who can be completed: their [username], and the other [names] they go by (your nick, the server's). */
    data class Person(val username: String, val names: List<String>)

    /** [names] what the sender goes by, their username among them; empty for the server's lines. */
    fun matches(message: String, names: () -> List<String>): Boolean {
        if (text.isNotEmpty() && !message.contains(text, ignoreCase = true)) return false
        if (authors.isEmpty()) return true
        val known = names()
        return authors.any { a ->
            known.any { if (a.whole) it.equals(a.name, ignoreCase = true) else it.startsWith(a.name, ignoreCase = true) }
        }
    }

    companion object {
        private const val FROM = "from:"
        private val TOKEN = Regex("""(?<!\S)from:(\S*)""", RegexOption.IGNORE_CASE)

        fun parse(query: String): SearchQuery {
            val authors = TOKEN.findAll(query)
                .filter { it.groupValues[1].isNotEmpty() }
                .map { Author(it.groupValues[1], it.range.last + 1 < query.length) }
                .toList()
            return SearchQuery(authors, TOKEN.replace(query, " ").trim().replace(Regex(" {2,}"), " "))
        }

        /** Where the last `from:` starts, the one completed; -1 for none. */
        private fun last(query: String): Int = TOKEN.findAll(query).lastOrNull()?.range?.first ?: -1

        /**
         * Who the last `from:` may mean, best first: a name starting as typed, then holding it; in [people]'s order
         * among equals. A nick may hold spaces, so all that follows counts. None once a username is typed out.
         */
        fun suggest(query: String, people: List<Person>, limit: Int): List<Person> {
            val at = last(query)
            if (at < 0) return emptyList()
            val typed = query.substring(at + FROM.length)
            if (typed.endsWith(' ') && people.any { it.username.equals(typed.trim(), ignoreCase = true) }) return emptyList()
            return people.mapNotNull { p ->
                val names = p.names + p.username
                when {
                    names.any { it.startsWith(typed, ignoreCase = true) } -> p to 0
                    names.any { it.contains(typed, ignoreCase = true) } -> p to 1
                    else -> null
                }
            }.sortedBy { it.second }.take(limit).map { it.first }
        }

        /** [query] with its last `from:` naming [username], ready for what comes next. */
        fun complete(query: String, username: String): String {
            val at = last(query)
            return if (at < 0) query else query.substring(0, at) + FROM + username + " "
        }
    }
}
