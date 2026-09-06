package com.rusty.sofa.automation

import kotlinx.serialization.Serializable

@Serializable
enum class TriggerType {
    TIME_OF_DAY, ENTER_SCHOOL_MODE, ENTER_TV_MODE, ENTER_CODING_MODE, POMODORO_FINISHED,
    STUDY_STARTED, STUDY_FINISHED, WATCH_TIMER_FINISHED, INACTIVITY, MANUAL,
}

@Serializable
enum class ActionType {
    SWITCH_MODE, START_TIMER, STOP_TIMER, CHANGE_BRIGHTNESS, CHANGE_VOLUME,
    ROKU_COMMAND, LAUNCH_ROKU_CHANNEL, LAPTOP_COMMAND, SEND_LAPTOP_MESSAGE,
    DISPLAY_MESSAGE, NOTIFICATION, SMART_HOME_ACTION,
}

@Serializable
data class Trigger(
    val type: TriggerType,
    /** For TIME_OF_DAY: minute-of-day. Unused by other trigger types. */
    val minuteOfDay: Int? = null,
)

@Serializable
data class Action(
    val type: ActionType,
    val stringParam: String = "",
    val intParam: Int = 0,
)

@Serializable
data class AutomationRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val trigger: Trigger,
    val actions: List<Action>,
)
