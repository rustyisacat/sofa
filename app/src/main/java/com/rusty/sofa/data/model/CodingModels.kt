package com.rusty.sofa.data.model

import kotlinx.serialization.Serializable

/**
 * A tile in Coding Mode's Stream-Deck-style grid. [shortcutKey] must match
 * a name in the laptop companion daemon's own safelist (see
 * companion/sofa_laptop_companion.py's DEFAULT_SHORTCUTS dict) - Sofa never
 * sends arbitrary shell text, only a name the daemon already recognizes.
 *
 * [page]/[slot] place the tile in the fixed grid (see [CodingGrid]) -
 * [slot] is 0-based within a page, row-major. [hidden] shortcuts stay in
 * the saved list (so their placement/customization isn't lost) but don't
 * render in the grid and don't occupy their slot - "hide" is meant to be
 * reversible from Settings, unlike delete.
 */
@Serializable
data class CodingShortcut(
    val id: String,
    val label: String,
    val shortcutKey: String,
    val icon: String = "terminal",
    val category: String = "Custom",
    val page: Int = 0,
    val slot: Int = 0,
    val hidden: Boolean = false,
)

/**
 * Coding Mode's selectable grid densities - user-chosen in Settings > Coding
 * (persisted as [com.rusty.sofa.data.model.AppSettings.codingLayoutMode]),
 * "however many quick actions per row, arrow keys to go page to page" per
 * the original request, with three fixed density presets rather than an
 * arbitrary column count to keep every tile comfortably tappable.
 */
enum class CodingLayoutMode(val columns: Int, val rows: Int, val pageCount: Int, val displayName: String) {
    COMPACT(columns = 4, rows = 2, pageCount = 5, displayName = "Compact (8/page)"),
    MEDIUM(columns = 4, rows = 3, pageCount = 4, displayName = "Medium (12/page)"),
    DENSE(columns = 6, rows = 3, pageCount = 3, displayName = "Dense (18/page)"),
    ;

    val pageSize: Int get() = columns * rows

    companion object {
        val DEFAULT = DENSE

        fun fromName(name: String): CodingLayoutMode = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * First (page, slot) not occupied by any *visible* shortcut under this
 * layout, scanning page-major then row-major - hidden shortcuts don't
 * count as occupying their last position, so unhiding one always has to
 * find a fresh empty slot via this rather than trusting its stored
 * page/slot. Returns null if the whole grid is full.
 */
fun CodingLayoutMode.firstEmptySlot(visible: List<CodingShortcut>): Pair<Int, Int>? {
    val occupied = visible.map { it.page to it.slot }.toSet()
    for (page in 0 until pageCount) {
        for (slot in 0 until pageSize) {
            if (page to slot !in occupied) return page to slot
        }
    }
    return null
}

/** Default hotkey grid, matched to the daemon's built-in shortcut set - editable in Settings > Coding. */
object DefaultCodingShortcuts {
    private const val APPS = "Apps"
    private const val SYSTEM = "System"
    private const val DEV = "Dev"
    private const val WORKSPACES = "Workspaces"
    private const val MEDIA = "Media & Audio"
    private const val SHELL_UI = "Shell UI"
    private const val CAPTURE = "Capture"

    /** Display order for categories - only used by the "add hotkey" picker grouping, not the grid itself anymore. */
    val CATEGORY_ORDER = listOf(APPS, SYSTEM, DEV, WORKSPACES, MEDIA, SHELL_UI, CAPTURE, "Custom")

    private val UNPLACED = listOf(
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
        // "sofa:" keys never go to the laptop - CodingViewModel.run() handles
        // them locally against the Echo Show's own screen.
        CodingShortcut("echo_bright_down", "Echo Bright −", "sofa:brightness_down", "brightness_down", MEDIA),
        CodingShortcut("echo_bright_up", "Echo Bright +", "sofa:brightness_up", "brightness_up", MEDIA),

        CodingShortcut("overview", "Overview", "overview_toggle", "overview", SHELL_UI),
        CodingShortcut("sidebar_left", "Left Sidebar", "sidebar_left_toggle", "sidebar", SHELL_UI),
        CodingShortcut("sidebar_right", "Right Sidebar", "sidebar_right_toggle", "sidebar", SHELL_UI),
        CodingShortcut("cheatsheet", "Cheatsheet", "cheatsheet_toggle", "cheatsheet", SHELL_UI),
        CodingShortcut("osk", "Keyboard", "osk_toggle", "keyboard", SHELL_UI),
        CodingShortcut("bar", "Bar", "bar_toggle", "bar", SHELL_UI),
        CodingShortcut("wallpaper", "Wallpaper", "wallpaper_selector", "wallpaper", SHELL_UI),
        CodingShortcut("dark_light", "Dark/Light", "toggle_dark_light", "dark_light", SHELL_UI),
        CodingShortcut("overlay", "Overlay", "widget_overlay", "overlay", SHELL_UI),

        CodingShortcut("ocr", "OCR", "region_ocr", "ocr", CAPTURE),
        CodingShortcut("lens", "Lens", "google_lens", "lens", CAPTURE),
        CodingShortcut("translate", "Translate", "screen_translate", "translate", CAPTURE),
        CodingShortcut("color_picker", "Color Picker", "color_picker", "color_picker", CAPTURE),
    )

    /** [UNPLACED] laid into the default (DENSE) grid row-major, in list order, starting at page 0 slot 0. */
    val LIST: List<CodingShortcut> = UNPLACED.mapIndexed { index, shortcut ->
        shortcut.copy(page = index / CodingLayoutMode.DEFAULT.pageSize, slot = index % CodingLayoutMode.DEFAULT.pageSize)
    }
}
