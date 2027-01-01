package com.raspi.watch.data

import kotlinx.serialization.Serializable

/**
 * Everything the user is allowed to tune. Stored on-device only (no account, no network),
 * so the reader behaves identically in airplane mode or with no Wi-Fi.
 */
@Serializable
data class AppSettings(
    /** Body text size in sp (14…30). 18 sp gives ~6 lines and ~18 characters per line. */
    val fontSizeSp: Float = 18f,
    /** Extra line spacing: 1.0 is tight, 1.6 is airy — critical for glanceability. */
    val lineHeightScale: Float = 1.34f,
    /** 0 = pure black, 1 = deep charcoal, 2 = soft graphite. */
    val backgroundLevel: Int = 0,
    /** Warm paper tint instead of neutral white. */
    val warmTint: Boolean = false,
    /** Reader brightness 0.45…1.0 for dark-room reading. */
    val brightness: Float = 1f,
    /** 0 regular, 1 medium, 2 semibold, 3 bold. */
    val fontWeight: Int = 1,
    /** Colour the lesson headings with the mint accent. */
    val accentHeadings: Boolean = true,
    /** Match highlight strength: 0 soft, 1 medium, 2 strong. */
    val highlightStrength: Int = 1,
    /** Thin vertical progress track on the right edge. */
    val showProgressTrack: Boolean = true,
    /** Multiplier applied to the rotating bezel / crown (1…4). */
    val scrollStep: Int = 1,
    /** Hide the search bar while scrolling down. */
    val autoHideSearchBar: Boolean = true,
    /** Gesture sensitivity: 1 calm … 3 eager. */
    val scrollSensitivity: Int = 2,
    /** Keep the display awake while reading. */
    val keepScreenOn: Boolean = true,
    /** Haptic clicks on jumps and setting changes. */
    val haptics: Boolean = true,
    /** Thin clock + battery strip at the top. */
    val showStatusBar: Boolean = true,
    /** Liquid-glass material for the search bar. */
    val glassSearchBar: Boolean = true,
    /** Tiny «ذخیره شد» banner when the position is saved. */
    val showSavedToast: Boolean = true,
    /** Double-tap the page to jump back to the top. */
    val doubleTapJumpsToTop: Boolean = true,
    /** Right-to-left layout. */
    val rightToLeft: Boolean = true,
    /** Start from the top next time (off by default: we always resume). */
    val resetScrollOnClose: Boolean = false,
) {
    fun clamp(): AppSettings = copy(
        fontSizeSp = fontSizeSp.coerceIn(MIN_FONT, MAX_FONT),
        lineHeightScale = lineHeightScale.coerceIn(1.05f, 1.85f),
        backgroundLevel = backgroundLevel.coerceIn(0, 2),
        brightness = brightness.coerceIn(0.45f, 1f),
        fontWeight = fontWeight.coerceIn(0, 3),
        highlightStrength = highlightStrength.coerceIn(0, 2),
        scrollStep = scrollStep.coerceIn(1, 4),
        scrollSensitivity = scrollSensitivity.coerceIn(1, 3),
    )

    companion object {
        const val MIN_FONT = 14f
        const val MAX_FONT = 30f
    }
}

/** The exact spot the reader stopped at. */
@Serializable
data class ReadingPosition(
    /** Character offset of the first visible block inside the document. */
    val blockIndex: Int = 0,
    /** Which line of that block is at the top of the viewport. */
    val lineInBlock: Int = 0,
    /** Pixel offset inside that line, so restoration is visually exact. */
    val lineOffsetPx: Int = 0,
    /** Wall-clock time of the save, used by the «ادامه» banner. */
    val savedAtMillis: Long = 0L,
)

/** Loads the bundled study text from `assets/`. No network, ever. */
object DocumentSource {
    const val ASSET_NAME = "book.txt"

    fun load(context: android.content.Context): String =
        context.assets.open(ASSET_NAME)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
            .replace("\r\n", "\n")
            .replace('\r', '\n')
}
