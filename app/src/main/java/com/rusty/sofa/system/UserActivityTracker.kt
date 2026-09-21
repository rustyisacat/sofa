package com.rusty.sofa.system

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Tracks when the user last touched the screen - the signal
 * [com.rusty.sofa.automation.TriggerType.INACTIVITY] needs, and the only
 * piece that was missing: `AppSettings.inactivityTimeoutSeconds` and
 * `autoDimEnabled` already existed with a Settings picker, but nothing
 * actually consumed them until this.
 *
 * `markInteraction()` is called from MainActivity.dispatchTouchEvent, which
 * sees every touch anywhere in the app - simpler and more reliable than
 * wiring a pointerInput modifier into every individual screen.
 */
class UserActivityTracker(clock: () -> Long = System::currentTimeMillis) {
    private val clockFn = clock

    @Volatile
    var lastInteractionMillis: Long = clock()
        private set

    // Sofa's own inactivity timer only sees touches inside Sofa itself
    // (dispatchTouchEvent never fires for another app's window) - while
    // Sofa is backgrounded (e.g. Fully Kiosk's bedside dashboard is what's
    // actually on screen), it has no way to know whether the user is
    // present or not, so it must not guess "inactive" and act on shared
    // device state like brightness. Confirmed live 2026-09-07: idle-based
    // dimming fired and dropped the screen to 20% while Fully Kiosk was
    // being actively used, since Sofa's own touch tracking never saw it.
    @Volatile
    var foregrounded: Boolean = true
        private set

    // "Stay on": someone is just sitting with Home up and doesn't want the
    // idle-driven behaviours (Ambient screensaver, idle automations like
    // dimming) kicking in. In-memory on purpose - a restart clears it, so a
    // forgotten hold can't outlive the app process.
    private val _holding = MutableStateFlow(false)
    val holding: StateFlow<Boolean> = _holding

    fun setHolding(value: Boolean) {
        _holding.value = value
        if (value) markInteraction()
    }

    fun markInteraction() {
        lastInteractionMillis = clockFn()
    }

    fun setForegrounded(value: Boolean) {
        foregrounded = value
        if (value) markInteraction()
    }

    fun idleMillis(): Long = clockFn() - lastInteractionMillis
}
