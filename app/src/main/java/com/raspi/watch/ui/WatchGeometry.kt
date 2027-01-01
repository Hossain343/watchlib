package com.raspi.watch.ui

/**
 * Geometry of the round Galaxy Watch 6 Classic face (450×450 px, 2.0 density).
 *
 * A circle is a hostile container for text: the corners are simply not there. Instead of
 * guessing with padding we derive the text column from the circle itself — the width that
 * is available at the *narrowest* row the band touches — so no glyph can ever be clipped
 * by the bezel, at any font size.
 */
object WatchCircle {
    /** Chord half-width of a circle of [radius] at vertical distance [dy] from the centre. */
    fun halfWidthAt(dy: Float, radius: Float): Float {
        val d = dy.coerceIn(-radius, radius)
        val sq = radius * radius - d * d
        return if (sq <= 0f) 0f else kotlin.math.sqrt(sq)
    }

    /**
     * Horizontal inset needed at vertical distance [dy] from the centre to stay inside the
     * circle of [radius] (measured from the left edge).
     */
    fun insetAt(dy: Float, radius: Float): Float =
        (radius - halfWidthAt(dy, radius)).coerceAtLeast(0f)
}
