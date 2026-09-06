package com.rusty.sofa.ui.coding

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WebAsset
import androidx.compose.ui.graphics.vector.ImageVector

/** Maps a [com.rusty.sofa.data.model.CodingShortcut.icon] string to a Material icon - keeps the persisted model plain-serializable. */
fun codingIconFor(key: String): ImageVector = when (key) {
    "terminal" -> Icons.Filled.Terminal
    "code" -> Icons.Filled.Code
    "web" -> Icons.Filled.Language
    "folder" -> Icons.Filled.Folder
    "apps" -> Icons.Filled.Apps
    "chat" -> Icons.Filled.Chat
    "music" -> Icons.Filled.MusicNote
    "lock" -> Icons.Filled.Lock
    "camera" -> Icons.Filled.Camera
    "record" -> Icons.Filled.FiberManualRecord
    "clipboard" -> Icons.Filled.ContentPaste
    "emoji" -> Icons.Filled.EmojiEmotions
    "playlist" -> Icons.Filled.PlaylistPlay
    "git" -> Icons.Filled.Source
    "build" -> Icons.Filled.Build
    "test" -> Icons.Filled.BugReport
    "close" -> Icons.Filled.Close
    "refresh" -> Icons.Filled.Refresh
    "workspace" -> Icons.Filled.Dashboard
    "play" -> Icons.Filled.PlayArrow
    "next" -> Icons.Filled.SkipNext
    "previous" -> Icons.Filled.SkipPrevious
    "volume_off" -> Icons.Filled.VolumeOff
    "volume_down" -> Icons.Filled.VolumeDown
    "volume_up" -> Icons.Filled.VolumeUp
    "mic_off" -> Icons.Filled.MicOff
    "brightness_down" -> Icons.Filled.Brightness4
    "brightness_up" -> Icons.Filled.Brightness7
    "power" -> Icons.Filled.PowerSettingsNew
    "overview" -> Icons.Filled.GridView
    "sidebar" -> Icons.Filled.ViewSidebar
    "cheatsheet" -> Icons.Filled.MenuBook
    "keyboard" -> Icons.Filled.Keyboard
    "bar" -> Icons.Filled.WebAsset
    "wallpaper" -> Icons.Filled.Wallpaper
    "dark_light" -> Icons.Filled.DarkMode
    "overlay" -> Icons.Filled.Layers
    "ocr" -> Icons.Filled.DocumentScanner
    "lens" -> Icons.Filled.ImageSearch
    "translate" -> Icons.Filled.Translate
    "color_picker" -> Icons.Filled.Colorize
    else -> Icons.Filled.Apps
}
