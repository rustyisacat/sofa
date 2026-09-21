package com.rusty.sofa.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.rusty.sofa.data.model.ClockFormat
import com.rusty.sofa.data.model.CodingLayoutMode
import com.rusty.sofa.data.model.DefaultCodingShortcuts
import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.data.model.TempUnit
import com.rusty.sofa.ui.coding.codingIconFor
import com.rusty.sofa.ui.components.IconBadge
import com.rusty.sofa.ui.components.PillButton
import com.rusty.sofa.ui.components.ScreenHeader
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.components.SofaDivider
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.ui.theme.SofaColors
import com.rusty.sofa.ui.theme.SofaThemeMode
import kotlinx.coroutines.delay

private enum class SettingsTab { GENERAL, SCHOOL, TV, CODING, LAPTOP, AUTOMATION }

private fun SettingsTab.icon() = when (this) {
    SettingsTab.GENERAL -> Icons.Filled.Tune
    SettingsTab.SCHOOL -> Icons.Filled.School
    SettingsTab.TV -> Icons.Filled.Tv
    SettingsTab.CODING -> Icons.Filled.Code
    SettingsTab.LAPTOP -> Icons.Filled.Laptop
    SettingsTab.AUTOMATION -> Icons.AutoMirrored.Filled.Rule
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    var tab by remember { mutableStateOf(SettingsTab.GENERAL) }
    val state by viewModel.uiState.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(Dimens.screenPadding)) {
        ScreenHeader(title = "Settings", onBack = onBack)
        Spacer(Modifier.height(Dimens.gapSmall))
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
            SettingsTab.entries.forEach {
                PillButton(
                    label = it.name.lowercase().replaceFirstChar { c -> c.uppercase() },
                    icon = it.icon(),
                    selected = tab == it,
                    onClick = { tab = it },
                )
            }
        }
        Spacer(Modifier.height(Dimens.gapSmall))
        // Settings content can run taller than the 480px panel (several
        // stacked cards per tab), so this scrolls rather than clipping -
        // the tabs/back button above stay fixed and reachable. The scroll
        // state is keyed on `tab` so switching tabs starts back at the top
        // instead of carrying over wherever the previous tab was scrolled to.
        val scrollState = key(tab) { rememberScrollState() }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            when (tab) {
                SettingsTab.GENERAL -> GeneralSettings(viewModel, state)
                SettingsTab.SCHOOL -> SchoolSettings(viewModel, state)
                SettingsTab.TV -> TvSettingsPane(viewModel, state)
                SettingsTab.CODING -> CodingSettings(viewModel, state)
                SettingsTab.LAPTOP -> LaptopSettings(viewModel, state)
                SettingsTab.AUTOMATION -> AutomationSettings(viewModel, state)
            }
        }
    }
}

