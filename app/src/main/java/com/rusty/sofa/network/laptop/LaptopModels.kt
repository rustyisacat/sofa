package com.rusty.sofa.network.laptop

import kotlinx.serialization.Serializable

enum class LaptopConnState { CONNECTED, CONNECTING, OFFLINE }

@Serializable
enum class LaptopCommand {
    LOCK, SLEEP, VOLUME_UP, VOLUME_DOWN, SET_VOLUME, MUTE, UNMUTE,
    PLAY_PAUSE, PREVIOUS, NEXT, OPEN_CALCULATOR, OPEN_APP, DISPLAY_MESSAGE,
    // Coding Mode's hotkeys all funnel through one command: the daemon owns
    // a named, server-side safelist of shortcuts (see
    // companion/sofa_laptop_companion.py's SHORTCUTS dict / shortcuts.json)
    // rather than Sofa being able to ask the laptop to run arbitrary shell
    // text - the app only ever sends a shortcut *name*.
    RUN_SHORTCUT,
}

@Serializable
data class LaptopCommandRequest(
    val command: LaptopCommand,
    val intArg: Int = 0,
    val stringArg: String = "",
)

@Serializable
data class LaptopMediaState(
    val track: String = "",
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = false,
)

@Serializable
data class LaptopStatus(
    val online: Boolean = false,
    val volumePercent: Int = 0,
    val muted: Boolean = false,
    val media: LaptopMediaState = LaptopMediaState(),
    val hostname: String = "",
)

/** One entry from the daemon's server-side shortcut safelist (GET /shortcuts). */
@Serializable
data class LaptopShortcut(
    val key: String,
    val label: String,
    /** One of Sofa's fixed icon keys (see ui/coding/CodingIcons.kt) - shortcuts created via the desktop sofa_shortcut_manager.py carry a real guess, anything else defaults to "terminal" server-side. */
    val icon: String = "terminal",
)

/** Payload the laptop companion daemon pushes *to* Sofa, unsolicited. */
@Serializable
data class LaptopPush(
    val kind: String, // "message" | "media" | "status" | "notification"
    val text: String = "",
    val media: LaptopMediaState? = null,
    val status: LaptopStatus? = null,
)
