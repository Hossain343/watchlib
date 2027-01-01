package com.raspi.watch.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raspi.watch.data.AppSettings
import com.raspi.watch.ui.theme.RaspiColors
import com.raspi.watch.ui.theme.Vazirmatn
import com.raspi.watch.ui.theme.toPersianDigits

/**
 * Everything layered on top of the text: the status strip, the glass search bar, the match
 * stepper that appears while searching, and the progress arc of the three-second hold.
 *
 * Every icon here is drawn with Canvas primitives instead of an icon font: it keeps the
 * APK free of a 200 KB icon set and guarantees the strokes match the glass styling at any
 * density.
 */
@Composable
fun ReaderOverlay(
    settings: AppSettings,
    frame: ReaderFrame,
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    barVisible: Boolean,
    matchCount: Int,
    matchIndex: Int,
    onPreviousMatch: () -> Unit,
    onNextMatch: () -> Unit,
    holdProgress: Float,
) {
    val density = LocalDensity.current

    Box(modifier = Modifier.fillMaxSize()) {

        // ---- hold progress arc --------------------------------------------------------
        if (holdProgress > 0.015f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 4.dp.toPx()
                val inset = stroke / 2f + 1.dp.toPx()
                drawArc(
                    color = RaspiColors.Mint.copy(alpha = 0.85f),
                    startAngle = -90f,
                    sweepAngle = 360f * holdProgress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }

        // ---- status strip --------------------------------------------------------------
        if (settings.showStatusBar) {
            StatusStrip(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 7.dp),
                ink = RaspiColors.ink(settings.warmTint),
            )
        }

        // ---- search bar + match stepper --------------------------------------------------
        androidx.compose.animation.AnimatedVisibility(
            visible = barVisible,
            enter = androidx.compose.animation.slideInVertically(
                initialOffsetY = { it },
                animationSpec = androidx.compose.animation.core.tween(220),
            ) + androidx.compose.animation.fadeIn(
                animationSpec = androidx.compose.animation.core.tween(200),
            ),
            exit = androidx.compose.animation.slideOutVertically(
                targetOffsetY = { it },
                animationSpec = androidx.compose.animation.core.tween(200),
            ) + androidx.compose.animation.fadeOut(
                animationSpec = androidx.compose.animation.core.tween(160),
            ),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier.padding(bottom = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (query.isNotBlank()) {
                    MatchStepper(
                        matchCount = matchCount,
                        matchIndex = matchIndex,
                        onPrevious = onPreviousMatch,
                        onNext = onNextMatch,
                        ink = RaspiColors.ink(settings.warmTint),
                    )
                }
                GlassSearchBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    onClear = onClear,
                    glass = settings.glassSearchBar,
                    modifier = Modifier
                        .width(with(density) { frame.columnWidth.toDp() })
                        .height(38.dp),
                )
            }
        }
    }
}

/** Thin clock + battery strip at the top of the face. */
@Composable
private fun StatusStrip(modifier: Modifier = Modifier, ink: Color) {
    val context = LocalContext.current
    val battery = rememberBatteryPercent(context)
    val clock = rememberClockLabel()

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        BasicText(
            text = clock.toPersianDigits(),
            style = TextStyle(
                fontFamily = Vazirmatn,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = ink.copy(alpha = 0.52f),
            ),
        )
        Box(
            modifier = Modifier
                .padding(horizontal = 5.dp)
                .size(width = 1.dp, height = 8.dp)
                .background(ink.copy(alpha = 0.22f))
        )
        BasicText(
            text = "${battery.toPersianDigits()}٪",
            style = TextStyle(
                fontFamily = Vazirmatn,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = if (battery <= 15) {
                    RaspiColors.Amber.copy(alpha = 0.90f)
                } else {
                    ink.copy(alpha = 0.52f)
                },
            ),
        )
    }
}

/** «۲ از ۷» with up/down chevrons: the affordance that walks through the hits. */
@Composable
private fun MatchStepper(
    matchCount: Int,
    matchIndex: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    ink: Color,
) {
    Row(
        modifier = Modifier
            .padding(bottom = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        StepperButton(up = true, enabled = matchCount > 0, onClick = onPrevious)
        BasicText(
            text = if (matchCount == 0) {
                "پیدا نشد"
            } else {
                "${(matchIndex + 1).toPersianDigits()} از ${matchCount.toPersianDigits()}"
            },
            style = TextStyle(
                fontFamily = Vazirmatn,
                fontWeight = FontWeight.Medium,
                fontSize = 9.sp,
                color = ink.copy(alpha = 0.82f),
                textAlign = TextAlign.Center,
            ),
            modifier = Modifier.padding(horizontal = 7.dp),
        )
        StepperButton(up = false, enabled = matchCount > 0, onClick = onNext)
    }
}

@Composable
private fun StepperButton(up: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 0.10f else 0.04f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(10.dp)) {
            val color = if (enabled) {
                RaspiColors.Mint.copy(alpha = 0.92f)
            } else {
                RaspiColors.InkDim.copy(alpha = 0.45f)
            }
            val w = size.width
            val h = size.height
            val stroke = h * 0.16f
            if (up) {
                drawLine(color, Offset(w * 0.12f, h * 0.66f), Offset(w * 0.5f, h * 0.28f), stroke, StrokeCap.Round)
                drawLine(color, Offset(w * 0.5f, h * 0.28f), Offset(w * 0.88f, h * 0.66f), stroke, StrokeCap.Round)
            } else {
                drawLine(color, Offset(w * 0.12f, h * 0.34f), Offset(w * 0.5f, h * 0.72f), stroke, StrokeCap.Round)
                drawLine(color, Offset(w * 0.5f, h * 0.72f), Offset(w * 0.88f, h * 0.34f), stroke, StrokeCap.Round)
            }
        }
    }
}