@Composable
private fun GeneralSettings(viewModel: SettingsViewModel, state: SettingsUiState) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        // WRITE_SETTINGS is granted/revoked from Android's own Settings
        // screen, outside this app entirely - nothing calls back in when
        // it changes, so poll while this tab is visible instead of trusting
        // a value that could be stale the moment the user returns from
        // granting it.
        while (true) {
            viewModel.refreshWriteSettingsStatus()
            delay(2000)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        if (!state.canWriteSystemSettings) {
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        Icons.Filled.BrightnessMedium,
                        size = 28.dp,
                        containerColor = SofaColors.current.warn,
                        contentColor = SofaColors.current.onWarn,
                    )
                    Text(
                        "Brightness control isn't enabled",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                    )
                }
                Text(
                    "Android hides this permission behind its own Settings screen and never prompts for it - without it, " +
                        "the brightness slider, night mode, and any automation that dims the screen all silently do nothing.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Dimens.gapSmall))
                PillButton(
                    label = "Enable",
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        )
                        context.startActivity(intent)
                    },
                )
            }
        }
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Theme", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                SofaThemeMode.entries.forEach { mode ->
                    PillButton(
                        label = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = state.settings.themeMode == mode.name,
                        onClick = { viewModel.updateSettings { it.copy(themeMode = mode.name) } },
                    )
                }
            }
        }
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Default mode on launch", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                // Ambient is an auto-entered screensaver state, not
                // somewhere the app should cold-launch directly into.
                SofaMode.entries.filter { it != SofaMode.AMBIENT }.forEach { mode ->
                    PillButton(
                        label = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = state.settings.defaultMode == mode.name,
                        onClick = { viewModel.updateSettings { it.copy(defaultMode = mode.name) } },
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
            SofaCard(modifier = Modifier.weight(1f)) {
                Text("Clock format", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                    ClockFormat.entries.forEach { fmt ->
                        PillButton(
                            label = if (fmt == ClockFormat.H24) "24h" else "12h",
                            selected = state.settings.clockFormat == fmt.name,
                            onClick = { viewModel.updateSettings { it.copy(clockFormat = fmt.name) } },
                        )
                    }
                }
            }
            SofaCard(modifier = Modifier.weight(1f)) {
                Text("Temperature", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                    TempUnit.entries.forEach { unit ->
                        PillButton(
                            label = unit.name,
                            selected = state.settings.tempUnit == unit.name,
                            onClick = { viewModel.updateSettings { it.copy(tempUnit = unit.name) } },
                        )
                    }
                }
            }
        }
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Weather location", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            var lat by remember { mutableStateOf(state.settings.weatherLat?.toString() ?: "") }
            var lon by remember { mutableStateOf(state.settings.weatherLon?.toString() ?: "") }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                OutlinedTextField(value = lat, onValueChange = { lat = it }, label = { Text("Latitude") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = lon, onValueChange = { lon = it }, label = { Text("Longitude") }, modifier = Modifier.weight(1f))
                PillButton(
                    label = "Save",
                    onClick = {
                        val la = lat.toDoubleOrNull()
                        val lo = lon.toDoubleOrNull()
                        if (la != null && lo != null) viewModel.updateSettings { it.copy(weatherLat = la, weatherLon = lo) }
                    },
                )
            }
        }
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Inactivity timeout (dim/sleep screen)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                listOf(30, 60, 120, 300).forEach { seconds ->
                    PillButton(
                        label = "${seconds}s",
                        selected = state.settings.inactivityTimeoutSeconds == seconds,
                        onClick = { viewModel.updateSettings { it.copy(inactivityTimeoutSeconds = seconds) } },
                    )
                }
            }
            Spacer(Modifier.height(Dimens.gapMedium))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ambient Mode", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Auto-enters the clock/weather screensaver from Home after the timeout above. Turn off if you mostly use quick hotkey taps and don't want an extra tap to dismiss it.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.settings.ambientModeEnabled,
                    onCheckedChange = { viewModel.updateSettings { s -> s.copy(ambientModeEnabled = it) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                )
            }
            Spacer(Modifier.height(Dimens.gapSmall))
            Text("Hide album art after (no touches)", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                listOf(5 to "5m", 15 to "15m", 25 to "25m", 60 to "60m", 0 to "Never").forEach { (minutes, label) ->
                    PillButton(
                        label = label,
                        selected = state.settings.ambientArtTimeoutMinutes == minutes,
                        onClick = { viewModel.updateSettings { it.copy(ambientArtTimeoutMinutes = minutes) } },
                    )
                }
            }
            Spacer(Modifier.height(Dimens.gapMedium))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-dim", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Lets automation rules (e.g. \"Dim the screen when inactive\") lower brightness after the timeout above. Turn off to keep brightness under manual control only.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.settings.autoDimEnabled,
                    onCheckedChange = { viewModel.updateSettings { s -> s.copy(autoDimEnabled = it) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                )
            }
        }
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Home layout", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Long-press Home (or tap Layout in Quick Controls) to hide, resize and move cards. " +
                    "If something's gone missing, this brings every card back in its original place.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            PillButton(
                label = "Reset Home layout",
                onClick = { viewModel.updateSettings { it.copy(homeLayout = com.rusty.sofa.data.model.HomeLayout()) } },
            )
        }
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Wifi QR code (Home)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Android has no way to read your connected network's password automatically - enter it once here " +
                    "and Home gets a scannable QR code for guests, no typing required on their end.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            var ssid by remember { mutableStateOf(state.settings.wifiSsid) }
            var password by remember { mutableStateOf(state.settings.wifiPassword) }
            OutlinedTextField(
                value = ssid,
                onValueChange = { ssid = it },
                label = { Text("Network name (SSID)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            PillButton(
                label = "Save",
                onClick = { viewModel.updateSettings { it.copy(wifiSsid = ssid, wifiPassword = password) } },
            )
        }
    }
}

