package com.rusty.sofa.data.model

import kotlinx.serialization.Serializable

enum class SofaMode { HOME, SCHOOL, TV, CODING, AMBIENT }

enum class ThemeMode { DARK, LIGHT, NIGHT }

enum class ClockFormat { H24, H12 }

enum class TempUnit { F, C }

@Serializable
data class AppSettings(
    val themeMode: String = ThemeMode.DARK.name,
    val defaultMode: String = SofaMode.HOME.name,
    val clockFormat: String = ClockFormat.H12.name,
    val tempUnit: String = TempUnit.F.name,
    val notificationsEnabled: Boolean = true,
    val inactivityTimeoutSeconds: Int = 120,
    val autoDimEnabled: Boolean = true,
    // Separate from autoDimEnabled - that's the brightness-dim automation
    // rule, this is the Ambient Mode screensaver auto-entry from Home.
    // Someone who mainly uses Sofa for quick hotkey taps (e.g. Coding
    // Mode) doesn't want a stray idle stretch on Home to leave Ambient
    // sitting there, requiring an extra tap to dismiss before the next
    // real tap lands.
    val ambientModeEnabled: Boolean = true,
    // Master switch for forwarding the laptop's desktop notifications to Sofa
    // (the daemon's own allow/block list lives in notifications.json on the laptop).
    val laptopNotificationsEnabled: Boolean = true,
    // A bright static album cover sitting in the same spot for hours is what
    // wears a panel unevenly - after this many minutes with no touches
    // Ambient drops the art (and its backdrop) back to the plain clock
    // layout. 0 = never.
    val ambientArtTimeoutMinutes: Int = 25,
    val nightModeStartMinute: Int = 22 * 60,
    val nightModeEndMinute: Int = 7 * 60,
    val weatherLat: Double? = null,
    val weatherLon: Double? = null,
    val weatherLocationLabel: String = "",
    val codingLayoutMode: String = CodingLayoutMode.DEFAULT.name,
    // Android has no API for a normal app to read the currently-connected
    // network's password (removed in API 26+) - entered once here instead,
    // used only to render a WIFI: QR code on Home for guests to scan.
    val wifiSsid: String = "",
    val wifiPassword: String = "",
    // Free-text reminder of what each LM Studio model is for, keyed by the
    // model's laptop-daemon shortcut key (see ui/lmstudio/LmStudioModels.kt) -
    // purely a Sofa-side note, never sent to the laptop.
    val lmStudioNotes: Map<String, String> = emptyMap(),
    // Which Home cards are shown/hidden, where, and how big - see HomeLayout.
    val homeLayout: HomeLayout = HomeLayout(),
)

@Serializable
data class LaptopConfig(
    val host: String = "",
    val port: Int = 8765,
    val pairingToken: String = "",
    val paired: Boolean = false,
)

@Serializable
data class WatchTimerConfig(
    val lastPresetMinutes: Int = 30,
)

@Serializable
data class TvSettings(
    val defaultVolume: Int = 50,
    val seekSecondsPerTap: Int = 10,
    val defaultStreamingChannelId: String = "",
    val watchTimerDefaultMinutes: Int = 30,
    /** Roku app ids to show in TV Mode's quick-launch "Apps" list, in this order - empty means show everything. */
    val favoriteChannelIds: List<String> = emptyList(),
)

@Serializable
data class MovieModeConfig(
    val rokuDeviceId: String = "",
    val channelId: String = "",
    val volume: Int = 50,
    val brightness: Int = 30,
    val watchTimerMinutes: Int = 0,
)

@Serializable
data class ReminderSettings(
    val studyBreaksEnabled: Boolean = true,
    val assignmentsEnabled: Boolean = true,
    val stretchEnabled: Boolean = false,
    val stretchIntervalMinutes: Int = 45,
    val waterEnabled: Boolean = false,
    val waterIntervalMinutes: Int = 60,
    val customEnabled: Boolean = true,
)
