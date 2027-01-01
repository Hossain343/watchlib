package com.raspi.watch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raspi.watch.data.AppSettings
import com.raspi.watch.ui.theme.RaspiColors
import com.raspi.watch.ui.theme.Vazirmatn
import com.raspi.watch.ui.theme.toPersianDigits

/**
 * Settings, opened by holding the reading page for three seconds.
 *
 * Two dense pages instead of one long list: on a 450 px round screen a single list would
 * need a lot of scrolling and every row would become too small to hit with a finger. Rows
 * live in the middle band of the circle, where the face is widest, and each control is at
 * least 40 dp tall.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onDismiss: () -> Unit,
    onResetPosition: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var page by remember { mutableIntStateOf(0) }

    fun bump() {
        if (settings.haptics) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun update(block: (AppSettings) -> AppSettings) {
        onSettingsChange(block(settings).clamp())
        bump()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RaspiColors.background(settings.backgroundLevel)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 34.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // ---- header ----------------------------------------------------------
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 13.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "تنظیمات",
                    style = TextStyle(
                        color = RaspiColors.Mint,
                        fontFamily = Vazirmatn,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center,
                    ),
                )
            }

            Spacer(Modifier.height(6.dp))

            when (page) {
                0 -> SettingsPageReader(settings, ::update)
                else -> SettingsPageBehaviour(settings, ::update, onResetPosition, ::bump)
            }

            Spacer(Modifier.height(6.dp))

            // ---- footer: page arrows + close -------------------------------------
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillButton("‹", enabled = page > 0) {
                    page = (page - 1).coerceAtLeast(0)
                    bump()
                }
                Spacer(Modifier.width(6.dp))
                PillButton("بستن") { onDismiss() }
                Spacer(Modifier.width(6.dp))
                PillButton("›", enabled = page < 1) {
                    page = (page + 1).coerceAtMost(1)
                    bump()
                }
            }
        }
    }
}

/** Page 1 — everything that changes how the text looks. */
@Composable
private fun SettingsPageReader(
    settings: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Stepper(
            label = "اندازهٔ متن",
            value = settings.fontSizeSp.toInt().toPersianDigits(),
            onMinus = { update { it.copy(fontSizeSp = it.fontSizeSp - 1f) } },
            onPlus = { update { it.copy(fontSizeSp = it.fontSizeSp + 1f) } },
        )
        Spacer(Modifier.height(3.dp))
        Stepper(
            label = "فاصلهٔ خطوط",
            value = String.format(java.util.Locale.US, "%.1f", settings.lineHeightScale)
                .toPersianDigits(),
            onMinus = { update { it.copy(lineHeightScale = it.lineHeightScale - 0.05f) } },
            onPlus = { update { it.copy(lineHeightScale = it.lineHeightScale + 0.05f) } },
        )
        Spacer(Modifier.height(3.dp))
        Stepper(
            label = "روشنی صفحه",
            value = "${(settings.brightness * 100).toInt().toPersianDigits()}٪",
            onMinus = { update { it.copy(brightness = it.brightness - 0.05f) } },
            onPlus = { update { it.copy(brightness = it.brightness + 0.05f) } },
        )
        Spacer(Modifier.height(3.dp))
        Chooser(
            label = "پس‌زمینه",
            options = listOf("مشکی", "زغالی", "مات"),
            selected = settings.backgroundLevel,
            onSelect = { value -> update { it.copy(backgroundLevel = value) } },
        )
        Spacer(Modifier.height(3.dp))
        Chooser(
            label = "وزن متن",
            options = listOf("نازک", "معمولی", "نیم‌ضخیم", "ضخیم"),
            selected = settings.fontWeight,
            onSelect = { value -> update { it.copy(fontWeight = value) } },
        )
    }
}

