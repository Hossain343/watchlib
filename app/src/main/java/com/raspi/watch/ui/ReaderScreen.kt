package com.raspi.watch.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.raspi.watch.data.AppSettings
import com.raspi.watch.data.ReadingPosition
import com.raspi.watch.search.SearchMatch
import com.raspi.watch.search.TextSearch
import com.raspi.watch.ui.theme.RaspiColors
import kotlinx.coroutines.delay

/** Hold the reading page this long to open settings. */
private const val HOLD_TO_SETTINGS_MS = 3000L

/**
 * The reading surface — the only screen the reader needs.
 *
 * Built around the Galaxy Watch 6 Classic (450×450 round, AMOLED, 2.0 density):
 *
 *  * **Round-safe column** — the column width comes from the circle's narrowest chord over
 *    the reading band, so no glyph is ever clipped by the bezel.
 *  * **Line-granular scrolling** — a drag snaps to whole lines, so the eye never loses its
 *    place on a half-cut line.
 *  * **Persistent anchor** — every movement writes (paragraph, line, pixels) to disk and
 *    the last one is flushed again when the screen leaves, so reopening resumes on exactly
 *    the same line.
 *  * **Glass search bar** — fades out while reading forward, comes back on a deliberate
 *    upward pull, and shows an × only while there is a query to cancel.
 *  * **Search** — ranked top-down; stops on the first hit and puts its line in the exact
 *    middle of the glass, with a pale marker stroke behind the match.
 *  * **3-second hold** — opens settings, with a mint ring that fills while you hold.
 */
