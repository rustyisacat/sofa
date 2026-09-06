package com.rusty.sofa.ui.theme

import androidx.compose.ui.unit.dp

/** Shared sizing constants tuned for a 960x480 touch panel viewed up close from a couch/desk. */
object Dimens {
    val screenPadding = 12.dp
    val gapSmall = 6.dp
    val gapMedium = 10.dp
    val gapLarge = 16.dp

    // Minimum comfortable touch target on a small panel - larger than
    // Android's 48dp accessibility minimum since fingertips on a 5.5" panel
    // held at couch distance are less precise than on a handheld phone.
    val minTouchTarget = 56.dp
    val remoteButtonSize = 60.dp
    val bigModeButtonHeight = 96.dp
    val quickControlHeight = 64.dp
    val cardCorner = 16.dp
}