/** Page 2 — everything that changes how the app behaves. */
@Composable
private fun SettingsPageBehaviour(
    settings: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
    onResetPosition: () -> Unit,
    bump: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Chooser(
            label = "قدرت هایلایت",
            options = listOf("ملایم", "متوسط", "پررنگ"),
            selected = settings.highlightStrength,
            onSelect = { value -> update { it.copy(highlightStrength = value) } },
        )
        Spacer(Modifier.height(3.dp))
        Chooser(
            label = "حساسیت اسکرول",
            options = listOf("آرام", "معمولی", "تند"),
            selected = settings.scrollSensitivity - 1,
            onSelect = { value -> update { it.copy(scrollSensitivity = value + 1) } },
        )
        Spacer(Modifier.height(3.dp))
        Chooser(
            label = "گام چرخش",
            options = listOf("۱", "۲", "۳", "۴"),
            selected = settings.scrollStep - 1,
            onSelect = { value -> update { it.copy(scrollStep = value + 1) } },
        )
        Spacer(Modifier.height(3.dp))
        Toggle("تم کاغذی گرم", settings.warmTint) { value ->
            update { it.copy(warmTint = value) }
        }
        Toggle("لرزش لمسی", settings.haptics) { value ->
            update { it.copy(haptics = value) }
        }
        Toggle("نوار جستجوی شیشه‌ای", settings.glassSearchBar) { value ->
            update { it.copy(glassSearchBar = value) }
        }
        Toggle("جستجو خودکار پنهان شود", settings.autoHideSearchBar) { value ->
            update { it.copy(autoHideSearchBar = value) }
        }
        Toggle("صفحه روشن بماند", settings.keepScreenOn) { value ->
            update { it.copy(keepScreenOn = value) }
        }
        Toggle("نمایش ساعت و باتری", settings.showStatusBar) { value ->
            update { it.copy(showStatusBar = value) }
        }
        Toggle("نمایش نوار پیشرفت", settings.showProgressTrack) { value ->
            update { it.copy(showProgressTrack = value) }
        }
        Toggle("عنوان درس‌ها رنگی", settings.accentHeadings) { value ->
            update { it.copy(accentHeadings = value) }
        }
        Toggle("دو ضربه = ابتدای متن", settings.doubleTapJumpsToTop) { value ->
            update { it.copy(doubleTapJumpsToTop = value) }
        }
        Spacer(Modifier.height(3.dp))
        ActionRow("بازگشت به ابتدای متن") {
            onResetPosition()
            bump()
        }
    }
}

@Composable
private fun PillButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (enabled) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = if (enabled) RaspiColors.Ink else RaspiColors.InkDim.copy(alpha = 0.45f),
                fontFamily = Vazirmatn,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
            ),
        )
    }
}

@Composable
private fun Stepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 5.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        RoundChip("−", onMinus)
        BasicText(
            text = "$label  $value",
            style = TextStyle(
                color = RaspiColors.Ink,
                fontFamily = Vazirmatn,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            ),
            modifier = Modifier.weight(1f),
        )
        RoundChip("+", onPlus)
    }
}

@Composable
private fun RoundChip(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = symbol,
            style = TextStyle(
                color = RaspiColors.Mint,
                fontFamily = Vazirmatn,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

@Composable
private fun Chooser(
    label: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 5.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = RaspiColors.InkSoft,
                fontFamily = Vazirmatn,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
        Spacer(Modifier.height(3.dp))
        Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            options.forEachIndexed { index, option ->
                val active = index == selected
                Box(
                    modifier = Modifier
                        .padding(horizontal = 1.5.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (active) RaspiColors.Mint.copy(alpha = 0.22f)
                            else Color.White.copy(alpha = 0.05f)
                        )
                        .clickable { onSelect(index) }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = option,
                        style = TextStyle(
                            color = if (active) RaspiColors.Mint else RaspiColors.InkDim,
                            fontFamily = Vazirmatn,
                            fontSize = 9.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun Toggle(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable { onToggle(!checked) }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = RaspiColors.Ink,
                fontFamily = Vazirmatn,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Right,
            ),
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 15.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (checked) RaspiColors.Mint.copy(alpha = 0.55f)
                    else Color.White.copy(alpha = 0.10f)
                ),
            contentAlignment = if (checked) Alignment.CenterStart else Alignment.CenterEnd,
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(if (checked) RaspiColors.Ink else RaspiColors.InkDim),
            )
        }
    }
}

@Composable
private fun ActionRow(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(RaspiColors.Amber.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = RaspiColors.Amber,
                fontFamily = Vazirmatn,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
        )
    }
}