@Composable
fun ReaderScreen(
    document: String,
    settings: AppSettings,
    initialPosition: ReadingPosition,
    onPositionChange: (ReadingPosition) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    val rotaryFocus = remember { FocusRequester() }

    // Rotary (bezel / crown) events are delivered to the focused node, so claim focus.
    LaunchedEffect(Unit) {
        runCatching { rotaryFocus.requestFocus() }
    }

    val blocks = remember(document) { BlockDocument.split(document) }

    // The reading frame follows the real display: 450 px on the Galaxy Watch 6 Classic,
    // and it degrades gracefully on any other round Wear OS device.
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val screenPx = with(density) {
        minOf(configuration.screenWidthDp, configuration.screenHeightDp).dp.toPx()
    }
    val frame = remember(screenPx, density.density, density.fontScale) {
        ReaderFrame(density, screenPx)
    }

    val bodyStyle = remember(settings, frame) { readingStyle(settings) }
    val headingStyle = remember(bodyStyle, settings.accentHeadings) {
        bodyStyle.copy(
            color = if (settings.accentHeadings) RaspiColors.Mint else bodyStyle.color,
            fontWeight = FontWeight.Bold,
        )
    }
    val layoutDirection = if (settings.rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr

    val geometry = remember(document, bodyStyle, headingStyle, frame, layoutDirection) {
        buildGeometry(
            blocks = blocks,
            measurer = measurer,
            bodyStyle = bodyStyle,
            headingStyle = headingStyle,
            columnWidthPx = frame.columnWidth.toInt(),
            layoutDirection = layoutDirection,
            headingGapPx = with(density) { 9.dp.toPx() },
            blockGapPx = with(density) { 12.dp.toPx() },
            bandTopPx = frame.bandTop,
            bandBottomPx = frame.bandBottom,
            columnLeftPx = frame.columnLeft,
        )
    }
    val maxScroll = geometry.maxScrollPx
    // Searching may centre even the first/last line, so the scroll range is padded by half
    // a band while a query is active (and only then — normal reading stays strictly bounded).
    fun scrollLo(queryActive: Boolean): Float =
        if (queryActive) -geometry.overscrollPx else 0f
    fun scrollHi(queryActive: Boolean): Float =
        if (queryActive) maxScroll + geometry.overscrollPx else maxScroll

    // ------------------------------------------------------------------- reading position
    var scroll by remember(document, geometry) {
        mutableFloatStateOf(
            geometry.scrollForAnchor(
                blockIndex = initialPosition.blockIndex,
                lineInBlock = initialPosition.lineInBlock,
                pxIntoLine = initialPosition.lineOffsetPx,
            ) ?: 0f
        )
    }
    val latestOnPositionChange by rememberUpdatedState(onPositionChange)
    val latestGeometry by rememberUpdatedState(geometry)

    fun persist(value: Float) {
        val (line, delta) = latestGeometry.anchorAt(value)
        if (line != null) {
            latestOnPositionChange(
                ReadingPosition(
                    blockIndex = line.blockIndex,
                    lineInBlock = line.lineInBlock,
                    lineOffsetPx = delta,
                    savedAtMillis = System.currentTimeMillis(),
                )
            )
        }
    }

    // ------------------------------------------------------------------------- search state
    var query by remember { mutableStateOf("") }
    var barVisible by remember { mutableStateOf(true) }
    var matchIndex by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var holdingSince by remember { mutableLongStateOf(0L) }
    var revealAccum by remember { mutableFloatStateOf(0f) }
    var hideAccum by remember { mutableFloatStateOf(0f) }

    val matches: List<SearchMatch> = remember(document, query) {
        TextSearch.findMatches(document, query)
    }
    val focused: SearchMatch? = if (query.isBlank()) null else matches.getOrNull(matchIndex)

    fun jumpToMatch(index: Int) {
        val match = matches.getOrNull(index) ?: return
        scroll = geometry.offsetForChar(match.start, allowOverscroll = true)
        if (settings.haptics) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // A new query always stops on the first (highest) hit and centres its line.
    LaunchedEffect(query, matches) {
        matchIndex = 0
        if (query.isNotBlank() && matches.isNotEmpty()) {
            jumpToMatch(0)
        }
    }

    // Clearing the query must not leave the text floating in the padded overscroll area.
    LaunchedEffect(query) {
        if (query.isBlank()) {
            scroll = scroll.coerceIn(0f, maxScroll)
        }
    }

    // Once a drag ends, snap to the nearest line start. This must not run on first
    // composition: that would destroy the pixel-exact position restored from disk.
    var wasDragging by remember { mutableStateOf(false) }
    LaunchedEffect(dragging) {
        if (dragging) {
            wasDragging = true
        } else if (wasDragging) {
            wasDragging = false
            val snapped = geometry.snapTarget(
                scroll = scroll,
                min = scrollLo(query.isNotBlank()),
                max = scrollHi(query.isNotBlank()),
            )
            if (snapped != scroll) scroll = snapped
        }
    }

    // Debounced persistence: survives a crash without writing on every frame.
    LaunchedEffect(scroll) {
        delay(140L)
        persist(scroll)
    }

    // Last-chance flush when the reader is swiped away or the app goes to the background.
    val latestScroll by rememberUpdatedState(scroll)
    DisposableEffect(Unit) {
        onDispose { persist(latestScroll) }
    }

    // Gentle reveal: the harder the sensitivity, the shorter the pull needed.
    val sensitivity = settings.scrollSensitivity.coerceIn(1, 3)
    val revealThreshold = with(density) { 18.dp.toPx() } / sensitivity
    val hideThreshold = with(density) { 64.dp.toPx() } / sensitivity
    val rotaryScale = settings.scrollStep.coerceIn(1, 4).toFloat()

    // A finger that rests still produces no pointer events, so the hold timer ticks on its own.
    LaunchedEffect(holdingSince) {
        if (holdingSince == 0L) {
            holdProgress = 0f
            return@LaunchedEffect
        }
        while (true) {
            val elapsed = System.currentTimeMillis() - holdingSince
            holdProgress = (elapsed.toFloat() / HOLD_TO_SETTINGS_MS).coerceIn(0f, 1f)
            if (elapsed >= HOLD_TO_SETTINGS_MS) {
                holdProgress = 0f
                holdingSince = 0L
                if (settings.haptics) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onOpenSettings()
                break
            }
            delay(40L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RaspiColors.background(settings.backgroundLevel)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(rotaryFocus)
                .focusable()
                .onRotaryScrollEvent { event ->
                    val delta = event.verticalScrollPixels * rotaryScale
                    if (delta != 0f) {
                        scroll = (scroll + delta).coerceIn(
                            scrollLo(query.isNotBlank()),
                            scrollHi(query.isNotBlank()),
                        )
                        if (delta < 0f) {
                            // rotating back = looking upward → bring the bar back
                            revealAccum = if (settings.autoHideSearchBar) {
                                revealAccum - delta
                            } else {
                                0f
                            }
                            hideAccum = 0f
                            if (revealAccum > revealThreshold * 2f) {
                                barVisible = true
                                revealAccum = 0f
                            }
                        } else {
                            revealAccum = 0f
                            if (settings.autoHideSearchBar) {
                                hideAccum += delta
                                if (hideAccum > hideThreshold * 2f && barVisible) {
                                    barVisible = false
                                    hideAccum = 0f
                                }
                            }
                        }
                    }
                    true
                }
                .pointerInput(geometry, settings) {
                    val slop = viewConfiguration.touchSlop
                    var lastTapUpAt = 0L
                    var lastTapAt = Offset.Zero

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downPos = down.position
                        val downAt = System.currentTimeMillis()
                        var isDragging = false
                        // start the 3-second hold timer right away; a drag cancels it
                        holdingSince = downAt

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }

                            if (change == null || !change.pressed) {
                                // finger lifted (or the gesture was taken over)
                                if (change != null && !isDragging) {
                                    val upAt = System.currentTimeMillis()
                                    val shortEnough = (upAt - downAt) < 400L
                                    val closeEnough =
                                        (change.position - downPos).getDistance() < slop * 2f
                                    if (shortEnough && closeEnough) {
                                        val isDoubleTap =
                                            (upAt - lastTapUpAt) < 340L &&
                                                (downPos - lastTapAt).getDistance() < slop * 3f
                                        if (isDoubleTap && settings.doubleTapJumpsToTop) {
                                            scroll = 0f
                                            lastTapUpAt = 0L
                                            if (settings.haptics) {
                                                haptics.performHapticFeedback(
                                                    HapticFeedbackType.LongPress
                                                )
                                            }
                                        } else {
                                            lastTapUpAt = upAt
                                            lastTapAt = downPos
                                        }
                                    }
                                }
                                break
                            }

                            val travelled = (change.position - downPos).getDistance()

                            if (!isDragging && travelled > slop) {
                                // it is a scroll, not a hold
                                isDragging = true
                                holdingSince = 0L
                                dragging = true
                            }

                            if (isDragging) {
                                val dy = change.position.y - change.previousPosition.y
                                // finger up (dy < 0) → reading forward → content moves up
                                scroll = (scroll - dy).coerceIn(
                                    scrollLo(query.isNotBlank()),
                                    scrollHi(query.isNotBlank()),
                                )
                                change.consume()

                                if (settings.autoHideSearchBar) {
                                    if (dy < 0f) {
                                        // reading forward: accumulate to hide the bar
                                        hideAccum += -dy
                                        revealAccum = 0f
                                        if (hideAccum > hideThreshold && barVisible) {
                                            barVisible = false
                                            hideAccum = 0f
                                        }
                                    } else {
                                        // reading back: accumulate to bring it back
                                        revealAccum += dy
                                        hideAccum = 0f
                                        if (revealAccum > revealThreshold && !barVisible) {
                                            barVisible = true
                                            revealAccum = 0f
                                        }
                                    }
                                }
                            }
                        }

                        holdingSince = 0L
                        if (isDragging) dragging = false
                    }
                }
        ) {
            drawReaderSurface(
                geometry = geometry,
                measurer = measurer,
                bodyStyle = bodyStyle,
                headingStyle = headingStyle,
                scroll = scroll,
                matches = matches,
                focused = focused,
                settings = settings,
                frame = frame,
            )
        }

        ReaderOverlay(
            settings = settings,
            frame = frame,
            query = query,
            onQueryChange = { input ->
                query = input
                barVisible = true
            },
            onClear = {
                query = ""
                matchIndex = 0
                barVisible = true
            },
            barVisible = barVisible,
            matchCount = matches.size,
            matchIndex = matchIndex,
            onPreviousMatch = {
                if (matches.isNotEmpty()) {
                    val next = (matchIndex - 1 + matches.size) % matches.size
                    matchIndex = next
                    jumpToMatch(next)
                }
            },
            onNextMatch = {
                // the first press already sits on hit 0, so this steps DOWN to hit 1
                if (matches.isNotEmpty()) {
                    val next = (matchIndex + 1) % matches.size
                    matchIndex = next
                    jumpToMatch(next)
                }
            },
            holdProgress = holdProgress,
        )
    }
}

