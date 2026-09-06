package com.rusty.sofa.system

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

    fun markInteraction() {
        lastInteractionMillis = clockFn()
    }

    fun idleMillis(): Long = clockFn() - lastInteractionMillis
}
