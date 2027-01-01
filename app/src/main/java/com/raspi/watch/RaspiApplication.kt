package com.raspi.watch

import android.app.Application

/**
 * Process-wide entry point.
 *
 * There is nothing to initialise: the text lives in `assets/`, settings and the reading
 * position live in a private SharedPreferences file. Keeping the Application empty is what
 * makes the app start instantly on a watch.
 */
class RaspiApplication : Application()
