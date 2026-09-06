package com.rusty.sofa.data.model

import kotlinx.serialization.Serializable

/**
 * A tile in Coding Mode's grid. [shortcutKey] must match a name in the
 * laptop companion daemon's own safelist (see
 * companion/sofa_laptop_companion.py's DEFAULT_SHORTCUTS dict) - Sofa never
 * sends arbitrary shell text, only a name the daemon already recognizes.
 * [category] is purely a display grouping - added after [id]/[label]/
 * [shortcutKey]/[icon] already existed, so it defaults for any shortcut
 * persisted before this field existed.
 */
@Serializable
data class CodingShortcut(
    val id: String,
    val label: String,
    val shortcutKey: String,
    val icon: String = "terminal",
    val category: String = "Custom",
)

/** Default hotkey grid, matched to the daemon's built-in shortcut set - editable in Settings > Coding. */
object DefaultCodingShortcuts {
    private const val APPS = "Apps"
    private const val SYSTEM = "System"
    private const val DEV = "Dev"
    private const val WORKSPACES = "Workspaces"
    private const val MEDIA = "Media & Audio"

    val LIST = listOf(
        CodingShortcut("terminal", "Terminal", "open_terminal", "terminal", APPS),
        CodingShortcut("editor", "Editor", "open_editor", "code", APPS),
        CodingShortcut("browser", "Browser", "open_browser", "web", APPS),
        CodingShortcut("files", "Files", "open_files", "folder", APPS),
        CodingShortcut("launcher", "Launcher", "app_launcher", "apps", APPS),
        CodingShortcut("discord", "Discord", "open_discord", "chat", APPS),
        CodingShortcut("spotify", "Spotify", "open_spotify", "music", APPS),

        CodingShortcut("lock", "Lock", "lock", "lock", SYSTEM),
        CodingShortcut("screenshot", "Screenshot", "screenshot", "camera", SYSTEM),
        CodingShortcut("record", "Record", "record_toggle", "record", SYSTEM),
        CodingShortcut("clipboard", "Clipboard", "clipboard_history", "clipboard", SYSTEM),
        CodingShortcut("emoji", "Emoji", "emoji_picker", "emoji", SYSTEM),
        CodingShortcut("sleep", "Sleep", "sleep", "power", SYSTEM),
        CodingShortcut("power_menu", "Power Menu", "power_menu", "power", SYSTEM),

        CodingShortcut("build", "Build", "run_build", "build", DEV),
        CodingShortcut("test", "Test", "run_test", "test", DEV),
        CodingShortcut("kill_window", "Kill Window", "kill_window", "close", DEV),
        CodingShortcut("reload_hypr", "Reload Hypr", "reload_hypr", "refresh", DEV),
        CodingShortcut("reload_quickshell", "Reload Shell", "reload_quickshell", "refresh", DEV),

        CodingShortcut("ws1", "Workspace 1", "workspace_1", "workspace", WORKSPACES),
        CodingShortcut("ws2", "Workspace 2", "workspace_2", "workspace", WORKSPACES),
        CodingShortcut("ws3", "Workspace 3", "workspace_3", "workspace", WORKSPACES),
        CodingShortcut("ws4", "Workspace 4", "workspace_4", "workspace", WORKSPACES),
        CodingShortcut("ws5", "Workspace 5", "workspace_5", "workspace", WORKSPACES),
        CodingShortcut("ws6", "Workspace 6", "workspace_6", "workspace", WORKSPACES),
        CodingShortcut("ws7", "Workspace 7", "workspace_7", "workspace", WORKSPACES),
        CodingShortcut("ws8", "Workspace 8", "workspace_8", "workspace", WORKSPACES),
        CodingShortcut("ws9", "Workspace 9", "workspace_9", "workspace", WORKSPACES),
        CodingShortcut("ws10", "Workspace 10", "workspace_10", "workspace", WORKSPACES),

        CodingShortcut("play_playlist", "Playlist", "play_playlist", "playlist", MEDIA),
        CodingShortcut("play_pause", "Play/Pause", "play_pause", "play", MEDIA),
        CodingShortcut("next_track", "Next Track", "next_track", "next", MEDIA),
        CodingShortcut("previous_track", "Prev Track", "previous_track", "previous", MEDIA),
        CodingShortcut("mute", "Mute", "mute", "volume_off", MEDIA),
        CodingShortcut("vol_down", "Vol -", "volume_down", "volume_down", MEDIA),
        CodingShortcut("vol_up", "Vol +", "volume_up", "volume_up", MEDIA),
        CodingShortcut("mic_mute", "Mic Mute", "mic_mute", "mic_off", MEDIA),
        CodingShortcut("brightness_down", "Bright -", "brightness_down", "brightness_down", MEDIA),
        CodingShortcut("brightness_up", "Bright +", "brightness_up", "brightness_up", MEDIA),
    )

    /** Display order for categories - LIST's own order already matches this, but user-added "Custom" ones sort last. */
    val CATEGORY_ORDER = listOf(APPS, SYSTEM, DEV, WORKSPACES, MEDIA, "Custom")
}
