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
    DISPLAY_MESSAGE, NOTIFICATION, SMART_HOME_ACTION, MUSIC_CONTROL,
}

/** [Action.stringParam] values for [ActionType.MUSIC_CONTROL]. */
object MusicControlCommand {
    const val PLAY_PAUSE = "play_pause"
    const val NEXT = "next"
    const val PREVIOUS = "previous"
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

/**
 * Ready-made rules a user can add with one tap in Settings > Automation,
 * since there's no rule-builder UI yet (rules are otherwise only
 * toggle/delete-able once they exist). Kept to actions with no ambiguous
 * side effects - e.g. no music-toggle tied to a mode change, since
 * MusicController.playPause() only *toggles* and could as easily start
 * playback as stop it depending on what was already happening.
 */
object SuggestedAutomations {
    val TEMPLATES: List<AutomationRule> = listOf(
        AutomationRule(
            id = "suggested_pomodoro_finished_message",
            name = "Announce when a Pomodoro finishes",
            trigger = Trigger(TriggerType.POMODORO_FINISHED),
            actions = listOf(Action(ActionType.DISPLAY_MESSAGE, stringParam = "Pomodoro finished - take a break!")),
        ),
        AutomationRule(
            id = "suggested_watch_timer_finished_message",
            name = "Announce when the watch timer finishes",
            trigger = Trigger(TriggerType.WATCH_TIMER_FINISHED),
            actions = listOf(Action(ActionType.DISPLAY_MESSAGE, stringParam = "Watch timer's up!")),
        ),
        AutomationRule(
            id = "suggested_coding_mode_music_toggle",
            name = "Toggle music when entering Coding Mode",
            trigger = Trigger(TriggerType.ENTER_CODING_MODE),
            actions = listOf(Action(ActionType.MUSIC_CONTROL, stringParam = MusicControlCommand.PLAY_PAUSE)),
        ),
    )
}
