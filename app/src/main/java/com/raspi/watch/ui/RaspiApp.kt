package com.raspi.watch.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.raspi.watch.data.AppSettings
import com.raspi.watch.data.DocumentSource
import com.raspi.watch.data.LocalStore
import com.raspi.watch.data.ReadingPosition
import com.raspi.watch.ui.theme.RaspiColors

/**
 * Application root: loads the bundled offline document and the persisted state once, then
 * swaps between the reader and the settings sheet.
 *
 * Settings open with a three-second hold on the reading page.
 */
@Composable
fun RaspiApp() {
    val context = LocalContext.current
    val store = remember { LocalStore(context) }
    val document = remember { DocumentSource.load(context) }

    var settings by remember { mutableStateOf(store.loadSettings()) }
    var position by remember { mutableStateOf(store.loadPosition()) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // Persist settings the moment they change.
    LaunchedEffect(settings) { store.saveSettings(settings) }

    // Keep the display awake while reading — a wrist glance must not sleep mid-line.
    DisposableEffect(settings.keepScreenOn) {
        val window = (context as? Activity)?.window
        if (settings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RaspiColors.background(settings.backgroundLevel)),
        contentAlignment = Alignment.Center,
    ) {
        if (showSettings) {
            SettingsScreen(
                settings = settings,
                onSettingsChange = { settings = it.clamp() },
                onDismiss = { showSettings = false },
                onResetPosition = {
                    position = ReadingPosition()
                    store.clearPosition()
                    showSettings = false
                },
            )
        } else {
            ReaderScreen(
                document = document,
                settings = settings,
                initialPosition = position,
                onPositionChange = { updated ->
                    position = updated
                    store.savePosition(updated)
                },
                onOpenSettings = { showSettings = true },
            )
        }

        // Reading dimmer: a pure black scrim, so the AMOLED panel and the eyes both win.
        val dim = (1f - settings.brightness).coerceIn(0f, 0.55f)
        if (dim > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = dim))
            )
        }
    }
}
