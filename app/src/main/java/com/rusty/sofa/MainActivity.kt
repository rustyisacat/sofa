package com.rusty.sofa

import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
        hideSystemBars()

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

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // Sees every touch anywhere in the app - the simplest reliable way
        // to know "the user is here" for TriggerType.INACTIVITY, without
        // wiring a pointerInput modifier into every individual screen.
        (application as SofaApp).userActivityTracker.markInteraction()
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        // Recovers device status immediately after the Echo Show's screen
        // wakes, rather than waiting for the next periodic refresh.
        val app = application as SofaApp
        app.networkStatusMonitor.refresh()
        // Coming back to the foreground (screen wake, app relaunch) counts
        // as "the user is here" even before their first touch registers,
        // and also marks Sofa as the visible app again (see onPause).
        app.userActivityTracker.setForegrounded(true)
    }

    override fun onPause() {
        super.onPause()
        // Another app (e.g. Fully Kiosk's bedside dashboard) is now what's
        // actually on screen - Sofa's touch-based idle tracking can't see
        // activity happening there, so it must stop pretending it can.
        // Without this, Sofa's own inactivity automation (screen dimming,
        // Ambient Mode auto-entry) fires while the *other* app is being
        // actively used, since dispatchTouchEvent never sees those touches.
        (application as SofaApp).userActivityTracker.setForegrounded(false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // The status/nav bars can reappear whenever focus is regained (e.g.
        // after a system dialog, or the user swiping them back into view) -
        // re-hiding here is the standard way to keep an always-on kiosk-style
        // app immersive rather than a one-time onCreate call that only holds
        // until the first such interruption.
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        // BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE (not the sticky-immersive
        // legacy flag): a swipe from the edge still reveals the bars
        // temporarily if truly needed (e.g. Roku pairing over Bluetooth
        // settings), then they auto-hide again rather than staying up.
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}
