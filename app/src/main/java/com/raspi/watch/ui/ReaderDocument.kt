package com.raspi.watch.ui

/**
 * Splits the document into paragraphs (blocks) while keeping absolute character offsets.
 *
 * Offsets point at the *visible* characters, i.e. trailing spaces are excluded but the
 * leading indentation of a line is kept in the document coordinates. That way a search
 * hit found inside a block always converts to the exact substring of [Block.text].
 */
data class Block(
    val index: Int,
    val start: Int,
    val end: Int,
    val text: String,
    val kind: Kind,
) {
    enum class Kind { Title, Heading, Item, Note }

    val isHeading: Boolean get() = kind == Kind.Title || kind == Kind.Heading
}

object BlockDocument {

    fun split(document: String): List<Block> {
        val blocks = ArrayList<Block>(64)
        val n = document.length
        var i = 0
        var index = 0
        while (i < n) {
            // skip the blank space that separates paragraphs
            while (i < n && (document[i] == '\n' || document[i] == ' ')) i++
            if (i >= n) break
            val start = i
            while (i < n && document[i] != '\n') i++
            var end = i
            while (end > start && document[end - 1] == ' ') end--
            val text = document.substring(start, end)
            blocks += Block(
                index = index,
                start = start,
                end = end,
                text = text,
                kind = classify(text),
            )
            index++
        }
        return blocks
    }

    private fun classify(text: String): Block.Kind = when {
        text.startsWith("🌈") -> Block.Kind.Title
        text.startsWith("درس ") -> Block.Kind.Heading
        text.contains(" درس ") && text.contains(':') -> Block.Kind.Heading
        text.startsWith(".") -> Block.Kind.Note
        else -> Block.Kind.Item
    }
}
