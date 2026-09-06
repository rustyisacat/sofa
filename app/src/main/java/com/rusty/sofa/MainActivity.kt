package com.rusty.sofa

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.rusty.sofa.data.model.ThemeMode
import com.rusty.sofa.navigation.SofaNavHost
import com.rusty.sofa.ui.SofaViewModelFactory
import com.rusty.sofa.ui.theme.SofaTheme
import com.rusty.sofa.ui.theme.SofaThemeMode

/**
 * Single-activity host. Sofa runs as one long-lived Activity (matching the
 * "always-available dashboard" brief) rather than being re-created per
 * screen - navigation between Home/School/TV/Settings happens entirely via
 * Compose Navigation inside this Activity.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The Echo Show is meant to sit powered and screen-on for long
        // stretches (charging on its dock) - keep the screen from timing
        // out mid-Pomodoro/mid-remote-use while Sofa is in the foreground.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val app = application as SofaApp
        val factory = SofaViewModelFactory(app)

        setContent {
            val settings by app.settingsRepository.settings.collectAsState(initial = com.rusty.sofa.data.model.AppSettings())
            val themeMode = when (settings.themeMode) {
                ThemeMode.LIGHT.name -> SofaThemeMode.LIGHT
                ThemeMode.NIGHT.name -> SofaThemeMode.NIGHT
                else -> SofaThemeMode.DARK
            }
            SofaTheme(mode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SofaNavHost(factory = factory)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Recovers device status immediately after the Echo Show's screen
        // wakes, rather than waiting for the next periodic refresh.
        (application as SofaApp).networkStatusMonitor.refresh()
    }
}
