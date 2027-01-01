package com.raspi.watch.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * On-device persistence for settings, the reading position and a couple of one-time flags.
 *
 * Everything is stored as JSON inside a private [SharedPreferences] file: no network, no
 * accounts, no external storage, so the app behaves identically in airplane mode.
 *
 * The reading position is written with `commit()` (synchronous) instead of `apply()`. The
 * system can kill a watch process the instant the screen goes off; a synchronous commit is
 * the only way to guarantee that reopening resumes on the exact same line.
 */
class LocalStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // ------------------------------------------------------------------------ settings
    fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }
            .getOrElse { AppSettings() }
            .clamp()
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(settings.clamp())).apply()
    }

    // ---------------------------------------------------------------- reading position
    fun loadPosition(): ReadingPosition {
        val raw = prefs.getString(KEY_POSITION, null) ?: return ReadingPosition()
        return runCatching { json.decodeFromString<ReadingPosition>(raw) }
            .getOrElse { ReadingPosition() }
    }

    /** Synchronous write: survives an immediate process death. */
    fun savePosition(position: ReadingPosition) {
        prefs.edit().putString(KEY_POSITION, json.encodeToString(position)).commit()
    }

    fun clearPosition() {
        prefs.edit().putString(KEY_POSITION, json.encodeToString(ReadingPosition())).commit()
    }

    // ------------------------------------------------------------------ one-time flags
    var hasSeenGestureHint: Boolean
        get() = prefs.getBoolean(KEY_HINT_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_HINT_SEEN, value).apply()

    private companion object {
        const val PREFS_NAME = "raspi_reader_store"
        const val KEY_SETTINGS = "settings_json"
        const val KEY_POSITION = "position_json"
        const val KEY_HINT_SEEN = "gesture_hint_seen"
    }
}