@Composable
private fun SchoolSettings(viewModel: SettingsViewModel, state: SettingsUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Pomodoro durations (minutes)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LabeledStepper("Study", state.pomodoroConfig.studyMinutes) {
                viewModel.updatePomodoro(state.pomodoroConfig.copy(studyMinutes = it))
            }
            LabeledStepper("Short break", state.pomodoroConfig.shortBreakMinutes) {
                viewModel.updatePomodoro(state.pomodoroConfig.copy(shortBreakMinutes = it))
            }
            LabeledStepper("Long break", state.pomodoroConfig.longBreakMinutes) {
                viewModel.updatePomodoro(state.pomodoroConfig.copy(longBreakMinutes = it))
            }
            LabeledStepper("Sessions before long break", state.pomodoroConfig.sessionsBeforeLongBreak) {
                viewModel.updatePomodoro(state.pomodoroConfig.copy(sessionsBeforeLongBreak = it))
            }
        }
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Reminders", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ReminderToggleRow("Study breaks", state.reminderSettings.studyBreaksEnabled) {
                viewModel.updateReminders { r -> r.copy(studyBreaksEnabled = it) }
            }
            ReminderToggleRow("Assignments due", state.reminderSettings.assignmentsEnabled) {
                viewModel.updateReminders { r -> r.copy(assignmentsEnabled = it) }
            }
            ReminderToggleRow("Stretch breaks", state.reminderSettings.stretchEnabled) {
                viewModel.updateReminders { r -> r.copy(stretchEnabled = it) }
            }
            ReminderToggleRow("Water reminders", state.reminderSettings.waterEnabled) {
                viewModel.updateReminders { r -> r.copy(waterEnabled = it) }
            }
        }
    }
}

