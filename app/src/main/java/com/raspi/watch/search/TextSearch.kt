package com.raspi.watch.search

/**
 * One search hit inside the document.
 *
 * @param start inclusive character offset in the *original* text
 * @param end exclusive character offset in the *original* text
 * @param lineIndex index of the paragraph the hit belongs to
 * @param isLineStart true when the hit opens its paragraph (ranked first inside the line)
 */
data class SearchMatch(
    val start: Int,
    val end: Int,
    val lineIndex: Int,
    val isLineStart: Boolean,
)

/**
 * Persian-aware full-text search over the bundled study text.
 *
 * Ranking, exactly as requested:
 *  1. matches higher up in the text always come first (top-down priority),
 *  2. inside one line, a match at the beginning of the line wins over a middle match,
 *  3. the scan is left-to-right and non-overlapping, so results are deterministic.
 *
 * Matching ignores the differences a student cannot control on a tiny watch keyboard:
 * ی/ي/ى، ک/ك، آ/ا، ة/ه، ؤ/و، ئ/ی, harakat, tatweel, zero-width joiners and
 * Persian-vs-Arabic digits.
 */
object TextSearch {

    private class FoldedDocument(
        val source: String,
        val folded: CharArray,
        /** folded index → original offset */
        val originalIndex: IntArray,
    )

    @Volatile
    private var cache: FoldedDocument? = null

    private fun folded(text: String): FoldedDocument {
        val c = cache
        if (c != null && c.source === text) return c
        val out = StringBuilder(text.length)
        val map = IntArray(text.length)
        var n = 0
        var prevSpace = true
        for (i in text.indices) {
            val ch = PersianNormalizer.map(text[i]) ?: continue
            if (ch == ' ') {
                if (prevSpace) continue
                prevSpace = true
            } else {
                prevSpace = false
            }
            out.append(ch)
            map[n] = i
            n++
        }
        val doc = FoldedDocument(text, out.toString().toCharArray(), map.copyOf(n))
        cache = doc
        return doc
    }

    /**
     * All matches of [query] in [text] in reading order (top of the document first),
     * already re-ordered for in-line priority. Empty when the query is blank.
     */
    fun findMatches(text: String, query: String): List<SearchMatch> {
        val needle = PersianNormalizer.normalizeQuery(query)
        if (needle.isEmpty()) return emptyList()

        val doc = folded(text)
        val hay = doc.folded
        val need = needle.toCharArray()
        val lineStarts = paragraphStarts(text)

        val raw = ArrayList<SearchMatch>()
        var i = 0
        val last = hay.size - need.size
        while (i <= last) {
            var j = 0
            while (j < need.size && hay[i + j] == need[j]) j++
            if (j == need.size) {
                val start = doc.originalIndex[i]
                val end = doc.originalIndex[i + need.size - 1] + 1
                val line = lineIndexOf(lineStarts, start)
                val lineStart = lineStarts[line]
                raw += SearchMatch(
                    start = start,
                    end = end,
                    lineIndex = line,
                    isLineStart = text.substring(lineStart, start).isBlank(),
                )
                i += need.size
            } else {
                i++
            }
        }
        return prioritize(raw, lineStarts)
    }

    /**
     * Keeps the global top-down order between paragraphs but, inside a paragraph, moves a
     * match that opens the line ahead of the ones in the middle of it. That is the
     * «اولویت با کلمات بالاتر» rule applied at the finest useful granularity.
     */
    private fun prioritize(
        matches: List<SearchMatch>,
        lineStarts: IntArray,
    ): List<SearchMatch> {
        if (matches.size < 2) return matches
        val out = ArrayList<SearchMatch>(matches.size)
        var from = 0
        while (from < matches.size) {
            var to = from
            while (to < matches.size && matches[to].lineIndex == matches[from].lineIndex) to++
            val group = matches.subList(from, to)
            for (m in group) if (m.isLineStart) out += m
            for (m in group) if (!m.isLineStart) out += m
            from = to
        }
        return out
    }

    /** Offset of the first character of every paragraph (plus 0). */
    private fun paragraphStarts(text: String): IntArray {
        val starts = ArrayList<Int>(64)
        starts += 0
        var i = 0
        while (i < text.length) {
            if (text[i] == '\n') {
                // only start a new paragraph when the next line is not blank
                var j = i + 1
                while (j < text.length && (text[j] == '\n' || text[j] == ' ')) j++
                if (j < text.length) starts += j
                i = j
            } else {
                i++
            }
        }
        return starts.toIntArray()
    }

    private fun lineIndexOf(lineStarts: IntArray, offset: Int): Int {
        var lo = 0
        var hi = lineStarts.size - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (lineStarts[mid] <= offset) lo = mid else hi = mid - 1
        }
        return lo
    }
}
