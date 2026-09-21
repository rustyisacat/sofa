package com.rusty.sofa.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rusty.sofa.data.model.ConnState
import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.timer.TimerRunState
import com.rusty.sofa.util.renderQrBitmap
import com.rusty.sofa.util.wifiQrContent
import com.rusty.sofa.weather.HourlyForecast
import com.rusty.sofa.ui.components.BigActionButton
import com.rusty.sofa.ui.components.IconBadge
import com.rusty.sofa.ui.components.RemoteButton
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.components.SofaDivider
import com.rusty.sofa.ui.components.StatusRow
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.ui.theme.SofaColors
import com.rusty.sofa.weather.weatherCodeLabel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSchool: () -> Unit,
    onOpenTv: () -> Unit,
    onOpenCoding: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    var now by remember { mutableStateOf(Date()) }
    var showWifiQr by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    // Automation rules can DISPLAY_MESSAGE/NOTIFICATION (see AutomationEngine)
    // with nowhere to actually show up until now - a rule firing silently had
    // no visible effect anywhere in the UI.
    var automationBanner by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        viewModel.automationEngine.displayMessages.collect { message ->
            automationBanner = message
            delay(5000)
            if (automationBanner == message) automationBanner = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(Dimens.screenPadding),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium),
        ) {
            // Left: clock/date/weather + status + current activity
            Column(
                modifier = Modifier
                    .width(230.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium),
            ) {
                SofaCard(modifier = Modifier.fillMaxWidth()) {
                    val clockFmt = if (state.settings.clockFormat == "H24") "HH:mm" else "h:mm a"
                    Text(
                        SimpleDateFormat(clockFmt, Locale.getDefault()).format(now),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Dimens.gapSmall))
                    val weather = state.weather
                    if (weather != null) {
                        val temp = if (state.settings.tempUnit == "C") "${weather.tempC.toInt()}°C" else "${weather.tempF.toInt()}°F"
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                weatherIconFor(weather.conditionCode),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                "$temp · ${weatherCodeLabel(weather.conditionCode)}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (state.forecast.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(state.forecast, key = { it.hour }) { hourly ->
                                    HourlyForecastChip(hourly, celsius = state.settings.tempUnit == "C")
                                }
                            }
                        }
                    } else if (state.settings.weatherLat == null) {
                        Text(
                            "Set location in Settings",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text("Weather unavailable", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                SofaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            if (state.network.online) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                            contentDescription = null,
                            tint = if (state.network.online) SofaColors.current.success else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            if (state.network.online) "Online" else "Offline",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    SofaDivider()
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BatteryIcon(percent = state.batteryPercent, charging = state.charging)
                        // Mode shares this line (was its own row) - the Laptop
                        // status row below needed the vertical space.
                        Text(
                            "${state.batteryPercent}%" + (if (state.charging) " · charging" else "") +
                                " · ${state.mode.name.lowercase().replaceFirstChar { it.uppercase() }} mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.activeRoku?.let {
                        Spacer(Modifier.height(6.dp))
                        StatusRow("Roku: ${it.displayName}", if (state.mode == SofaMode.TV) ConnState.CONNECTED else ConnState.OFFLINE)
                    }
                    state.laptop?.let { laptop ->
                        Spacer(Modifier.height(6.dp))
                        val detail = laptop.status?.takeIf { laptop.online }?.let {
                            " · " + if (it.muted) "muted" else "vol ${it.volumePercent}%"
                        }.orEmpty()
                        StatusRow(
                            "Laptop" + detail,
                            if (laptop.online) ConnState.CONNECTED else ConnState.OFFLINE,
                        )
                    }
                }

                SofaCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Text("Now", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Dimens.gapSmall))
                    val nowPlaying = state.nowPlaying
                    val (nowIcon, nowText) = when {
                        state.timer.runState == TimerRunState.RUNNING -> Icons.Filled.Timer to "${state.timer.label} running"
                        nowPlaying != null -> Icons.Filled.MusicNote to nowPlaying.title
                        state.nextAssignmentName != null -> Icons.AutoMirrored.Filled.MenuBook to "Next: ${state.nextAssignmentName}"
                        else -> Icons.Filled.TaskAlt to "Nothing active"
                    }
                    val showingMusic = nowPlaying != null && state.timer.runState != TimerRunState.RUNNING
                    if (showingMusic && nowPlaying != null) {
                        // Compact music layout: badge beside the text instead of
                        // above it, so the transport buttons still fit under the
                        // Roku/Laptop status rows on the Echo Show's short screen.
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
                            IconBadge(nowIcon, size = 34.dp)
                            Column {
                                Text(
                                    nowText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                if (nowPlaying.artist.isNotBlank()) {
                                    Text(
                                        nowPlaying.artist,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(Dimens.gapSmall))
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                            RemoteButton(Icons.Filled.SkipPrevious, "Previous track", size = 36.dp, onClick = { viewModel.previousTrack() })
                            RemoteButton(
                                if (nowPlaying.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (nowPlaying.isPlaying) "Pause" else "Play",
                                size = 36.dp,
                                filled = true,
                                onClick = { viewModel.playPauseTrack() },
                            )
                            RemoteButton(Icons.Filled.SkipNext, "Next track", size = 36.dp, onClick = { viewModel.nextTrack() })
                        }
                    } else {
                        IconBadge(nowIcon, size = 44.dp)
                        Spacer(Modifier.height(Dimens.gapSmall))
                        Text(nowText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            // Center: mode buttons
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BigActionButton(
                        label = "School Mode",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        modifier = Modifier.weight(1f),
                        accent = MaterialTheme.colorScheme.primaryContainer,
                        onAccent = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = { viewModel.setMode(SofaMode.SCHOOL); onOpenSchool() },
                    )
                    BigActionButton(
                        label = "TV Mode",
                        icon = Icons.Filled.Tv,
                        modifier = Modifier.weight(1f),
                        accent = MaterialTheme.colorScheme.tertiaryContainer,
                        onAccent = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = { viewModel.setMode(SofaMode.TV); onOpenTv() },
                    )
                    BigActionButton(
                        label = "Coding Mode",
                        icon = Icons.Filled.Code,
                        modifier = Modifier.weight(1f),
                        accent = MaterialTheme.colorScheme.surfaceContainerHighest,
                        onAccent = MaterialTheme.colorScheme.primary,
                        onClick = { viewModel.setMode(SofaMode.CODING); onOpenCoding() },
                    )
                }

                SofaCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Text("Quick Controls", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Dimens.gapMedium))
                    QuickSliderRow(
                        icon = Icons.Filled.BrightnessMedium,
                        label = "Brightness",
                        value = remember { viewModel.getBrightness() },
                        onChange = { viewModel.setBrightness(it) },
                    )
                    Spacer(Modifier.height(Dimens.gapSmall))
                    QuickSliderRow(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Volume",
                        value = remember { viewModel.getVolume() },
                        onChange = { viewModel.setVolume(it) },
                    )
                    Spacer(Modifier.height(Dimens.gapMedium))
                    SofaDivider()
                    Spacer(Modifier.height(Dimens.gapMedium))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium),
                    ) {
                        QuickIconButton(
                            icon = if (viewModel.isMuted()) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            label = "Mute",
                            onClick = { viewModel.toggleMute() },
                        )
                        QuickIconButton(
                            icon = Icons.Filled.NightlightRound,
                            label = "Night",
                            onClick = { viewModel.toggleNightMode() },
                        )
                        QuickIconButton(
                            icon = Icons.Filled.Settings,
                            label = "Settings",
                            onClick = onOpenSettings,
                        )
                        QuickIconButton(
                            icon = Icons.Filled.QrCode,
                            label = "Wifi",
                            onClick = {
                                if (state.settings.wifiSsid.isBlank()) onOpenSettings() else showWifiQr = true
                            },
                        )
                    }
                }
            }
        }

        automationBanner?.let { message ->
            AutomationBanner(message, modifier = Modifier.align(Alignment.TopCenter).padding(top = Dimens.gapMedium))
        }

        if (showWifiQr) {
            WifiQrOverlay(
                ssid = state.settings.wifiSsid,
                password = state.settings.wifiPassword,
                onDismiss = { showWifiQr = false },
            )
        }
    }
}