@Composable
private fun TvSettingsPane(viewModel: SettingsViewModel, state: SettingsUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Known Roku devices", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            state.rokuDevices.forEach { device ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        Icons.Filled.Tv,
                        size = 32.dp,
                        containerColor = if (state.activeRokuId == device.id) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (state.activeRokuId == device.id) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(device.displayName, style = MaterialTheme.typography.bodyLarge)
                        Text(device.ip, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (state.activeRokuId == device.id) {
                        Text("Active", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    } else {
                        PillButton(label = "Use", onClick = { viewModel.setActiveRoku(device.id) })
                    }
                    IconButton(onClick = { viewModel.forgetRoku(device.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Forget", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                SofaDivider()
            }
            if (state.rokuDevices.isEmpty()) {
                Text("No devices yet — discover from TV Mode.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            LaunchedEffect(Unit) { viewModel.loadAvailableChannels() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Filled.Apps, size = 28.dp)
                Text(
                    "Quick launch apps",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                IconButton(onClick = { viewModel.loadAvailableChannels() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh app list", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                "Pick which of your Roku's installed apps show in TV Mode's quick-launch list - none picked shows everything.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            if (state.availableChannels.isEmpty()) {
                Text(
                    "No app list yet - enter TV Mode once (to connect to your Roku), then come back here.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.availableChannels.forEach { channel ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(channel.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = channel.id in state.tvSettings.favoriteChannelIds,
                            onCheckedChange = { viewModel.toggleFavoriteChannel(channel.id) },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }
        }
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Filled.Movie, size = 28.dp)
                Text(
                    "Movie Mode",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Uses the active Roku above, launches a saved app, and sets volume/brightness.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LabeledStepper("Volume", state.movieModeConfig.volume, step = 10, max = 100) {
                viewModel.updateMovieMode { m -> m.copy(volume = it) }
            }
            LabeledStepper("Brightness", state.movieModeConfig.brightness, step = 10, max = 100) {
                viewModel.updateMovieMode { m -> m.copy(brightness = it) }
            }
            LabeledStepper("Watch timer (minutes, 0 = off)", state.movieModeConfig.watchTimerMinutes, step = 15, max = 180) {
                viewModel.updateMovieMode { m -> m.copy(watchTimerMinutes = it) }
            }
        }
    }
}

@Composable
private fun LaptopSettings(viewModel: SettingsViewModel, state: SettingsUiState) {
    var host by remember { mutableStateOf(state.laptopConfig.host) }
    var port by remember { mutableStateOf(state.laptopConfig.port.toString()) }
    var token by remember { mutableStateOf(state.laptopConfig.pairingToken) }

    SofaCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Filled.Laptop, size = 28.dp)
            Text(
                "Laptop companion",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Text(
            "Run companion/sofa_laptop_companion.py on the laptop, then enter its host/port/token here.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host / IP") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("Pairing token") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
            PillButton(label = "Save", onClick = { viewModel.updateLaptopConfig(host, port.toIntOrNull() ?: 8765, token) })
            PillButton(label = "Test connection", onClick = { viewModel.testLaptopConnection() })
        }
        state.laptopTestResult?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(Dimens.gapMedium))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Show laptop notifications", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Desktop notifications appear as a banner on Home and on the Ambient screen. Which apps are " +
                        "forwarded is set in ~/.config/sofa-laptop-companion/notifications.json on the laptop.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.settings.laptopNotificationsEnabled,
                onCheckedChange = { viewModel.updateSettings { s -> s.copy(laptopNotificationsEnabled = it) } },
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun CodingSettings(viewModel: SettingsViewModel, state: SettingsUiState) {
    var label by remember { mutableStateOf("") }
    var selectedKey by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf("terminal") }

    LaunchedEffect(Unit) { viewModel.loadAvailableLaptopShortcuts() }
    // The live list (built-ins + anything added via the desktop
    // sofa_shortcut_manager.py GUI, each with a real icon) is what actually
    // exists on the paired laptop right now - falls back to the app's own
    // static defaults only if the laptop hasn't been reached this session,
    // so this picker never goes empty.
    val shortcutOptions: List<Triple<String, String, String>> = state.availableLaptopShortcuts
        .map { Triple(it.key, it.label, it.icon) }
        .ifEmpty { DefaultCodingShortcuts.LIST.map { Triple(it.shortcutKey, it.label, it.icon) }.distinctBy { it.first } }
    LaunchedEffect(shortcutOptions) {
        if (selectedKey.isEmpty() && shortcutOptions.isNotEmpty()) {
            selectedKey = shortcutOptions.first().first
            selectedIcon = shortcutOptions.first().third
        }
    }

    val layoutMode = CodingLayoutMode.fromName(state.settings.codingLayoutMode)

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Grid density", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Switching re-flows your existing tiles into the new grid in the same order - " +
                    "if there isn't room for all of them, the extras get hidden rather than lost.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CodingLayoutMode.entries.forEach { mode ->
                    PillButton(
                        label = mode.displayName,
                        selected = mode == layoutMode,
                        onClick = { viewModel.setCodingLayoutMode(mode) },
                    )
                }
            }
            state.codingLayoutMessage?.let { message ->
                Spacer(Modifier.height(4.dp))
                Text(message, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }
        }

        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Coding Mode hotkeys", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Each tile sends a named shortcut to the laptop companion daemon - it only ever runs commands from its own safelist. " +
                    "Drag positions and hide/show tiles directly in Coding Mode's Edit layout; use the switch here to bring a hidden one " +
                    "back without opening the grid, or delete to remove a custom one for good.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            state.codingShortcuts.sortedWith(compareBy({ it.hidden }, { it.page }, { it.slot })).forEach { shortcut ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        codingIconFor(shortcut.icon),
                        size = 30.dp,
                        containerColor = if (shortcut.hidden) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (shortcut.hidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(shortcut.label, style = MaterialTheme.typography.bodyLarge)
                        Text(shortcut.shortcutKey, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = !shortcut.hidden,
                        onCheckedChange = { visible -> viewModel.setCodingShortcutHidden(shortcut.id, !visible) },
                        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                    )
                    IconButton(onClick = { viewModel.deleteCodingShortcut(shortcut.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                SofaDivider()
            }
            Spacer(Modifier.height(Dimens.gapSmall))
            PillButton(label = "Reset to defaults", onClick = { viewModel.resetCodingShortcuts() })
        }

        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Add hotkey", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Dimens.gapSmall))
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Button label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            Text(
                "Daemon shortcut - picking one fills in a label and icon automatically",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                shortcutOptions.forEach { (key, optionLabel, icon) ->
                    PillButton(
                        label = optionLabel,
                        selected = selectedKey == key,
                        onClick = {
                            selectedKey = key
                            selectedIcon = icon
                            if (label.isBlank()) label = optionLabel
                        },
                    )
                }
            }
            Spacer(Modifier.height(Dimens.gapMedium))
            PillButton(
                label = "Add",
                onClick = {
                    if (label.isNotBlank() && selectedKey.isNotEmpty()) {
                        viewModel.addCodingShortcut(label, selectedKey, selectedIcon)
                        label = ""
                    }
                },
            )
        }
    }
}

@Composable
private fun AutomationSettings(viewModel: SettingsViewModel, state: SettingsUiState) {
    val existingIds = state.automationRules.map { it.id }.toSet()
    val available = com.rusty.sofa.automation.SuggestedAutomations.TEMPLATES.filterNot { it.id in existingIds }

    if (available.isNotEmpty()) {
        SofaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Suggested automations", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "One-tap starter rules - add one, then toggle or remove it below like any other rule.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            available.forEach { template ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(template.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    PillButton(label = "Add", onClick = { viewModel.addSuggestedAutomation(template) })
                }
                SofaDivider()
            }
        }
        Spacer(Modifier.height(Dimens.gapMedium))
    }

    SofaCard(modifier = Modifier.fillMaxWidth()) {
        Text("Automation rules", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Add a suggested rule above, or import a config; toggle or remove rules here.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // A plain Column, not LazyColumn: this pane already lives inside
        // SettingsScreen's own vertical scroll, and a lazy list can't be
        // nested inside another scrollable without a bounded height. Rule
        // counts are small (user-authored), so no virtualization is needed.
        Spacer(Modifier.height(4.dp))
        state.automationRules.forEach { rule ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(rule.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = { viewModel.toggleAutomation(rule.id, it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                )
                IconButton(onClick = { viewModel.deleteAutomation(rule.id) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SofaDivider()
        }
        if (state.automationRules.isEmpty()) {
            Text("No rules configured.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LabeledStepper(label: String, value: Int, step: Int = 1, max: Int = 60, onChange: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        PillButton(label = "-", onClick = { onChange((value - step).coerceAtLeast(0)) })
        Text("$value", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp))
        PillButton(label = "+", onClick = { onChange((value + step).coerceAtMost(max)) })
    }
}

@Composable
private fun ReminderToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
        )
    }
}
