package com.rusty.sofa.ui.ambient

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rusty.sofa.data.model.AppSettings
import com.rusty.sofa.notifications.Notice
import com.rusty.sofa.timer.TimerRunState
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.ui.theme.SofaColors
import com.rusty.sofa.weather.HourlyForecast
import com.rusty.sofa.weather.weatherCodeLabel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * The screensaver: one interaction only - tap anywhere to leave (auto-entry
 * and exit routing live in SofaNavHost, the only place that can see both the
 * idle timer and the back stack).
 *
 * Built from Sofa's own type/colour tokens (a v1 with raw sizes and a big
 * animated glow was rejected as looking amateurish) - everything here is
 * restrained: the "wow" is the album-art backdrop while music plays, the
 * rest is small, slow, and quiet. Because it's meant to sit lit for hours:
 *  - content drifts a few dp every minute (burn-in / uneven-wear protection),
 *  - it dims itself during the configured night hours,
 *  - the clock crossfades on the minute instead of snapping.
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

    val night = isNight(now, state.settings)
    val nightDim by animateFloatAsState(if (night) 0.55f else 1f, tween(4000), label = "night-dim")

    var driftIndex by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            driftIndex = (driftIndex + 1) % DRIFT.size
        }
    }
    val driftX by animateDpAsState(DRIFT[driftIndex].first.dp, tween(20_000), label = "drift-x")
    val driftY by animateDpAsState(DRIFT[driftIndex].second.dp, tween(20_000), label = "drift-y")

    // After a long stretch with no touches the album art (and its backdrop)
    // goes away - a bright static cover in one spot for hours is exactly
    // what wears a panel unevenly. Touching Sofa resets the idle clock, so
    // the art is back next time Ambient comes up.
    var idleMillis by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            idleMillis = viewModel.idleMillis()
            delay(10_000)
        }
    }
    val showArt = shouldShowArt(idleMillis, state.settings.ambientArtTimeoutMinutes)
    val art = if (showArt) state.nowPlaying?.art else null
    val hour = Calendar.getInstance().apply { time = now }.get(Calendar.HOUR_OF_DAY)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onExit),
    ) {
        Backdrop(art = art, hour = hour, nightDim = nightDim)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = nightDim }
                .offset(driftX, driftY)
                .padding(horizontal = 40.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            val nowPlaying = state.nowPlaying
            Crossfade(targetState = nowPlaying != null && showArt, animationSpec = tween(2500), label = "ambient-layout") { musicLayout ->
            if (nowPlaying != null && musicLayout) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                        ClockBlock(now, state.settings, fontSize = 64.sp, align = Alignment.Start)
                        Spacer(Modifier.height(Dimens.gapLarge))
                        InfoBlock(state, now, align = Alignment.Start, showForecast = false)
                    }
                    ArtBlock(nowPlaying.title, nowPlaying.artist, nowPlaying.art)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ClockBlock(now, state.settings, fontSize = 92.sp, align = Alignment.CenterHorizontally)
                    Spacer(Modifier.height(Dimens.gapLarge))
                    InfoBlock(state, now, align = Alignment.CenterHorizontally, showForecast = true)
                    if (nowPlaying != null) {
                        // Art has timed out - keep just a faint hint of what's playing.
                        Spacer(Modifier.height(Dimens.gapMedium))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = SofaColors.current.faintText, modifier = Modifier.size(14.dp))
                            Text(
                                nowPlaying.title + if (nowPlaying.artist.isNotBlank()) " — ${nowPlaying.artist}" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = SofaColors.current.faintText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            }
        }

        NoticeOverlay(state.notices, modifier = Modifier.graphicsLayer { alpha = nightDim })
    }
}

/** Slow offsets (dp) the content wanders between, one step per minute. */
private val DRIFT = listOf(0 to 0, 14 to -8, -12 to 8, 8 to 12, -14 to -6, 0 to 6)

/** Art stays until [timeoutMinutes] of no touches; 0 (or less) means never hide it. */
internal fun shouldShowArt(idleMillis: Long, timeoutMinutes: Int): Boolean =
    timeoutMinutes <= 0 || idleMillis < timeoutMinutes * 60_000L