@Composable
private fun AutomationBanner(message: String, modifier: Modifier = Modifier) {
    SofaCard(modifier = modifier.padding(horizontal = Dimens.gapLarge)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun WifiQrOverlay(ssid: String, password: String, onDismiss: () -> Unit) {
    val qrBitmap = remember(ssid, password) {
        renderQrBitmap(wifiQrContent(ssid, password), 480).asImageBitmap()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        SofaCard(
            modifier = Modifier
                .width(300.dp)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {},
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("Scan to join Wifi", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Dimens.gapMedium))
                Image(
                    bitmap = qrBitmap,
                    contentDescription = "Wifi QR code",
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(Dimens.cardCorner))
                        .background(Color.White)
                        .padding(12.dp),
                )
                Spacer(Modifier.height(Dimens.gapMedium))
                Text(ssid, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text("Tap anywhere to close", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun QuickSliderRow(
    icon: ImageVector,
    label: String,
    value: Float,
    onChange: (Float) -> Unit,
) {
    var sliderValue by remember(value) { mutableStateOf(value) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
            Text(
                "${(sliderValue * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it; onChange(it) },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )
    }
}

@Composable
private fun QuickIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.width(64.dp),
    ) {
        com.rusty.sofa.ui.components.RemoteButton(
            icon = icon,
            contentDescription = label,
            size = 44.dp,
            onClick = onClick,
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HourlyForecastChip(hourly: HourlyForecast, celsius: Boolean) {
    val temp = if (celsius) "${hourly.tempC.toInt()}°" else "${hourly.tempF.toInt()}°"
    val label = when (hourly.hour) {
        0 -> "12A"
        12 -> "12P"
        in 1..11 -> "${hourly.hour}A"
        else -> "${hourly.hour - 12}P"
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(
            weatherIconFor(hourly.conditionCode),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(16.dp).padding(vertical = 2.dp),
        )
        Text(temp, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Maps Open-Meteo's WMO weather codes to a representative icon - same code groups as [weatherCodeLabel]. */
private fun weatherIconFor(code: Int): ImageVector = when (code) {
    0 -> Icons.Filled.WbSunny
    1, 2 -> Icons.Filled.CloudQueue
    3 -> Icons.Filled.Cloud
    45, 48 -> Icons.Filled.CloudQueue
    51, 53, 55, 61, 63, 65, 80, 81, 82 -> Icons.Filled.Grain
    71, 73, 75, 77 -> Icons.Filled.Cloud
    95, 96, 99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.WbSunny
}

@Composable
private fun BatteryIcon(percent: Int, charging: Boolean) {
    val icon = when {
        charging -> Icons.Filled.BatteryChargingFull
        percent <= 15 -> Icons.Filled.BatteryAlert
        else -> Icons.Filled.BatteryFull
    }
    Icon(
        icon,
        contentDescription = null,
        tint = if (percent <= 15 && !charging) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
    )
}
