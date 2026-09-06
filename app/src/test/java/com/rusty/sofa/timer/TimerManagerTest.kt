package com.rusty.sofa.timer

import com.rusty.sofa.data.model.PomodoroConfig
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerManagerTest {

    private fun TestScope.newManager() =
        TimerManager(InMemoryTimerPersistence(), backgroundScope, Clock { testScheduler.currentTime })

    @Test
    fun `countdown reports the full duration immediately after starting`() = runTest {
        val manager = newManager()
        manager.startCountdown(60_000L, "Test")
        assertTrue(manager.remainingMillisNow() in 59_000..60_000)
        assertEquals(TimerRunState.RUNNING, manager.state.value.runState)
    }

    @Test
    fun `pausing freezes remaining time and resuming restores it`() = runTest {
        val manager = newManager()
        manager.startCountdown(60_000L, "Test")
        advanceTimeBy(10_000)
        manager.pause()
        val remainingAtPause = manager.remainingMillisNow()
        assertTrue(remainingAtPause in 49_000..51_000)

        advanceTimeBy(20_000) // wall clock moves, but a paused timer must not
        assertEquals(remainingAtPause, manager.remainingMillisNow())

        manager.resume()
        assertEquals(TimerRunState.RUNNING, manager.state.value.runState)
        assertTrue(manager.remainingMillisNow() in (remainingAtPause - 1_000)..remainingAtPause)
    }

    @Test
    fun `pomodoro moves from study to short break after one session`() = runTest {
        val manager = newManager()
        val config = PomodoroConfig(studyMinutes = 25, shortBreakMinutes = 5, longBreakMinutes = 15, sessionsBeforeLongBreak = 4)
        manager.startPomodoro(config)
        assertEquals(TimerKind.POMODORO_STUDY, manager.state.value.kind)

        manager.advancePomodoro(config)
        assertEquals(TimerKind.POMODORO_SHORT_BREAK, manager.state.value.kind)
        assertEquals(1, manager.state.value.pomodoroSessionsCompleted)
    }

    @Test
    fun `pomodoro moves to long break on the configured multiple of sessions`() = runTest {
        val manager = newManager()
        val config = PomodoroConfig(studyMinutes = 1, shortBreakMinutes = 1, longBreakMinutes = 10, sessionsBeforeLongBreak = 2)
        manager.startPomodoro(config)
        manager.advancePomodoro(config) // study -> short break, 1 session completed
        assertEquals(TimerKind.POMODORO_SHORT_BREAK, manager.state.value.kind)

        manager.advancePomodoro(config) // short break -> study
        assertEquals(TimerKind.POMODORO_STUDY, manager.state.value.kind)

        manager.advancePomodoro(config) // study -> long break, 2 sessions completed
        assertEquals(TimerKind.POMODORO_LONG_BREAK, manager.state.value.kind)
        assertEquals(2, manager.state.value.pomodoroSessionsCompleted)
    }

    @Test
    fun `countdown emits a finished event when it naturally completes`() = runTest {
        val manager = newManager()
        var finishedLabel: String? = null
        val job = launchCollector(manager) { event ->
            if (event is TimerEvent.CountdownFinished) finishedLabel = event.label
        }
        manager.startCountdown(1_000L, "Short timer")
        advanceTimeBy(1_500)
        assertEquals("Short timer", finishedLabel)
        job.cancel()
    }

    @Test
    fun `reset clears the timer back to idle`() = runTest {
        val manager = newManager()
        manager.startCountdown(60_000L, "Test")
        manager.reset()
        assertEquals(TimerRunState.IDLE, manager.state.value.runState)
        assertEquals(TimerKind.NONE, manager.state.value.kind)
    }

    @Test
    fun `stopwatch elapsed time keeps counting up`() = runTest {
        val manager = newManager()
        manager.startStopwatch()
        advanceTimeBy(5_000)
        assertTrue(manager.elapsedMillisNow() in 4_000..6_000)
    }

    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    private fun TestScope.launchCollector(manager: TimerManager, onEvent: (TimerEvent) -> Unit) =
        backgroundScope.launch(kotlinx.coroutines.Dispatchers.Unconfined) {
            manager.events.collect(onEvent)
        }
}
