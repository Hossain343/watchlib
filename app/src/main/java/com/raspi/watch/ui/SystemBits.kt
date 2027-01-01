package com.raspi.watch.ui

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import androidx.compose.runtime.LaunchedEffect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reads the battery percentage once, then listens for changes. Only used for the thin
 * status strip; the reader works identically without it.
 */
@Composable
fun rememberBatteryPercent(context: Context): Int {
    var percent by remember { mutableStateOf(readBatteryPercent(context)) }

    LaunchedEffect(context) {
        while (true) {
            percent = readBatteryPercent(context)
            delay(30_000L)
        }
    }
    return percent
}

private fun readBatteryPercent(context: Context): Int = runCatching {
    val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val level = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    if (level in 0..100) {
        level
    } else {
        val intent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
        )
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val raw = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        if (raw >= 0 && scale > 0) (raw * 100) / scale else 100
    }
}.getOrDefault(100)

/** Live «HH:mm» label, refreshed on the minute. */
@Composable
fun rememberClockLabel(): String {
    var label by remember { mutableStateOf(currentLabel()) }
    LaunchedEffect(Unit) {
        while (true) {
            label = currentLabel()
            // wake just after the next minute boundary
            val now = System.currentTimeMillis()
            val nextMinute = 60_000L - (now % 60_000L)
            delay(nextMinute + 250L)
        }
    }
    return label
}

private fun currentLabel(): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date())
