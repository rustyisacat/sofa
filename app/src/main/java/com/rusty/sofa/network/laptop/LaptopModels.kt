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
    // Unlike RUN_SHORTCUT's fire-and-forget Popen, these two block on the
    // daemon side until `lms` actually finishes, so the HTTP response (and
    // a paired desktop notification) reflect the real outcome rather than
    // just "the request was received."
    LOAD_LM_MODEL, UNLOAD_ALL_LM_MODELS,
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
    /** http(s) cover URL from the player (Spotify etc.) - Sofa downloads it itself. */
    val artUrl: String = "",
    /** Base64 cover bytes, inlined by the daemon for local `file://` art the Echo Show can't reach. */
    val artData: String = "",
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

/** Body of GET /lmstudio/status - which of LmStudioModels.ALL's keys `lms ps` reports as currently loaded. */
@Serializable
data class LmStudioStatus(
    val loadedKeys: List<String> = emptyList(),
)

/** Body of POST /command's response - `message` carries the real stdout/stderr/error text even on failure (HTTP 500), which a plain success/fail Boolean would throw away. */
@Serializable
data class LaptopCommandResponse(
    val ok: Boolean = false,
    val message: String = "",
)

/** Payload the laptop companion daemon pushes *to* Sofa, unsolicited. */
@Serializable
data class LaptopPush(
    val kind: String, // "message" | "media" | "status" | "notification"
    val text: String = "",
    /** For "notification": the sending app's name and the notification's summary line ([text] is its body). */
    val app: String = "",
    val title: String = "",
    val media: LaptopMediaState? = null,
    val status: LaptopStatus? = null,
)
