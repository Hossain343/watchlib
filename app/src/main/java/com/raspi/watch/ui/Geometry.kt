package com.raspi.watch.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection

/**
 * One visual line of the document, in document coordinates.
 *
 * Character offsets are absolute in the original text, so a search hit or a saved reading
 * position can always be mapped back onto the exact characters.
 */
data class LineAnchor(
    val blockIndex: Int,
    val lineInBlock: Int,
    val top: Float,
    val bottom: Float,
    val charStart: Int,
    val charEnd: Int,
) {
    val centerY: Float get() = (top + bottom) / 2f
    val height: Float get() = bottom - top
}

/** One measured paragraph: its layout plus its vertical span in the document. */
class BlockGeom(
    val block: Block,
    val layout: TextLayoutResult,
    val top: Float,
    val height: Float,
)

/**
 * The fully measured document — the single source of truth for scrolling, search jumps and
 * position persistence.
 *
 * Document Y starts at 0 for the first line. The window shows `documentY - scroll` inside
 * the band `bandTopPx … bandBottomPx`, so `scroll = 0` means "first line at the top of the
 * glass".
 */
class DocGeometry(
    val blocks: List<BlockGeom>,
    val lines: List<LineAnchor>,
    val totalHeightPx: Float,
    val bandTopPx: Float,
    val bandBottomPx: Float,
    val columnWidthPx: Float,
    val columnLeftPx: Float,
) {
    val bandHeightPx: Float get() = bandBottomPx - bandTopPx
    val maxScrollPx: Float get() = (totalHeightPx - bandHeightPx).coerceAtLeast(0f)
    val bandCenterPx: Float get() = (bandTopPx + bandBottomPx) / 2f

    /** Index into [lines] of the line that covers the given document Y. */
    fun lineIndexAt(docY: Float): Int {
        if (lines.isEmpty()) return 0
        var lo = 0
        var hi = lines.size - 1
        var ans = lines.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].bottom > docY) {
                ans = mid
                hi = mid - 1
            } else {
                lo = mid + 1
            }
        }
        return ans
    }

    /**
     * How far past the document edges the reader may scroll while searching.
     *
     * It has to be a full band, not half: centring the *first* line means pushing it down
     * by half a band from the top, which needs exactly that much travel above scroll 0 (and
     * symmetrically below the last line). The padding only exists while a query is active —
     * normal reading stays strictly inside the document.
     */
    val overscrollPx: Float get() = bandHeightPx

    /** Scroll offset that puts [lineIndex] exactly in the vertical middle of the band. */
    fun offsetToCenter(lineIndex: Int, allowOverscroll: Boolean = false): Float {
        val line = lines.getOrNull(lineIndex) ?: return 0f
        val raw = line.centerY - bandCenterPx
        return if (allowOverscroll) {
            raw.coerceIn(-overscrollPx, maxScrollPx + overscrollPx)
        } else {
            raw.coerceIn(0f, maxScrollPx)
        }
    }

    /** Scroll offset that centres the line holding the character at [charOffset]. */
    fun offsetForChar(charOffset: Int, allowOverscroll: Boolean = false): Float {
        val exact = lines.indexOfFirst { charOffset in it.charStart until it.charEnd }
        if (exact >= 0) return offsetToCenter(exact, allowOverscroll)
        val next = lines.indexOfFirst { it.charStart >= charOffset }
        return if (next >= 0) offsetToCenter(next, allowOverscroll) else maxScrollPx
    }

    fun findLine(blockIndex: Int, lineInBlock: Int): LineAnchor? =
        lines.firstOrNull { it.blockIndex == blockIndex && it.lineInBlock == lineInBlock }

    /**
     * Nearest line *top*: the snap target after a drag, so pages move line by line.
     *
     * @param min minimum allowed result (the padded overscroll edge while searching)
     * @param max maximum allowed result
     */
    fun snapTarget(scroll: Float, min: Float = 0f, max: Float = maxScrollPx): Float {
        if (lines.isEmpty()) return min.coerceAtMost(max)
        val docY = scroll + bandTopPx
        val nearest = lines.minByOrNull { kotlin.math.abs(it.top - docY) } ?: lines.first()
        return (nearest.top - bandTopPx).coerceIn(min, max)
    }

    /**
     * The persistent anchor: the topmost visible line plus the number of pixels of that
     * line that are already scrolled *above* the band.
     *
     * It is the exact inverse of [scrollForAnchor], so saving and restoring round-trips
     * without drift across sessions.
     */
    fun anchorAt(scroll: Float): Pair<LineAnchor?, Int> {
        if (lines.isEmpty()) return null to 0
        val docY = scroll + bandTopPx
        val line = lines[lineIndexAt(docY)]
        return line to (line.top - docY).toInt()
    }

    /** Inverse of [anchorAt]: the scroll offset that restores a saved anchor exactly. */
    fun scrollForAnchor(blockIndex: Int, lineInBlock: Int, pxIntoLine: Int): Float? {
        val line = findLine(blockIndex, lineInBlock) ?: return null
        return (line.top - bandTopPx - pxIntoLine).coerceIn(0f, maxScrollPx)
    }
}

/**
 * Measures every paragraph at [columnWidthPx] and flattens the result into line anchors.
 *
 * Both `minWidth` and `maxWidth` are pinned to the column, so `TextAlign.Right` resolves
 * against the column itself — right-alignment for Persian is then exact on every density,
 * instead of depending on how wide the text happens to be.
 */
fun buildGeometry(
    blocks: List<Block>,
    measurer: TextMeasurer,
    bodyStyle: TextStyle,
    headingStyle: TextStyle,
    columnWidthPx: Int,
    layoutDirection: LayoutDirection,
    headingGapPx: Float,
    blockGapPx: Float,
    bandTopPx: Float,
    bandBottomPx: Float,
    columnLeftPx: Float,
): DocGeometry {
    val constraints = Constraints(minWidth = columnWidthPx, maxWidth = columnWidthPx)
    val geoms = ArrayList<BlockGeom>(blocks.size)
    val anchors = ArrayList<LineAnchor>(512)

    var y = 0f

    for (block in blocks) {
        val style = if (block.isHeading) headingStyle else bodyStyle
        if (geoms.isNotEmpty()) {
            y += if (block.isHeading) headingGapPx else blockGapPx
        }

        val layout = measurer.measure(
            text = AnnotatedString(block.text),
            style = style,
            softWrap = true,
            maxLines = Int.MAX_VALUE,
            constraints = constraints,
            layoutDirection = layoutDirection,
        )

        val top = y
        val height = layout.size.height.toFloat()

        for (i in 0 until layout.lineCount) {
            val start = layout.getLineStart(i)
            val end = layout.getLineEnd(i, visibleEnd = true)
            if (end <= start) continue
            anchors += LineAnchor(
                blockIndex = block.index,
                lineInBlock = i,
                top = top + layout.getLineTop(i),
                bottom = top + layout.getLineBottom(i),
                charStart = block.start + start,
                charEnd = block.start + end,
            )
        }

        geoms += BlockGeom(block = block, layout = layout, top = top, height = height)
        y = top + height
    }

    return DocGeometry(
        blocks = geoms,
        lines = anchors,
        totalHeightPx = y,
        bandTopPx = bandTopPx,
        bandBottomPx = bandBottomPx,
        columnWidthPx = columnWidthPx.toFloat(),
        columnLeftPx = columnLeftPx,
    )
}
