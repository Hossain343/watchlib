package com.raspi.watch.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.raspi.watch.R

/** The four bundled Vazirmatn weights (SIL OFL) — identical in every offline install. */
val Vazirmatn: FontFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

object RaspiColors {
    val Ink = Color(0xFFFFF6E7)
    val InkSoft = Color(0xFFDCD2C2)
    val InkDim = Color(0xFF9A8F7E)
    val Mint = Color(0xFF92ECD1)
    val Amber = Color(0xFFFFC785)
    val Highlight = Color(0xFFFFC785)
    val FocusedHighlight = Color(0xFF92ECD1)

    /** Background per settings level: true black protects the AMOLED panel. */
    fun background(level: Int): Color = when (level) {
        0 -> Color(0xFF000000)
        1 -> Color(0xFF0B0D10)
        else -> Color(0xFF14171D)
    }

    /** Paper ink: warm cream or neutral white. */
    fun ink(warm: Boolean): Color = if (warm) Color(0xFFFFF0D8) else Color(0xFFFFFAF2)
}

/** ASCII digits → Persian digits, for a Persian-first interface. */
fun String.toPersianDigits(): String = buildString(length) {
    for (c in this@toPersianDigits) append(if (c in '0'..'9') '۰' + (c - '0') else c)
}

fun Int.toPersianDigits(): String = toString().toPersianDigits()
