package com.rusty.sofa.ui.coding

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.ui.graphics.vector.ImageVector

/** Maps a [com.rusty.sofa.data.model.CodingShortcut.icon] string to a Material icon - keeps the persisted model plain-serializable. */
fun codingIconFor(key: String): ImageVector = when (key) {
    "terminal" -> Icons.Filled.Terminal
    "code" -> Icons.Filled.Code
    "web" -> Icons.Filled.Language
    "folder" -> Icons.Filled.Folder
    "lock" -> Icons.Filled.Lock
    "camera" -> Icons.Filled.Camera
    "git" -> Icons.Filled.Source
    "build" -> Icons.Filled.Build
    "test" -> Icons.Filled.BugReport
    "workspace" -> Icons.Filled.Dashboard
    "volume_off" -> Icons.Filled.VolumeOff
    "volume_down" -> Icons.Filled.VolumeDown
    "volume_up" -> Icons.Filled.VolumeUp
    "power" -> Icons.Filled.PowerSettingsNew
    else -> Icons.Filled.Apps
}
