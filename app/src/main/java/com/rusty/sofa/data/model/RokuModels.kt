package com.rusty.sofa.data.model

import kotlinx.serialization.Serializable

@Serializable
data class RokuDevice(
    val id: String,
    val ip: String,
    val serialNumber: String = "",
    val modelName: String = "",
    val userDeviceName: String = "",
    val nickname: String = "",
) {
    val displayName: String
        get() = nickname.ifBlank { userDeviceName.ifBlank { modelName.ifBlank { ip } } }
}

@Serializable
data class RokuChannel(
    val id: String,
    val name: String,
)

enum class ConnState { CONNECTED, CONNECTING, OFFLINE }

data class RokuState(
    val device: RokuDevice? = null,
    val connState: ConnState = ConnState.OFFLINE,
    val activeAppName: String? = null,
    val isPlaying: Boolean? = null,
)

// The default channel set Movie Mode / app-launch shortcuts offer. Roku
// assigns a numeric "app ID" per channel per device; these are the IDs
// Roku itself uses for the most common channels across most devices, but
// they are not guaranteed - Settings lets the user override/add by ID.
object KnownRokuChannels {
    val DEFAULTS = listOf(
        RokuChannel("837", "YouTube"),
        RokuChannel("12", "Netflix"),
        RokuChannel("2285", "Hulu"),
        RokuChannel("291097", "Disney+"),
    )
}
