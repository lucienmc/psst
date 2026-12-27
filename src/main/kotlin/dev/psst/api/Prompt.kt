package dev.psst.api

/**
 * Something waiting for an answer from you (a teleport request, an invite), shown as a banner with buttons at the
 * top of the open chat and in the widget while it is closed. [title] what it is, [text] who and what, [color] the
 * banner's stripe (ARGB), [face] a player's face to show, [ms] how long it stands from now (0: until answered or
 * dismissed). [PsstApi.prompt] shows one.
 */
class Prompt(
    val title: String,
    val text: String,
    val color: Int,
    val actions: List<PromptAction>,
    val face: String? = null,
    val ms: Long = 0,
) {
    val at = System.currentTimeMillis()

    /** What is left of its time, from 1 to 0; 1 when it has none. */
    fun left(): Float = if (ms <= 0) 1f else (1f - (System.currentTimeMillis() - at).toFloat() / ms).coerceIn(0f, 1f)

    fun expired(): Boolean = ms > 0 && System.currentTimeMillis() - at >= ms
}

/** One button of a [Prompt]: [run] answers, and the prompt goes unless [keep]. */
class PromptAction(val label: String, val primary: Boolean = false, val keep: Boolean = false, val run: () -> Unit)