/**
 * Paints the visible slice of the measured document.
 *
 * Two details make this feel like paper rather than a scroll view: the highlight sits
 * *behind* the glyphs as a narrow rounded marker stroke (so letters keep full contrast),
 * and the band fades into the bezel at both ends so nothing looks chopped off.
 */
private fun DrawScope.drawReaderSurface(
    geometry: DocGeometry,
    measurer: TextMeasurer,
    bodyStyle: TextStyle,
    headingStyle: TextStyle,
    scroll: Float,
    matches: List<SearchMatch>,
    focused: SearchMatch?,
    settings: AppSettings,
    frame: ReaderFrame,
) {
    val bandTop = frame.bandTop
    val bandBottom = frame.bandBottom
    val column = geometry.columnWidthPx.toInt()
    val constraints = Constraints(minWidth = column, maxWidth = column)

    val viewTop = scroll + bandTop
    val viewBottom = scroll + bandBottom

    clipRect(left = 0f, top = bandTop, right = size.width, bottom = bandBottom) {
        for (bg in geometry.blocks) {
            if (bg.top + bg.height < viewTop || bg.top > viewBottom) continue

            val hits = if (matches.isEmpty()) {
                emptyList()
            } else {
                matches.filter { it.end > bg.block.start && it.start < bg.block.end }
            }
            val style = if (bg.block.isHeading) headingStyle else bodyStyle
            val text = if (hits.isEmpty()) {
                AnnotatedString(bg.block.text)
            } else {
                paragraphWithHits(bg.block.text, bg.block.start, hits, focused, settings)
            }
            val measured = measurer.measure(
                text = text,
                style = style,
                softWrap = true,
                maxLines = Int.MAX_VALUE,
                constraints = constraints,
            )

            // 1) marker stroke behind the focused match
            if (focused != null && hits.any { it.start == focused.start }) {
                val local = (focused.start - bg.block.start).coerceIn(0, bg.block.text.length)
                val localEnd = (focused.end - bg.block.start)
                    .coerceIn(local, bg.block.text.length)
                val lineIndex = measured.getLineForOffset(local)
                val lineTop = bg.top + measured.getLineTop(lineIndex) - scroll
                val lineBottom = bg.top + measured.getLineBottom(lineIndex) - scroll
                val startBox = measured.getBoundingBox(local)
                val endBox = measured.getBoundingBox(if (localEnd > local) localEnd - 1 else local)
                drawMatchWash(
                    rect = Rect(
                        left = geometry.columnLeftPx + minOf(startBox.left, endBox.left),
                        top = lineTop + (lineBottom - lineTop) * 0.16f,
                        right = geometry.columnLeftPx + maxOf(startBox.right, endBox.right),
                        bottom = lineBottom - (lineBottom - lineTop) * 0.16f,
                    ),
                    color = RaspiColors.FocusedHighlight.copy(
                        alpha = when (settings.highlightStrength) {
                            0 -> 0.22f
                            1 -> 0.32f
                            else -> 0.44f
                        }
                    ),
                )
            }

            // 2) the text on top of the wash
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(geometry.columnLeftPx, bg.top - scroll),
            )
        }
    }

    // 3) soft fades into the bezel at both ends of the band
    val fade = frame.bandHeight * 0.05f
    val background = RaspiColors.background(settings.backgroundLevel)
    drawBandFade(background, top = true, y = bandTop, height = fade)
    drawBandFade(background, top = false, y = bandBottom - fade, height = fade)

    // 4) reading progress as an arc that follows the round bezel
    if (settings.showProgressTrack) {
        val progress = if (geometry.maxScrollPx > 0f) {
            (scroll / geometry.maxScrollPx).coerceIn(0f, 1f)
        } else {
            0f
        }
        drawProgressArc(progress = progress, color = RaspiColors.Mint, inset = 1f)
    }
}
