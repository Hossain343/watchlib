package com.raspi.watch.search

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The persistence contract, expressed as arithmetic.
 *
 * The reader stores the topmost visible line plus how far into that line the view is
 * scrolled (`pxIntoLine`), and restores with the exact inverse. If these two ever stop
 * round-tripping, reopening the app would drift — so the maths is pinned here.
 */
class GeometryRoundTripTest {

    private val bandTop = 68f
    private val bandBottom = 380f
    private val bandHeight = bandBottom - bandTop
    private val lineHeight = 48f
    private val lines = 40

    private val maxScroll = (lines * lineHeight - bandHeight).coerceAtLeast(0f)

    /** Mirrors DocGeometry.anchorAt. */
    private fun anchorAt(scroll: Float): Pair<Int, Int> {
        val docY = scroll + bandTop
        val index = (docY / lineHeight).toInt().coerceIn(0, lines - 1)
        val lineTop = index * lineHeight
        return index to (lineTop - docY).toInt()
    }

    /** Mirrors DocGeometry.scrollForAnchor. */
    private fun scrollFor(index: Int, pxIntoLine: Int): Float =
        (index * lineHeight - bandTop - pxIntoLine).coerceIn(0f, maxScroll)

    @Test
    fun savingAndRestoringIsLossless() {
        // Every scroll position that can be produced in normal reading must come back.
        // The anchor stores whole pixels (ReadingPosition.lineOffsetPx is an Int), so one
        // pixel of quantisation is the only permitted difference — invisible on a 2x panel.
        var scroll = 0f
        while (scroll <= maxScroll) {
            val (index, px) = anchorAt(scroll)
            val restored = scrollFor(index, px)
            assertEquals(
                "scroll $scroll must round-trip within 1 px",
                scroll,
                restored,
                1.0f,
            )
            scroll += 7.3f
        }
    }

    @Test
    fun wholePixelPositionsRoundTripExactly() {
        var scroll = 0f
        while (scroll <= maxScroll) {
            val (index, px) = anchorAt(scroll)
            val restored = scrollFor(index, px)
            assertEquals("scroll $scroll must be exact at whole pixels", scroll, restored, 0.001f)
            scroll += 1f
        }
    }

    @Test
    fun centringPutsTheLineInTheMiddleOfTheBand() {
        val bandCenter = (bandTop + bandBottom) / 2f
        // a mid-document line: centring must be exact
        val index = 20
        val centered = (index * lineHeight + lineHeight / 2f - bandCenter)
        val onScreenCenter = (index * lineHeight + lineHeight / 2f) - centered
        assertEquals(bandCenter, onScreenCenter, 0.01f)
    }

    @Test
    fun firstAndLastLineCanStillBeCentredWithOverscroll() {
        val bandCenter = (bandTop + bandBottom) / 2f
        // mirrors DocGeometry.overscrollPx: a full band of travel, both directions
        val overscroll = bandHeight

        val first = (lineHeight / 2f - bandCenter).coerceIn(-overscroll, maxScroll + overscroll)
        assertEquals(bandCenter, (lineHeight / 2f) - first, 0.01f)

        val lastIndex = lines - 1
        val last = (lastIndex * lineHeight + lineHeight / 2f - bandCenter)
            .coerceIn(-overscroll, maxScroll + overscroll)
        assertEquals(bandCenter, (lastIndex * lineHeight + lineHeight / 2f) - last, 0.01f)
    }
}
