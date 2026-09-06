package com.rusty.sofa.automation

import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.music.MusicController
import com.rusty.sofa.network.laptop.LaptopCommand
import com.rusty.sofa.network.laptop.LaptopCommandRequest
import com.rusty.sofa.network.laptop.LaptopController
import com.rusty.sofa.network.roku.RokuController
import com.rusty.sofa.smarthome.SmartHomeController
import com.rusty.sofa.system.DeviceController
import com.rusty.sofa.timer.TimerEvent
import com.rusty.sofa.timer.TimerKind
import com.rusty.sofa.timer.TimerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime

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
) {
    private val _displayMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val displayMessages: SharedFlow<String> = _displayMessages

    private var lastFiredMinute = -1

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
                delay(20_000)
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
            ActionType.CHANGE_BRIGHTNESS -> deviceController.setScreenBrightness(action.intParam / 100f)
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
}