private fun isNight(now: Date, settings: AppSettings): Boolean {
    val cal = Calendar.getInstance().apply { time = now }
    val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val start = settings.nightModeStartMinute
    val end = settings.nightModeEndMinute
    return if (start > end) minute >= start || minute < end else minute in start until end
}

// ---------------------------------------------------------------------------
// Backdrop
// ---------------------------------------------------------------------------

@Composable
private fun Backdrop(art: Bitmap?, hour: Int, nightDim: Float) {
    val background = MaterialTheme.colorScheme.background
    Crossfade(targetState = art, animationSpec = tween(1500), label = "ambient-backdrop") { current ->
        if (current != null) {
            // A 32px copy scaled up with bilinear filtering is a cheap,
            // dependency-free blur that works on every Android version
            // (Modifier.blur needs API 31+).
            val blurred = remember(current) { Bitmap.createScaledBitmap(current, 32, 32, true).asImageBitmap() }
            val tint = remember(current) { dominantColor(current) }
            Box(Modifier.fillMaxSize()) {
                Image(
                    bitmap = blurred,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Low,
                    modifier = Modifier.fillMaxSize().alpha(0.55f * nightDim),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.radialGradient(listOf(tint.copy(alpha = 0.22f * nightDim), Color.Transparent)),
                    ),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(background.copy(alpha = 0.50f), background.copy(alpha = 0.86f))),
                    ),
                )
            }
        } else {
            // No art backdrop (no music, or the art timed out): slow drifting
            // colour, hue following the time of day - never a static image.
            val tones = when (hour) {
                in 5..8 -> listOf(SofaColors.current.warn, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary)
                in 9..16 -> listOf(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                in 17..20 -> listOf(MaterialTheme.colorScheme.primary, SofaColors.current.warn, MaterialTheme.colorScheme.secondary)
                else -> listOf(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
            }
            DriftingGlow(tones, nightDim)
        }
    }
}

/**
 * A few huge, very soft colour blobs wandering slowly around the screen on
 * out-of-sync loops of roughly 70-120 seconds. Deliberately restrained
 * (low alpha, no hard edges, nothing that reads as an animation) - it's
 * there so a screen that sits lit all night keeps moving instead of holding
 * one image. Time is sampled ~4x/sec rather than every frame: at this speed
 * the eye can't tell, and it keeps an always-on panel cool.
 */
@Composable
private fun DriftingGlow(tones: List<Color>, nightDim: Float) {
    var seconds by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (true) {
            seconds = (System.nanoTime() - start) / 1_000_000_000f
            delay(250)
        }
    }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val t = seconds // read here so only drawing (not composition) re-runs
        val twoPi = (2 * Math.PI).toFloat()
        tones.forEachIndexed { i, tone ->
            val phase = i * 2.1f
            val cx = size.width * (0.5f + 0.36f * kotlin.math.sin(t * twoPi / 165f * (1f + 0.23f * i) + phase))
            val cy = size.height * (0.5f + 0.32f * kotlin.math.cos(t * twoPi / 210f * (1f + 0.17f * i) + phase * 1.3f))
            val radius = size.minDimension * (0.78f + 0.12f * kotlin.math.sin(t * twoPi / 115f + phase))
            val center = androidx.compose.ui.geometry.Offset(cx, cy)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tone.copy(alpha = 0.15f * nightDim), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
    }
}

private fun dominantColor(bitmap: Bitmap): Color {
    val average = Bitmap.createScaledBitmap(bitmap, 1, 1, true).getPixel(0, 0)
    return Color(average)
}

// ---------------------------------------------------------------------------
// Content blocks
// ---------------------------------------------------------------------------

