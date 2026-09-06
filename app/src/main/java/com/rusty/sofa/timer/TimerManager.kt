package com.rusty.sofa.timer

import com.rusty.sofa.data.model.PomodoroConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface TimerEvent {
    data class PomodoroFinished(val phaseJustEnded: TimerKind) : TimerEvent
    data class CountdownFinished(val label: String) : TimerEvent
    data object WatchTimerFinished : TimerEvent
}

/**
 * Drives all of School Mode's and TV Mode's time-based tools (Pomodoro,
 * custom countdown, stopwatch, watch/sleep timer) from one wall-clock-backed
 * state so they resume correctly across backgrounding, screen sleep, or a
 * process restart. UI observes [state]; a ticking [remainingMillisNow] is
 * derived on demand rather than stored, since the source of truth is the
 * persisted end timestamp.
 */
class TimerManager(
    private val persistence: TimerPersistence,
    private val scope: CoroutineScope,
    private val clock: Clock = SystemClock,
) {
    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state

    private val _events = MutableSharedFlow<TimerEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<TimerEvent> = _events

    private var tickJob: Job? = null

    suspend fun restore() {
        val saved = persistence.load()
        _state.value = saved
        if (saved.runState == TimerRunState.RUNNING) resumeTicking()
    }

    fun remainingMillisNow(): Long {
        val s = _state.value
        return when (s.runState) {
            TimerRunState.RUNNING -> (s.endsAtEpochMillis - clock.nowMillis()).coerceAtLeast(0)
            TimerRunState.PAUSED -> s.remainingAtPauseMillis
            else -> 0
        }
    }

    fun elapsedMillisNow(): Long {
        val s = _state.value
        return when (s.runState) {
            TimerRunState.RUNNING -> clock.nowMillis() - s.startedAtEpochMillis
            TimerRunState.PAUSED -> s.remainingAtPauseMillis
            else -> 0
        }
    }

    fun startCountdown(totalMillis: Long, label: String, kind: TimerKind = TimerKind.COUNTDOWN) {
        val now = clock.nowMillis()
        set(
            TimerState(
                kind = kind,
                runState = TimerRunState.RUNNING,
                totalMillis = totalMillis,
                startedAtEpochMillis = now,
                endsAtEpochMillis = now + totalMillis,
                label = label,
                pomodoroSessionsCompleted = _state.value.pomodoroSessionsCompleted,
            ),
        )
        resumeTicking()
    }

    fun startStopwatch(label: String = "Stopwatch") {
        val now = clock.nowMillis()
        set(
            TimerState(
                kind = TimerKind.STOPWATCH,
                runState = TimerRunState.RUNNING,
                startedAtEpochMillis = now,
                label = label,
            ),
        )
        resumeTicking()
    }

    fun pause() {
        val s = _state.value
        if (s.runState != TimerRunState.RUNNING) return
        tickJob?.cancel()
        if (s.kind == TimerKind.STOPWATCH) {
            val elapsed = clock.nowMillis() - s.startedAtEpochMillis
            set(s.copy(runState = TimerRunState.PAUSED, remainingAtPauseMillis = elapsed))
        } else {
            set(s.copy(runState = TimerRunState.PAUSED, remainingAtPauseMillis = remainingMillisNow()))
        }
    }

    fun resume() {
        val s = _state.value
        if (s.runState != TimerRunState.PAUSED) return
        val now = clock.nowMillis()
        set(
            if (s.kind == TimerKind.STOPWATCH) {
                s.copy(runState = TimerRunState.RUNNING, startedAtEpochMillis = now - s.remainingAtPauseMillis)
            } else {
                s.copy(runState = TimerRunState.RUNNING, endsAtEpochMillis = now + s.remainingAtPauseMillis)
            },
        )
        resumeTicking()
    }

    fun reset() {
        tickJob?.cancel()
        set(TimerState())
    }

    fun startPomodoro(config: PomodoroConfig) {
        set(
            TimerState(pomodoroSessionsCompleted = 0),
        )
        beginPomodoroPhase(TimerKind.POMODORO_STUDY, config)
    }

    fun advancePomodoro(config: PomodoroConfig) {
        val s = _state.value
        val next = when (s.kind) {
            TimerKind.POMODORO_STUDY -> {
                val completed = s.pomodoroSessionsCompleted + 1
                if (completed % config.sessionsBeforeLongBreak == 0) TimerKind.POMODORO_LONG_BREAK else TimerKind.POMODORO_SHORT_BREAK
            }
            else -> TimerKind.POMODORO_STUDY
        }
        val sessionsCompleted =
            if (s.kind == TimerKind.POMODORO_STUDY) s.pomodoroSessionsCompleted + 1 else s.pomodoroSessionsCompleted
        set(s.copy(pomodoroSessionsCompleted = sessionsCompleted))
        beginPomodoroPhase(next, config)
    }

    private fun beginPomodoroPhase(kind: TimerKind, config: PomodoroConfig) {
        val minutes = when (kind) {
            TimerKind.POMODORO_STUDY -> config.studyMinutes
            TimerKind.POMODORO_SHORT_BREAK -> config.shortBreakMinutes
            TimerKind.POMODORO_LONG_BREAK -> config.longBreakMinutes
            else -> config.studyMinutes
        }
        val now = clock.nowMillis()
        val totalMillis = minutes * 60_000L
        set(
            _state.value.copy(
                kind = kind,
                runState = TimerRunState.RUNNING,
                totalMillis = totalMillis,
                startedAtEpochMillis = now,
                endsAtEpochMillis = now + totalMillis,
                label = when (kind) {
                    TimerKind.POMODORO_STUDY -> "Focus"
                    TimerKind.POMODORO_SHORT_BREAK -> "Short break"
                    TimerKind.POMODORO_LONG_BREAK -> "Long break"
                    else -> ""
                },
            ),
        )
        resumeTicking()
    }

    private fun resumeTicking() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (true) {
                val s = _state.value
                if (s.runState != TimerRunState.RUNNING) break
                if (s.kind != TimerKind.STOPWATCH && clock.nowMillis() >= s.endsAtEpochMillis) {
                    onNaturalFinish(s)
                    break
                }
                delay(250)
            }
        }
    }

    private suspend fun onNaturalFinish(finished: TimerState) {
        set(finished.copy(runState = TimerRunState.FINISHED))
        when (finished.kind) {
            TimerKind.POMODORO_STUDY, TimerKind.POMODORO_SHORT_BREAK, TimerKind.POMODORO_LONG_BREAK ->
                _events.emit(TimerEvent.PomodoroFinished(finished.kind))
            TimerKind.WATCH -> _events.emit(TimerEvent.WatchTimerFinished)
            TimerKind.COUNTDOWN -> _events.emit(TimerEvent.CountdownFinished(finished.label))
            else -> {}
        }
    }

    private fun set(newState: TimerState) {
        _state.value = newState
        scope.launch { persistence.save(newState) }
    }
}
