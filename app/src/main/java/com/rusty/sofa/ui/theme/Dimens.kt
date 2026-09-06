package com.rusty.sofa.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Shared sizing constants for the Echo Show 5's panel.
 *
 * The panel is 960x480 *physical pixels* at ~195dpi (density ~1.22x, closer
 * to hdpi than mdpi) - confirmed via `adb shell wm density` against real
 * hardware. That means the actual dp canvas is roughly 787x394dp, not
 * 960x480dp: every dp value here costs ~22% more physical pixel space than
 * a naive "1dp = 1px" assumption would suggest. These values were sized
 * down from an initial pass that assumed the larger canvas and clipped
 * content (verified by screenshotting real device output) - keep that
 * ~394dp effective height in mind before growing any of these back up.
 */
object Dimens {
    val screenPadding = 8.dp
    val gapSmall = 4.dp
    val gapMedium = 8.dp
    val gapLarge = 12.dp

    // Minimum comfortable touch target on a small panel - larger than
    // Android's 48dp accessibility minimum since fingertips on a 5.5" panel
    // held at couch distance are less precise than on a handheld phone, but
    // small enough that 3-4 stacked touch targets still fit the ~394dp
    // effective screen height.
    val minTouchTarget = 52.dp
    val remoteButtonSize = 52.dp
    val bigModeButtonHeight = 68.dp
    val quickControlHeight = 56.dp
    val cardCorner = 14.dp
}
