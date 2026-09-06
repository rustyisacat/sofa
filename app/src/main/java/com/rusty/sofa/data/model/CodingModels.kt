package com.rusty.sofa.data.model

import kotlinx.serialization.Serializable

/**
 * A tile in Coding Mode's grid. [shortcutKey] must match a name in the
 * laptop companion daemon's own safelist (see
 * companion/sofa_laptop_companion.py's SHORTCUTS dict) - Sofa never sends
 * arbitrary shell text, only a name the daemon already recognizes.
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
        CodingShortcut("lock", "Lock", "lock", "lock"),
        CodingShortcut("screenshot", "Screenshot", "screenshot", "camera"),
        CodingShortcut("git_status", "Git Status", "git_status", "git"),
        CodingShortcut("git_pull", "Git Pull", "git_pull", "git"),
        CodingShortcut("build", "Build", "run_build", "build"),
        CodingShortcut("test", "Test", "run_test", "test"),
        CodingShortcut("ws1", "Workspace 1", "workspace_1", "workspace"),
        CodingShortcut("ws2", "Workspace 2", "workspace_2", "workspace"),
        CodingShortcut("ws3", "Workspace 3", "workspace_3", "workspace"),
        CodingShortcut("mute", "Mute", "mute", "volume_off"),
        CodingShortcut("vol_down", "Vol -", "volume_down", "volume_down"),
        CodingShortcut("vol_up", "Vol +", "volume_up", "volume_up"),
    )
}