@Composable
private fun ClockBlock(now: Date, settings: AppSettings, fontSize: androidx.compose.ui.unit.TextUnit, align: Alignment.Horizontal) {
    val clockFmt = if (settings.clockFormat == "H24") "HH:mm" else "h:mm a"
    val time = SimpleDateFormat(clockFmt, Locale.getDefault()).format(now)
    Column(horizontalAlignment = align) {
        // Crossfades when the minute changes rather than snapping.
        AnimatedContent(
            targetState = time,
            transitionSpec = { fadeIn(tween(900)) togetherWith fadeOut(tween(600)) },
            label = "ambient-clock",
        ) { text ->
            Text(
                text,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = fontSize, lineHeight = fontSize * 1.05f, letterSpacing = (-1.5).sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                softWrap = false,
            )
        }
        Text(
            SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoBlock(state: AmbientUiState, now: Date, align: Alignment.Horizontal, showForecast: Boolean) {
    val weather = state.weather
    val celsius = state.settings.tempUnit == "C"
    Column(horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        if (weather != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                Icon(ambientWeatherIconFor(weather.conditionCode), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                val temp = if (celsius) "${weather.tempC.toInt()}°C" else "${weather.tempF.toInt()}°F"
                Text("$temp · ${weatherCodeLabel(weather.conditionCode)}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }
            if (showForecast && state.forecast.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    state.forecast.take(6).forEach { AmbientForecastChip(it, celsius) }
                }
            }
        }
        val timer = state.timer
        if (timer.runState == TimerRunState.RUNNING) {
            val remaining = ((timer.endsAtEpochMillis - now.time) / 1000).coerceAtLeast(0)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    (timer.label.ifBlank { "Timer" }) + " · %d:%02d left".format(remaining / 60, remaining % 60),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun AmbientForecastChip(hourly: HourlyForecast, celsius: Boolean) {
    val label = when (hourly.hour) {
        0 -> "12A"
        12 -> "12P"
        in 1..11 -> "${hourly.hour}A"
        else -> "${hourly.hour - 12}P"
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SofaColors.current.faintText)
        Icon(ambientWeatherIconFor(hourly.conditionCode), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.8f), modifier = Modifier.size(18.dp).padding(vertical = 2.dp))
        Text(
            if (celsius) "${hourly.tempC.toInt()}°" else "${hourly.tempF.toInt()}°",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ArtBlock(title: String, artist: String, art: Bitmap?) {
    val shape = RoundedCornerShape(18.dp)
    val image = remember(art) { art?.asImageBitmap() }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(210.dp)) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = "Album art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(190.dp).clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            )
        } else {
            Box(
                Modifier.size(190.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
            }
        }
        Spacer(Modifier.height(Dimens.gapMedium))
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (artist.isNotBlank()) {
            Text(artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

// ---------------------------------------------------------------------------
// Notifications
// ---------------------------------------------------------------------------

private const val NOTICE_SHOWN_MILLIS = 25_000L

@Composable
private fun androidx.compose.foundation.layout.BoxScope.NoticeOverlay(notices: List<Notice>, modifier: Modifier = Modifier) {
    val latest = notices.lastOrNull()
    // Only a notice that arrived while Ambient is up (or moments before)
    // gets the card - old ones from before entering just count in the pill.
    var shown by remember { mutableStateOf<Notice?>(null) }
    LaunchedEffect(latest?.id) {
        val notice = latest ?: return@LaunchedEffect
        val age = System.currentTimeMillis() - notice.atMillis
        if (age < NOTICE_SHOWN_MILLIS) {
            shown = notice
            delay(NOTICE_SHOWN_MILLIS - age)
            if (shown?.id == notice.id) shown = null
        }
    }
    AnimatedVisibility(
        visible = shown != null,
        enter = fadeIn(tween(500)) + slideInVertically(tween(500)) { it / 2 },
        exit = fadeOut(tween(800)),
        modifier = modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
    ) {
        shown?.let { notice ->
            Column(
                modifier = Modifier
                    .width(380.dp)
                    .clip(RoundedCornerShape(Dimens.cardCorner))
                    .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(Dimens.cardCorner))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(notice.app.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, maxLines = 1)
                if (notice.title.isNotBlank()) {
                    Text(notice.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (notice.body.isNotBlank()) {
                    Text(notice.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (shown == null && notices.isNotEmpty()) {
        Row(
            modifier = modifier.align(Alignment.BottomEnd).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = SofaColors.current.faintText, modifier = Modifier.size(16.dp))
            Text("${notices.size}", style = MaterialTheme.typography.labelMedium, color = SofaColors.current.faintText)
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
