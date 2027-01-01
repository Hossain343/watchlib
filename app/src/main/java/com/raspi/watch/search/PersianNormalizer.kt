package com.raspi.watch.search

/**
 * Character folding for Persian/Arabic search.
 *
 * Two properties matter here:
 *
 *  1. **Offsets must stay meaningful.** Every transformation maps one original character
 *     either to one folded character or to `null` (dropped), never one-to-many. The search
 *     keeps a folded-index → original-index table, so a hit can always be turned back into
 *     an exact slice of the on-screen text.
 *  2. **Nothing a student cannot control on a watch keyboard may break a match.** ی/ي/ى,
 *     ک/ك, آ/ا, ة/ه, ؤ/و, ئ/ی, harakat, tatweel, zero-width joiners, Persian-vs-Arabic
 *     digits and whitespace are all folded away.
 *
 * Whitespace is dropped entirely, which makes «گوشه‌نشینی» (ZWNJ) and «گوشه نشینی» (space)
 * the same query — impossible to get wrong on a 1.4" keyboard.
 */
object PersianNormalizer {

    /** Folds one character; returns `null` when the character carries no search meaning. */
    fun map(ch: Char): Char? = when (ch) {
        // Arabic letter variants → Persian
        '\u064A', '\u0649', '\u06CC' -> '\u06CC'   // ي / ى / ی
        '\u0643' -> '\u06A9'                        // ك → ک
        '\u0629', '\u06C0' -> '\u0647'              // ة / ۀ → ه
        '\u0623', '\u0625', '\u0622', '\u0671' -> '\u0627' // أ إ آ ٱ → ا
        '\u0624' -> '\u0648'                        // ؤ → و
        '\u0626' -> '\u06CC'                        // ئ → ی

        // invisible or decorative characters
        '\u0640' -> null                            // tatweel
        '\u200B', '\u200C', '\u200D', '\u200E', '\u200F', '\u2060' -> null
        '\uFEFF' -> null

        // diacritics / vowel marks
        in '\u064B'..'\u065F', '\u0670', in '\u06D6'..'\u06ED' -> null

        // A newline is a hard barrier: a query can never match across two paragraphs.
        '\n', '\r' -> '\n'

        // Every other whitespace is simply invisible to search, so «گوشه نشینی» (space) and
        // «گوشه‌نشینی» (ZWNJ) are the same query.
        ' ', '\t', '\u00A0' -> null

        // Persian and Arabic digits → ASCII, so both keyboards find the same numbers
        in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
        in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')

        else -> ch
    }

    /** Folds a user query exactly the way the document was folded. */
    fun normalizeQuery(query: String): String {
        val out = StringBuilder(query.length)
        for (ch in query) {
            val mapped = map(ch) ?: continue
            out.append(mapped)
        }
        return out.toString()
    }
}
