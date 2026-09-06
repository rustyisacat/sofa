package com.rusty.sofa.data.model

import kotlinx.serialization.Serializable

/**
 * A tile in Coding Mode's grid. [shortcutKey] must match a name in the
 * laptop companion daemon's own safelist (see
 * companion/sofa_laptop_companion.py's DEFAULT_SHORTCUTS dict) - Sofa never
 * sends arbitrary shell text, only a name the daemon already recognizes.
 */
@Serializable
data class CodingShortcut(
    val id: String,
    val label: String,
    val shortcutKey: String,
    val icon: String = "terminal",
)

/** Default hotkey grid, matched to the daemon's built-in shortcut set - editable in Settings > Coding. */
object DefaultCodingShortcuts {
    val LIST = listOf(
        CodingShortcut("terminal", "Terminal", "open_terminal", "terminal"),
        CodingShortcut("editor", "Editor", "open_editor", "code"),
        CodingShortcut("browser", "Browser", "open_browser", "web"),
        CodingShortcut("files", "Files", "open_files", "folder"),
        CodingShortcut("launcher", "Launcher", "app_launcher", "apps"),
        CodingShortcut("discord", "Discord", "open_discord", "chat"),
        CodingShortcut("spotify", "Spotify", "open_spotify", "music"),
        CodingShortcut("lock", "Lock", "lock", "lock"),
        CodingShortcut("screenshot", "Screenshot", "screenshot", "camera"),
        CodingShortcut("record", "Record", "record_toggle", "record"),
        CodingShortcut("build", "Build", "run_build", "build"),
        CodingShortcut("test", "Test", "run_test", "test"),
        CodingShortcut("kill_window", "Kill Window", "kill_window", "close"),
        CodingShortcut("reload_hypr", "Reload Hypr", "reload_hypr", "refresh"),
        CodingShortcut("reload_quickshell", "Reload Shell", "reload_quickshell", "refresh"),
        CodingShortcut("clipboard", "Clipboard", "clipboard_history", "clipboard"),
        CodingShortcut("emoji", "Emoji", "emoji_picker", "emoji"),
        CodingShortcut("ws1", "Workspace 1", "workspace_1", "workspace"),
        CodingShortcut("ws2", "Workspace 2", "workspace_2", "workspace"),
        CodingShortcut("ws3", "Workspace 3", "workspace_3", "workspace"),
        CodingShortcut("ws4", "Workspace 4", "workspace_4", "workspace"),
        CodingShortcut("ws5", "Workspace 5", "workspace_5", "workspace"),
        CodingShortcut("ws6", "Workspace 6", "workspace_6", "workspace"),
        CodingShortcut("ws7", "Workspace 7", "workspace_7", "workspace"),
        CodingShortcut("ws8", "Workspace 8", "workspace_8", "workspace"),
        CodingShortcut("ws9", "Workspace 9", "workspace_9", "workspace"),
        CodingShortcut("ws10", "Workspace 10", "workspace_10", "workspace"),
        CodingShortcut("play_playlist", "Playlist", "play_playlist", "playlist"),
        CodingShortcut("play_pause", "Play/Pause", "play_pause", "play"),
        CodingShortcut("next_track", "Next Track", "next_track", "next"),
        CodingShortcut("previous_track", "Prev Track", "previous_track", "previous"),
        CodingShortcut("mute", "Mute", "mute", "volume_off"),
        CodingShortcut("vol_down", "Vol -", "volume_down", "volume_down"),
        CodingShortcut("vol_up", "Vol +", "volume_up", "volume_up"),
        CodingShortcut("mic_mute", "Mic Mute", "mic_mute", "mic_off"),
        CodingShortcut("brightness_down", "Bright -", "brightness_down", "brightness_down"),
        CodingShortcut("brightness_up", "Bright +", "brightness_up", "brightness_up"),
        CodingShortcut("sleep", "Sleep", "sleep", "power"),
        CodingShortcut("power_menu", "Power Menu", "power_menu", "power"),
    )
}
