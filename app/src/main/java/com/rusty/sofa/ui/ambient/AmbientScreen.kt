package com.rusty.sofa.ui.ambient

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.ui.theme.SofaColors
import com.rusty.sofa.weather.weatherCodeLabel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A screensaver, not a screen with controls - there is exactly one
 * interaction: tap anywhere to leave. Everything else (auto-entry after
 * the configured idle timeout, exit routing back to Home) lives in
 * SofaNavHost, which is the only place that can see both the idle timer
 * and the nav back stack at once.
 *
 * Deliberately built from Sofa's own established typography/color tokens
 * (SofaTypography's already-tuned displayLarge, MaterialTheme.colorScheme)
 * rather than inventing new ad hoc sizes and colors for this one screen -
 * a first pass that did that (96sp raw text, a big animated gradient blob)
 * looked amateurish rather than premium. Scaling the existing displayLarge
 * style up, instead of replacing it, keeps the same tuned letter-spacing
 * ratio that makes it read as a real clock rather than "big system font."
 */
@Composable
fun AmbientScreen(viewModel: AmbientViewModel, onExit: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    // One small, restrained bit of motion - a slow breathing fade on the
    // clock itself - so the screen reads as "alive" without resorting to
    // a big animated background effect. 10s is slow enough to be restful,
    // not distracting, for something meant to sit there for a while.
    val infiniteTransition = rememberInfiniteTransition(label = "ambient-breathe")
    val clockAlpha by infiniteTransition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(5000, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
        label = "clock-alpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onExit),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(Dimens.screenPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val clockFmt = if (state.settings.clockFormat == "H24") "HH:mm" else "h:mm a"
            Text(
                SimpleDateFormat(clockFmt, Locale.getDefault()).format(now),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 80.sp, lineHeight = 84.sp, letterSpacing = (-1.5).sp),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = clockAlpha),
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            Text(
                SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val weather = state.weather
            if (weather != null) {
                Spacer(Modifier.height(Dimens.gapLarge))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                    Icon(
                        ambientWeatherIconFor(weather.conditionCode),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.height(20.dp),
                    )
                    val temp = if (state.settings.tempUnit == "C") "${weather.tempC.toInt()}°C" else "${weather.tempF.toInt()}°F"
                    Text(
                        "$temp · ${weatherCodeLabel(weather.conditionCode)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state.nowPlaying != null,
            enter = fadeIn(tween(600)),
            exit = fadeOut(tween(600)),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Dimens.gapLarge * 2),
        ) {
            val nowPlaying = state.nowPlaying
            if (nowPlaying != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = SofaColors.current.faintText, modifier = Modifier.height(16.dp))
                    Text(
                        "${nowPlaying.title}${if (nowPlaying.artist.isNotBlank()) " — ${nowPlaying.artist}" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SofaColors.current.faintText,
                    )
                }
            }
        }
    }
}

private fun ambientWeatherIconFor(code: Int): ImageVector = when (code) {
    0 -> Icons.Filled.WbSunny
    1, 2 -> Icons.Filled.CloudQueue
    3 -> Icons.Filled.Cloud
    45, 48 -> Icons.Filled.CloudQueue
    51, 53, 55, 61, 63, 65, 80, 81, 82 -> Icons.Filled.Grain
    71, 73, 75, 77 -> Icons.Filled.Cloud
    95, 96, 99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.WbSunny
}
