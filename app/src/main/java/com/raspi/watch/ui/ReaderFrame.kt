package com.raspi.watch.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raspi.watch.data.AppSettings
import com.raspi.watch.ui.theme.RaspiColors
import com.raspi.watch.ui.theme.Vazirmatn

/**
 * Fixed geometry of the reading surface on a round 450×450 watch face.
 *
 * | region                      | vertical fraction |
 * |-----------------------------|-------------------|
 * | status strip                | 0.000 … 0.150     |
 * | reading band (the glass)    | 0.150 … 0.845     |
 * | search bar + match controls | 0.845 … 1.000     |
 */
class ReaderFrame(density: Density, val screenPx: Float) {
    val radius: Float = screenPx / 2f
    val bandTop: Float = screenPx * 0.150f
    val bandBottom: Float = screenPx * 0.845f
    val bandHeight: Float = (bandBottom - bandTop).coerceAtLeast(1f)

    /**
     * Text column width.
     *
     * The circle gives up width at the ends of the band, and the top/bottom of the band are
     * faded into the bezel anyway. So the column is derived from the narrowest chord inside
     * the *readable* part of the band (i.e. the band minus its own fade), which buys about
     * 40 px of extra line length — roughly 17–18 Persian characters at the default size,
     * three to four short words per line. That is the widest a round 450 px face can carry
     * without a glyph ever touching the bezel.
     */
    val columnWidth: Float = run {
        val fade = bandHeight * 0.05f
        val worstDy = maxOf(
            kotlin.math.abs((bandTop + fade) - radius),
            kotlin.math.abs((bandBottom - fade) - radius),
        )
        val chordHalf = WatchCircle.halfWidthAt(worstDy, radius)
        val usableHalf = chordHalf - with(density) { 7.dp.toPx() }
        (usableHalf * 2f).coerceIn(screenPx * 0.34f, screenPx * 0.74f)
    }

    val columnLeft: Float = (screenPx - columnWidth) / 2f

    /** Top of the glass search bar. */
    val barTop: Float = screenPx * 0.860f
    val barHeight: Float = screenPx * 0.110f
}

/** Turns the typography settings into a Compose [TextStyle]. */
fun readingStyle(settings: AppSettings, color: Color = RaspiColors.ink(settings.warmTint)): TextStyle =
    TextStyle(
        fontFamily = Vazirmatn,
        fontWeight = when (settings.fontWeight) {
            0 -> FontWeight.Normal
            1 -> FontWeight.Medium
            2 -> FontWeight.SemiBold
            else -> FontWeight.Bold
        },
        fontSize = settings.fontSizeSp.sp,
        lineHeight = (settings.fontSizeSp * settings.lineHeightScale).sp,
        letterSpacing = 0.2.sp,
        color = color,
        textAlign = if (settings.rightToLeft) TextAlign.Right else TextAlign.Left,
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None,
        ),
    )