/**
 * The liquid-glass search bar: frosted body, bright top bevel, a soft specular streak and a
 * mint halo. Drawn with plain Compose primitives, so the look is identical on every device.
 *
 * The magnifier sits on the right (Persian reads right to left); the cancel × appears on the
 * left and only while there is text to cancel.
 */
@Composable
fun GlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    glass: Boolean,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(percent = 50)

    // On a watch the IME does not always come up by itself when a field gains focus, so it
    // is requested explicitly. Without this, tapping the glass bar could leave you with a
    // focused field and no keyboard.
    LaunchedEffect(focused) {
        if (focused) keyboard?.show()
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusRequester.requestFocus() })
            },
        contentAlignment = Alignment.Center,
    ) {

        if (glass) {
            // mint halo
            Canvas(modifier = Modifier.matchParentSize()) {
                val r = size.height / 2f
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            RaspiColors.Mint.copy(alpha = 0.00f),
                            RaspiColors.Mint.copy(alpha = 0.18f),
                            RaspiColors.Mint.copy(alpha = 0.00f),
                        )
                    ),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(r, r),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    brush = if (glass) {
                        Brush.verticalGradient(
                            listOf(Color(0x3AFFFFFF), Color(0x1CFFFFFF), Color(0x0DFFFFFF))
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color(0xFF171B21), Color(0xFF171B21)))
                    }
                )
        ) {
            if (glass) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawGlassBar(size, focused)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                // magnifier, on the right
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(14.dp)) {
                        drawMagnifier(RaspiColors.Mint.copy(alpha = 0.95f))
                    }
                }

                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = Vazirmatn,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = RaspiColors.Ink,
                        textAlign = TextAlign.Right,
                    ),
                    cursorBrush = SolidColor(RaspiColors.Mint),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = if (query.isNotEmpty()) 30.dp else 20.dp,
                                    end = 27.dp,
                                ),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    BasicText(
                                        text = "جستجو…",
                                        style = TextStyle(
                                            fontFamily = Vazirmatn,
                                            fontSize = 11.sp,
                                            color = RaspiColors.InkDim.copy(alpha = 0.85f),
                                            textAlign = TextAlign.Right,
                                        ),
                                    )
                                }
                            }
                            inner()
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused },
                )

                // × : only while there is something to cancel
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onClear),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.size(10.dp)) {
                            val c = RaspiColors.Ink.copy(alpha = 0.92f)
                            val s = size.width * 0.5f * 0.55f
                            val stroke = size.width * 0.15f
                            val mid = Offset(size.width / 2f, size.height / 2f)
                            drawLine(c, Offset(mid.x - s, mid.y - s), Offset(mid.x + s, mid.y + s), stroke, StrokeCap.Round)
                            drawLine(c, Offset(mid.x + s, mid.y - s), Offset(mid.x - s, mid.y + s), stroke, StrokeCap.Round)
                        }
                    }
                }
            }
        }
    }
}

/** The "glass" surface: bevel, specular streak and edge stroke. */
private fun DrawScope.drawGlassBar(canvas: Size, focused: Boolean) {
    val r = canvas.height / 2f
    // bright bevel along the top edge
    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.50f),
                Color.White.copy(alpha = 0.88f),
                Color.White.copy(alpha = 0.50f),
                Color.Transparent,
            )
        ),
        topLeft = Offset(canvas.width * 0.10f, 0.7f),
        size = Size(canvas.width * 0.80f, 1.6f),
        cornerRadius = CornerRadius(1f, 1f),
    )
    // specular streak across the upper half
    drawArc(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0f))
        ),
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = true,
        topLeft = Offset(canvas.width * 0.12f, -canvas.height * 0.55f),
        size = Size(canvas.width * 0.50f, canvas.height * 0.90f),
    )
    // 1 dp glass edge, brighter while focused
    drawRoundRect(
        color = Color.White.copy(alpha = if (focused) 0.40f else 0.22f),
        topLeft = Offset(0.5f, 0.5f),
        size = Size(canvas.width - 1f, canvas.height - 1f),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = 1.dp.toPx()),
    )
}

/** A magnifier drawn from two strokes: no icon font, perfectly crisp at any size. */
private fun DrawScope.drawMagnifier(color: Color) {
    val w = size.width
    val h = size.height
    val stroke = w * 0.13f
    val circleRadius = w * 0.30f
    val center = Offset(w * 0.44f, h * 0.44f)
    drawCircle(
        color = color,
        radius = circleRadius,
        center = center,
        style = Stroke(width = stroke),
    )
    drawLine(
        color = color,
        start = Offset(center.x + circleRadius * 0.72f, center.y + circleRadius * 0.72f),
        end = Offset(w * 0.92f, h * 0.92f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}
