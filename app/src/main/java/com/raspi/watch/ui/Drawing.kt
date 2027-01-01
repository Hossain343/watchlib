package com.raspi.watch.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.raspi.watch.data.AppSettings
import com.raspi.watch.search.SearchMatch
import com.raspi.watch.ui.theme.RaspiColors

/**
 * Search-highlight alphas. Deliberately pale: on a watch the eye reads shape and rhythm
 * first, and a saturated block of colour fights the text instead of guiding the glance.
 * The focused hit is a touch stronger and gets a rounded marker stroke behind it, so
 * «where am I?» is answered without looking directly at the screen.
 */
private fun softAlpha(settings: AppSettings): Float = when (settings.highlightStrength) {
    0 -> 0.11f
    1 -> 0.19f
    else -> 0.28f
}

private fun strongAlpha(settings: AppSettings): Float = when (settings.highlightStrength) {
    0 -> 0.28f
    1 -> 0.42f
    else -> 0.56f
}

/**
 * Rebuilds a whole paragraph with every hit painted in.
 *
 * @param blockText the paragraph exactly as it appears in the document
 * @param blockStart absolute character offset of the paragraph's first character
 */
fun paragraphWithHits(
    blockText: String,
    blockStart: Int,
    hits: List<SearchMatch>,
    focused: SearchMatch?,
    settings: AppSettings,
): AnnotatedString {
    if (hits.isEmpty()) return AnnotatedString(blockText)

    val soft = softAlpha(settings)
    val strong = strongAlpha(settings)

    return buildAnnotatedString {
        var cursor = 0
        for (m in hits.sortedBy { it.start }) {
            val from = (m.start - blockStart).coerceIn(0, blockText.length)
            val to = (m.end - blockStart).coerceIn(from, blockText.length)
            if (to <= from) continue
            if (from > cursor) append(blockText.substring(cursor, from))
            val isFocused = focused != null && focused.start == m.start
            withStyle(
                SpanStyle(
                    background = if (isFocused) {
                        RaspiColors.FocusedHighlight.copy(alpha = strong)
                    } else {
                        RaspiColors.Highlight.copy(alpha = soft)
                    },
                    color = if (isFocused) Color(0xFF06211C) else Color.Unspecified,
                    fontWeight = if (isFocused) FontWeight.Bold else null,
                )
            ) {
                append(blockText.substring(from, to))
            }
            cursor = to
        }
        if (cursor < blockText.length) append(blockText.substring(cursor))
    }
}

/** The soft rounded marker stroke drawn behind the focused match. */
fun DrawScope.drawMatchWash(rect: Rect, color: Color) {
    val radius = CornerRadius(rect.height * 0.34f, rect.height * 0.34f)
    drawRoundRect(
        color = color,
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = radius,
    )
}

/**
 * Reading progress as an arc that hugs the right side of the round bezel.
 *
 * A straight vertical rail is impossible on a circle — it would either cross the text or
 * leave the glass. An arc follows the shape of the screen instead, and reads as a natural
 * "how far into the text am I" indicator at a glance.
 */
fun DrawScope.drawProgressArc(
    progress: Float,
    color: Color,
    inset: Float = 0f,
    startAngle: Float = -52f,
    sweep: Float = 104f,
) {
    val stroke = 3.2f
    val arcSize = Size(
        size.width - (inset + stroke) * 2f,
        size.height - (inset + stroke) * 2f,
    )
    val topLeft = Offset(inset + stroke, inset + stroke)
    drawArc(
        color = color.copy(alpha = 0.16f),
        startAngle = startAngle,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
    val filled = (sweep * progress.coerceIn(0f, 1f)).coerceAtLeast(2f)
    drawArc(
        color = color.copy(alpha = 0.85f),
        startAngle = startAngle,
        sweepAngle = filled,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
}

/** Soft edge fade so a line entering the glass never looks chopped off. */
fun DrawScope.drawBandFade(background: Color, top: Boolean, y: Float, height: Float) {
    if (height <= 0f) return
    drawRect(
        brush = Brush.verticalGradient(
            colors = if (top) {
                listOf(background, background.copy(alpha = 0f))
            } else {
                listOf(background.copy(alpha = 0f), background)
            },
            startY = y,
            endY = y + height,
        ),
        topLeft = Offset(0f, y),
        size = Size(size.width, height),
    )
}
