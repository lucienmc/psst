package dev.psst.chat

/**
 * The symbols that can be put in a message, by name. All are single characters of the Basic Multilingual Plane, which
 * Minecraft's font draws on every version and chat lets through; the color emoji beyond it are not.
 */
object Emoji {
    /** A symbol and what it is found by, its own name first. */
    class Symbol(val char: String, val names: List<String>) {
        val name get() = names.first()
    }

    /** A `:name` being typed: where its colon is, and what follows it. */
    data class Token(val start: Int, val query: String)

    /** In the picker's order: a symbol, then its names. */
    val all: List<Symbol> = """
        ☺ smile happy; ☻ smile_filled; ☹ frown sad; ❤ heart love; ♥ hearts; ♡ heart_outline; ❣ heart_exclamation
        ★ star; ☆ star_outline; ✦ sparkle; ✧ sparkle_outline; ✨ sparkles; ✪ star_circle; ✯ star_pinwheel
        ✔ check yes; ✓ tick; ✖ cross no x; ✘ ballot_x; ⚠ warning; ☢ radioactive; ☣ biohazard; ⚡ lightning zap
        ☠ skull dead; ☮ peace; ☯ yin_yang; ♻ recycle; ⚙ gear settings; ⚛ atom; ⚖ scales; ⌛ hourglass wait; ⌚ watch time
        ⚔ swords fight pvp; ⛏ pickaxe mine; ⚒ hammers; ⚓ anchor; ⚑ flag; ✂ scissors; ✎ pencil; ✉ envelope mail; ☎ phone
        ♔ king_outline; ♚ king crown; ♕ queen_outline; ♛ queen; ♜ rook tower; ♞ knight horse; ♟ pawn
        ☀ sun; ☾ moon; ☄ comet; ☁ cloud; ☂ umbrella; ☔ rain; ❄ snowflake; ☃ snowman; ✿ flower; ❀ blossom; ♨ hot_springs
        ☕ coffee tea; ♪ note; ♫ music notes; ♬ beamed_notes
        ☝ point_up; ☞ point_right; ☜ point_left; ✌ victory peace_sign; ✋ raised_hand stop; ✊ fist; ✍ writing
        → arrow_right; ← arrow_left; ↑ arrow_up; ↓ arrow_down; ↔ arrow_both; ⇒ implies; ⇐ implied_by; ➜ arrow; ➤ arrowhead
        • bullet; ● circle; ○ circle_outline; ■ square; □ square_outline; ▲ triangle; ▼ triangle_down; ◆ diamond; ◇ diamond_outline; ◈ gem
        ⚀ dice_1; ⚁ dice_2; ⚂ dice_3; ⚃ dice_4; ⚄ dice_5; ⚅ dice_6; ♠ spades; ♣ clubs; ♦ diamonds
        ∞ infinity; ° degree; ± plus_minus; × times; ÷ divide; ≈ approx; ≠ not_equal; ≤ less_equal; ≥ greater_equal
        √ sqrt root; π pi; ½ half; ¼ quarter; € euro; £ pound; ¥ yen; ¢ cent; © copyright; ® registered; ™ trademark
        ♂ male; ♀ female
    """.trim().split(';', '\n').map { entry ->
        val parts = entry.trim().split(' ')
        Symbol(parts.first(), parts.drop(1))
    }

    private val byName: Map<String, Symbol> = all.flatMap { s -> s.names.map { it to s } }.toMap()

    private fun named(c: Char) = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '_'

    /**
     * The colon that opens the name ending at [end] of [text], or null: it must start a word, so that times, links
     * and `minecraft:stone` are left alone.
     */
    private fun colonBefore(text: String, end: Int): Int? {
        var i = end
        while (i > 0 && named(text[i - 1])) i--
        val colon = i - 1
        if (colon < 0 || text[colon] != ':') return null
        // a symbol just before counts as a word's end: two in a row
        if (colon > 0 && !text[colon - 1].isWhitespace() && all.none { it.char[0] == text[colon - 1] }) return null
        return colon
    }

    /** The `:name` the cursor is at the end of, once two characters of it are typed: one would take `:D` and `:p`. */
    fun token(text: String, cursor: Int): Token? {
        if (cursor !in 0..text.length) return null
        val colon = colonBefore(text, cursor) ?: return null
        val query = text.substring(colon + 1, cursor)
        return if (query.length < 2) null else Token(colon, query)
    }

    /** A `:name:` just closed before the cursor: where it starts and the symbol that takes its place. */
    fun closed(text: String, cursor: Int): Pair<Int, Symbol>? {
        if (cursor !in 1..text.length || text[cursor - 1] != ':') return null
        val colon = colonBefore(text, cursor - 1) ?: return null
        val symbol = byName[text.substring(colon + 1, cursor - 1).lowercase()] ?: return null
        return colon to symbol
    }

    /**
     * The symbols [query] finds, best first: a name that is it, one that starts with it, one with a word that does,
     * and for three characters or more one that only holds it. All of them for an empty query.
     */
    fun matches(query: String): List<Symbol> {
        val q = query.lowercase()
        if (q.isEmpty()) return all

        fun rank(name: String): Int? = when {
            name == q -> 0
            name.startsWith(q) -> 1
            name.split('_').any { it.startsWith(q) } -> 2
            q.length >= 3 && q in name -> 3
            else -> null
        }
        return all.mapNotNull { s -> s.names.mapNotNull(::rank).minOrNull()?.let { s to it } }.sortedBy { it.second }.map { it.first }
    }
}
