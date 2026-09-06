package com.rusty.sofa.ui.home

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.rusty.sofa.data.model.ConnState
import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.timer.TimerRunState
import com.rusty.sofa.ui.components.BigActionButton
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.components.StatusRow
import com.rusty.sofa.ui.theme.Dimens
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
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(Dimens.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium),
    ) {
        // Left: clock/date/weather + status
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
                    Text(
                        "$temp · ${weatherCodeLabel(weather.conditionCode)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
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
                        tint = if (state.network.online) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        if (state.network.online) "Online" else "Offline",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.BatteryFull, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        "${state.batteryPercent}%" + if (state.charging) " (charging)" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "Mode: ${state.mode.name.lowercase().replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.activeRoku?.let {
                    StatusRow("Roku: ${it.displayName}", if (state.mode == SofaMode.TV) ConnState.CONNECTED else ConnState.OFFLINE)
                }
            }

            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text("Now", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                when {
                    state.timer.runState == TimerRunState.RUNNING -> Text(
                        "${state.timer.label} running",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.nowPlaying?.isPlaying == true -> Text(
                        "♪ ${state.nowPlaying?.title}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.nextAssignmentName != null -> Text(
                        "Next: ${state.nextAssignmentName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> Text(
                        "Nothing active",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                    icon = Icons.Filled.MenuBook,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setMode(SofaMode.SCHOOL); onOpenSchool() },
                )
                BigActionButton(
                    label = "TV Mode",
                    icon = Icons.Filled.Tv,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setMode(SofaMode.TV); onOpenTv() },
                )
                BigActionButton(
                    label = "Coding Mode",
                    icon = Icons.Filled.Code,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.setMode(SofaMode.CODING); onOpenCoding() },
                )
            }

            SofaCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Text("Quick Controls", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(Dimens.gapSmall))
                QuickSliderRow(
                    icon = Icons.Filled.BrightnessMedium,
                    label = "Brightness",
                    value = remember { viewModel.getBrightness() },
                    onChange = { viewModel.setBrightness(it) },
                )
                QuickSliderRow(
                    icon = Icons.Filled.VolumeUp,
                    label = "Volume",
                    value = remember { viewModel.getVolume() },
                    onChange = { viewModel.setVolume(it) },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall),
                ) {
                    IconButton(onClick = { viewModel.toggleMute() }) {
                        Icon(
                            if (viewModel.isMuted()) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = "Mute",
                        )
                    }
                    IconButton(onClick = { viewModel.toggleNightMode() }) {
                        Icon(Icons.Filled.Nightlight, contentDescription = "Night mode")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSliderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: Float,
    onChange: (Float) -> Unit,
) {
    var sliderValue by remember(value) { mutableStateOf(value) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it; onChange(it) },
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary),
        )
    }
}
