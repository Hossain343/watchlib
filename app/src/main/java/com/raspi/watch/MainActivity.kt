package com.raspi.watch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import com.raspi.watch.ui.RaspiApp

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Immersive: a book reader should not compete with system chrome on a 1.5" screen.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent { RaspiApp() }
    }
}
