package com.rusty.sofa.automation

import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.data.repository.SchoolRepository
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.music.MusicController
import com.rusty.sofa.network.laptop.LaptopCommand
import com.rusty.sofa.network.laptop.LaptopCommandRequest
import com.rusty.sofa.network.laptop.LaptopController
import com.rusty.sofa.network.roku.RokuController
import com.rusty.sofa.smarthome.SmartHomeController
import com.rusty.sofa.system.DeviceController
import com.rusty.sofa.system.UserActivityTracker
import com.rusty.sofa.timer.TimerEvent
import com.rusty.sofa.timer.TimerKind
import com.rusty.sofa.timer.TimerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Minimal trigger/action rule engine. Rules are simple and flat by design
 * (one trigger, a list of actions run in order) so adding a new
 * [TriggerType]/[ActionType] later is a matter of extending the two enums
 * and one branch each here - no rule-graph or scripting layer needed at
 * this scale.
 */
class AutomationEngine(
    private val scope: CoroutineScope,
    private val repository: AutomationRepository,
    private val settingsRepository: SettingsRepository,
    private val timerManager: TimerManager,
    private val rokuController: RokuController,
    private val laptopController: LaptopController,
    private val smartHomeController: SmartHomeController,
    private val deviceController: DeviceController,
    private val musicController: MusicController,
    private val userActivityTracker: UserActivityTracker,
    private val schoolRepository: SchoolRepository,
) {
    private val _displayMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val displayMessages: SharedFlow<String> = _displayMessages

    /** Lets other sources (e.g. messages pushed from the laptop) surface through the same Home banner automation DISPLAY_MESSAGE uses. */
    fun showMessage(text: String) {
        _displayMessages.tryEmit(text)
    }

    private var lastFiredMinute = -1

    // INACTIVITY should fire once per idle stretch, not every 20s the user
    // stays idle. Identifying "the same stretch" by the interaction
    // timestamp it started from (rather than a plain fired/not-fired flag
    // reset whenever idleMillis dips below the threshold) survives the
    // user returning and going idle again *between* two ticks without
    // ever being observed mid-return - a flag-based reset would miss that
    // and never fire again.
    private var firedForInteractionAt: Long? = null

    // ASSIGNMENT_DUE_SOON should fire once per assignment, not every tick
    // while it remains within the window - in-memory only (resets on app
    // restart), same "good enough for a personal dashboard" tradeoff as
    // lastFiredMinute above.
    private val dueSoonFiredIds = mutableSetOf<String>()

    fun start() {
        scope.launch {
            timerManager.events.collect { event ->
                when (event) {
                    is TimerEvent.PomodoroFinished -> fire(TriggerType.POMODORO_FINISHED)
                    is TimerEvent.WatchTimerFinished -> fire(TriggerType.WATCH_TIMER_FINISHED)
                    is TimerEvent.CountdownFinished -> {}
                }
            }
        }
        scope.launch {
            while (true) {
                val now = LocalTime.now()
                val minuteOfDay = now.hour * 60 + now.minute
                if (minuteOfDay != lastFiredMinute) {
                    lastFiredMinute = minuteOfDay
                    fireTimeOfDay(minuteOfDay)
                }
                checkInactivity()
                checkAssignmentsDueSoon()
                delay(20_000)
            }
        }
    }

    /** Visible for tests - lets a test drive a single check deterministically instead of racing the real 20s tick loop via virtual-time scheduling. */
    internal suspend fun checkInactivity() {
        // Sofa can only see touches inside itself - while backgrounded
        // (another app, like Fully Kiosk, is what's actually on screen) it
        // has no idea whether the user is present, so it must not fire
        // idle-triggered actions (e.g. dimming the shared screen brightness)
        // based on a signal that's blind to activity in the other app.
        if (!userActivityTracker.foregrounded) return
        // "Stay on" also holds off idle automations (e.g. dimming), not just Ambient.
        if (userActivityTracker.holding.value) return
        val timeoutMs = settingsRepository.settings.first().inactivityTimeoutSeconds * 1000L
        if (timeoutMs <= 0) return
        val lastInteraction = userActivityTracker.lastInteractionMillis
        if (userActivityTracker.idleMillis() >= timeoutMs && firedForInteractionAt != lastInteraction) {
            firedForInteractionAt = lastInteraction
            fire(TriggerType.INACTIVITY)
        }
    }

    /** Visible for tests - see [checkInactivity]. */
    internal suspend fun checkAssignmentsDueSoon() {
        val now = LocalDateTime.now()
        val assignments = schoolRepository.assignments.first()
        assignments.filter { !it.completed && it.id !in dueSoonFiredIds }.forEach { assignment ->
            val dueAt = LocalDate.ofEpochDay(assignment.dueDateEpochDay)
                .atStartOfDay()
                .plusMinutes(assignment.dueTimeMinutes.toLong())
            val minutesUntilDue = ChronoUnit.MINUTES.between(now, dueAt)
            if (minutesUntilDue in 0..ASSIGNMENT_DUE_SOON_WINDOW_MINUTES) {
                dueSoonFiredIds += assignment.id
                fire(TriggerType.ASSIGNMENT_DUE_SOON)
            }
        }
    }

    fun onModeEntered(mode: SofaMode) = scope.launch {
        when (mode) {
            SofaMode.SCHOOL -> fire(TriggerType.ENTER_SCHOOL_MODE)
            SofaMode.TV -> fire(TriggerType.ENTER_TV_MODE)
            SofaMode.CODING -> fire(TriggerType.ENTER_CODING_MODE)
            else -> {}
        }
    }

    fun onStudyStarted() = scope.launch { fire(TriggerType.STUDY_STARTED) }
    fun onStudyFinished() = scope.launch { fire(TriggerType.STUDY_FINISHED) }

    suspend fun runManual(rule: AutomationRule) = runActions(rule.actions)

    private suspend fun fireTimeOfDay(minuteOfDay: Int) {
        val rules = repository.rules.first()
        rules.filter { it.enabled && it.trigger.type == TriggerType.TIME_OF_DAY && it.trigger.minuteOfDay == minuteOfDay }
            .forEach { runActions(it.actions) }
    }

    private suspend fun fire(type: TriggerType) {
        val rules = repository.rules.first()
        rules.filter { it.enabled && it.trigger.type == type }.forEach { runActions(it.actions) }
    }

    private suspend fun runActions(actions: List<Action>) {
        for (action in actions) {
            runCatching { runAction(action) }
        }
    }

    private suspend fun runAction(action: Action) {
        when (action.type) {
            ActionType.SWITCH_MODE -> runCatching { SofaMode.valueOf(action.stringParam) }.getOrNull()
                ?.let { settingsRepository.setCurrentMode(it) }
            ActionType.START_TIMER -> timerManager.startCountdown(action.intParam * 60_000L, action.stringParam)
            ActionType.STOP_TIMER -> timerManager.reset()
            // autoDimEnabled gates ANY automation-driven brightness change,
            // not just a specific rule - it's the one master "let
            // automations touch brightness" switch, same as its Settings UI
            // toggle implies.
            ActionType.CHANGE_BRIGHTNESS -> if (settingsRepository.settings.first().autoDimEnabled) {
                deviceController.setScreenBrightness(action.intParam / 100f)
            }
            ActionType.CHANGE_VOLUME -> deviceController.setMediaVolume(action.intParam / 100f)
            ActionType.ROKU_COMMAND -> rokuController.sendKey(action.stringParam)
            ActionType.LAUNCH_ROKU_CHANNEL -> rokuController.launchChannel(action.stringParam)
            ActionType.LAPTOP_COMMAND -> runCatching { LaptopCommand.valueOf(action.stringParam) }.getOrNull()
                ?.let { laptopController.send(LaptopCommandRequest(it, action.intParam)) }
            ActionType.SEND_LAPTOP_MESSAGE -> laptopController.send(
                LaptopCommandRequest(LaptopCommand.DISPLAY_MESSAGE, stringArg = action.stringParam),
            )
            ActionType.DISPLAY_MESSAGE -> _displayMessages.emit(action.stringParam)
            ActionType.NOTIFICATION -> _displayMessages.emit(action.stringParam)
            ActionType.SMART_HOME_ACTION -> smartHomeController.activateScene(action.stringParam)
            ActionType.MUSIC_CONTROL -> when (action.stringParam) {
                MusicControlCommand.PLAY_PAUSE -> musicController.playPause()
                MusicControlCommand.NEXT -> musicController.next()
                MusicControlCommand.PREVIOUS -> musicController.previous()
            }
        }
    }

    private companion object {
        const val ASSIGNMENT_DUE_SOON_WINDOW_MINUTES = 30L
    }
}
