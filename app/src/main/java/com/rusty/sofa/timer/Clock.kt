package com.rusty.sofa.timer

/** Narrow seam so tests can drive [TimerManager] against virtual time instead of the real wall clock. */
fun interface Clock {
    fun nowMillis(): Long
}

object SystemClock : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}
