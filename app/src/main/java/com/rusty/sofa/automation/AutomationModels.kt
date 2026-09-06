package com.rusty.sofa.automation

import com.rusty.sofa.network.laptop.LaptopCommand
import com.rusty.sofa.network.roku.RokuKeys
import kotlinx.serialization.Serializable

@Serializable
enum class TriggerType {
    TIME_OF_DAY, ENTER_SCHOOL_MODE, ENTER_TV_MODE, ENTER_CODING_MODE, POMODORO_FINISHED,
    STUDY_STARTED, STUDY_FINISHED, WATCH_TIMER_FINISHED, INACTIVITY, MANUAL, ASSIGNMENT_DUE_SOON,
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
 * toggle/delete-able once they exist). Every action here sets an absolute
 * state (a specific brightness level, a specific Roku key, a fixed message)
 * rather than toggling - the one exception is "Toggle music when entering
 * Coding Mode", which is labeled honestly as a toggle rather than implying
 * guaranteed pause, since MusicController.playPause() only flips whatever
 * state music was already in.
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
        AutomationRule(
            id = "suggested_tv_mode_roku_home",
            name = "Go to Roku Home when entering TV Mode",
            trigger = Trigger(TriggerType.ENTER_TV_MODE),
            actions = listOf(Action(ActionType.ROKU_COMMAND, stringParam = RokuKeys.HOME)),
        ),
        AutomationRule(
            id = "suggested_tv_mode_dim_screen",
            name = "Dim the screen for TV Mode",
            trigger = Trigger(TriggerType.ENTER_TV_MODE),
            actions = listOf(Action(ActionType.CHANGE_BRIGHTNESS, intParam = 30)),
        ),
        AutomationRule(
            id = "suggested_school_mode_announce",
            name = "Announce entering School Mode",
            trigger = Trigger(TriggerType.ENTER_SCHOOL_MODE),
            actions = listOf(Action(ActionType.DISPLAY_MESSAGE, stringParam = "Study time - let's get focused.")),
        ),
        AutomationRule(
            id = "suggested_study_finished_lock_laptop",
            name = "Lock the laptop when you finish studying",
            trigger = Trigger(TriggerType.STUDY_FINISHED),
            actions = listOf(Action(ActionType.LAPTOP_COMMAND, stringParam = LaptopCommand.LOCK.name)),
        ),
        AutomationRule(
            id = "suggested_pomodoro_finished_laptop_message",
            name = "Notify the laptop when a Pomodoro finishes",
            trigger = Trigger(TriggerType.POMODORO_FINISHED),
            actions = listOf(Action(ActionType.SEND_LAPTOP_MESSAGE, stringParam = "Pomodoro finished - take a break!")),
        ),
        AutomationRule(
            id = "suggested_assignment_due_soon_message",
            name = "Announce when an assignment is due soon",
            trigger = Trigger(TriggerType.ASSIGNMENT_DUE_SOON),
            actions = listOf(Action(ActionType.DISPLAY_MESSAGE, stringParam = "An assignment is due soon!")),
        ),
        AutomationRule(
            id = "suggested_inactivity_dim_screen",
            name = "Dim the screen when inactive",
            trigger = Trigger(TriggerType.INACTIVITY),
            actions = listOf(Action(ActionType.CHANGE_BRIGHTNESS, intParam = 20)),
        ),
    )
}
