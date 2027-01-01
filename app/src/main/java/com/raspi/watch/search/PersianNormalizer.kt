package com.raspi.watch.search

/**
 * Character folding for Persian/Arabic search.
 *
 * Absolute offsets inside a block must stay meaningful so that highlights land on the
 * exact characters the user typed, therefore every transformation here maps a single
 * original character either to one folded character or to `null` (dropped).
 */
object PersianNormalizer {

    /** Folds one character; returns `null` when the character should be ignored. */
    fun map(ch: Char): Char? = when (ch) {
        // Arabic letter variants → Persian
        '\u064A', '\u0649', '\u06CC' -> '\u06CC'   // ي / ى / ی
        '\u0643' -> '\u06A9'                        // ك → ک
        '\u0629', '\u06C0' -> '\u0647'              // ة / ۀ → ه
        '\u0623', '\u0625', '\u0622', '\u0671', '\u0672', '\u0673' -> '\u0627' // أ إ آ ٱ → ا
        '\u0624' -> '\u0648'                        // ؤ → و
        '\u0626' -> '\u06CC'                        // ئ → ی

        // letters that carry no search meaning
        '\u0640' -> null                            // tatweel
        '\u200B', '\u200C', '\u200D', '\u200E', '\u200F', '\u2060' -> null // zero-width & bidi marks
        '\uFEFF' -> null

        // diacritics / vowel marks
        in '\u064B'..'\u065F', '\u0670', in '\u06D6'..'\u06ED' -> null

        // Persian digits → ASCII so both keyboards match
        in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
        in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')

        // whitespace is folded to a single space by the caller
        ' ', '\t', '\n', '\r', '\u00A0' -> ' '

        else -> ch
    }

    /** Normalises a user query the same way the document is normalised. */
    fun normalizeQuery(query: String): String {
        val out = StringBuilder(query.length)
        var prevSpace = true
        for (ch in query) {
            val mapped = map(ch) ?: continue
            if (mapped == ' ') {
                if (prevSpace) continue
                prevSpace = true
                out.append(' ')
            } else {
                prevSpace = false
                out.append(mapped)
            }
        }
        return out.toString().trim()
    }
}
