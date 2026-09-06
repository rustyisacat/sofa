package com.rusty.sofa.network.laptop

import kotlinx.serialization.Serializable

enum class LaptopConnState { CONNECTED, CONNECTING, OFFLINE }

@Serializable
enum class LaptopCommand {
    LOCK, SLEEP, VOLUME_UP, VOLUME_DOWN, SET_VOLUME, MUTE, UNMUTE,
    PLAY_PAUSE, PREVIOUS, NEXT, OPEN_CALCULATOR, OPEN_APP, DISPLAY_MESSAGE,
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

/** Payload the laptop companion daemon pushes *to* Sofa, unsolicited. */
@Serializable
data class LaptopPush(
    val kind: String, // "message" | "media" | "status" | "notification"
    val text: String = "",
    val media: LaptopMediaState? = null,
    val status: LaptopStatus? = null,
)
