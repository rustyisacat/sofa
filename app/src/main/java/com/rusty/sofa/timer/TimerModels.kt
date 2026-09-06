package com.rusty.sofa.timer

import kotlinx.serialization.Serializable

@Serializable
enum class TimerKind { NONE, COUNTDOWN, POMODORO_STUDY, POMODORO_SHORT_BREAK, POMODORO_LONG_BREAK, STOPWATCH, WATCH }

@Serializable
enum class TimerRunState { IDLE, RUNNING, PAUSED, FINISHED }

/**
 * Persisted as a single blob so a timer survives the app being backgrounded,
 * the process being killed, or the Echo Show's screen sleeping/waking -
 * everything is derived from wall-clock timestamps rather than an in-memory
 * countdown, so recovery on relaunch is exact.
 */
@Serializable
data class TimerState(
    val kind: TimerKind = TimerKind.NONE,
    val runState: TimerRunState = TimerRunState.IDLE,
    val totalMillis: Long = 0,
    val startedAtEpochMillis: Long = 0,
    /** Wall-clock time the timer completes, if running. */
    val endsAtEpochMillis: Long = 0,
    /** Remaining time frozen at the moment of pausing. */
    val remainingAtPauseMillis: Long = 0,
    val pomodoroSessionsCompleted: Int = 0,
    val label: String = "",
)
