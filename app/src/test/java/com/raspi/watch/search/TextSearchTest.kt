package com.raspi.watch.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The search contract, in tests: top-down priority, offsets that survive Persian
 * normalisation, and tolerance for the letter variants a student cannot control on a tiny
 * watch keyboard.
 */
class TextSearchTest {

    private val sample = buildString {
        appendLine("درس اول: نیکی")
        appendLine()
        appendLine("1. شعر «نیکی» از کدام شاعر است؟ پاسخ: سعدی شیرازی")
        appendLine()
        appendLine("2. نیکی چیست؟ پاسخ: نیکی کردن به دیگران")
        appendLine()
        appendLine("3. آرایه تشبیه چیست؟")
    }

    @Test
    fun blankQueryFindsNothing() {
        assertTrue(TextSearch.findMatches(sample, "").isEmpty())
        assertTrue(TextSearch.findMatches(sample, "   ").isEmpty())
    }

    @Test
    fun searchFindsTheFirstOccurrenceAtTheTopOfTheText() {
        val hits = TextSearch.findMatches(sample, "پاسخ")
        assertTrue(hits.isNotEmpty())
        assertEquals(sample.indexOf("پاسخ"), hits.first().start)
    }

    @Test
    fun matchesAreOrderedTopDown() {
        val hits = TextSearch.findMatches(sample, "نیکی")
        assertTrue(hits.size >= 3)
        assertEquals(hits.sortedBy { it.start }.map { it.start }, hits.map { it.start })
    }

    @Test
    fun firstMatchIsTheTopMostOne() {
        val hits = TextSearch.findMatches(sample, "نیکی")
        val top = hits.first()
        assertEquals(sample.indexOf("نیکی"), top.start)
        assertEquals("نیکی", sample.substring(top.start, top.end))
    }

    @Test
    fun offsetsSliceTheOriginalText() {
        val hits = TextSearch.findMatches(sample, "نیکی")
        assertTrue(hits.isNotEmpty())
        for (h in hits) {
            assertEquals("نیکی", sample.substring(h.start, h.end))
        }
    }

    @Test
    fun arabicKafMatchesPersianKaf() {
        // «كتاب» with an Arabic kaf must find «کتاب» written with a Persian kaf
        assertEquals(1, TextSearch.findMatches("کتاب بوستان", "كتاب").size)
    }

    @Test
    fun arabicYehMatchesPersianYeh() {
        assertEquals(1, TextSearch.findMatches("سعدی شیرازی", "سعدي").size)
    }

    @Test
    fun persianDigitsMatchAsciiDigits() {
        val text = "40. ضمیر چیست؟"
        assertEquals(1, TextSearch.findMatches(text, "40").size)
        assertEquals(1, TextSearch.findMatches(text, "۴۰").size)
    }

    @Test
    fun harakatInTheTextAreIgnored() {
        // «تضمّن» carries a shadda; a query without it must still match
        assertEquals(1, TextSearch.findMatches("تضمّن و تناسب", "تضمن").size)
    }

    @Test
    fun lineStartMatchesWinInsideTheSameParagraph() {
        val text = "نیکی در خانه؛ نیکی در شهر"
        val hits = TextSearch.findMatches(text, "نیکی")
        assertEquals(2, hits.size)
        assertTrue(hits.first().isLineStart)
        assertFalse(hits.last().isLineStart)
    }

    @Test
    fun zwnjAndSpaceAreEquivalent() {
        val text = "انسان نباید تنبلی و گوشه‌نشینی را پیشه کند"
        assertEquals(1, TextSearch.findMatches(text, "گوشه‌نشینی").size)
        assertEquals(1, TextSearch.findMatches(text, "گوشه نشینی").size)
    }

    @Test
    fun multiWordQueryCrossesWords() {
        val text = "انسان نباید تنبلی و گوشه‌نشینی را پیشه کند"
        assertEquals(1, TextSearch.findMatches(text, "تنبلی و گوشه نشینی").size)
    }
}
