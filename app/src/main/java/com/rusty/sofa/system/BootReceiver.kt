package com.rusty.sofa.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Optional convenience for a device that's meant to sit powered-on
 * permanently: if the user has enabled "launch on boot" behavior via
 * Fully Kiosk (or their launcher) this receiver is a no-op placeholder -
 * Sofa itself doesn't force itself to the foreground on boot, since it's
 * meant to run *alongside* Fully Kiosk / the bedside dashboard, not fight
 * them for the screen.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        // Intentionally does not launch an Activity or start the laptop
        // listener here - the user starts Sofa (and, if desired, its
        // laptop-listener toggle in Settings) explicitly so it never
        // steals focus from whatever else is configured to own the screen.
    }
}
