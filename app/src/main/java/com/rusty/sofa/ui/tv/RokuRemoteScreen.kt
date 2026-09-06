package com.rusty.sofa.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rusty.sofa.network.roku.RokuKeys
import com.rusty.sofa.timer.TimerKind
import com.rusty.sofa.timer.TimerRunState
import com.rusty.sofa.ui.components.IconBadge
import com.rusty.sofa.ui.components.PillButton
import com.rusty.sofa.ui.components.RemoteButton
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.components.StatusRow
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.ui.theme.SofaColors

@Composable
fun RokuRemoteScreen(viewModel: TvViewModel, state: TvUiState, onChangeDevice: () -> Unit) {
    LaunchedEffect(Unit) { viewModel.loadChannels() }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        // Left: status + apps + movie mode
        Column(modifier = Modifier.width(230.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text(state.rokuState.device?.displayName ?: "No device", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                StatusRow(
                    label = state.rokuState.connState.name.lowercase().replaceFirstChar { it.uppercase() },
                    state = state.rokuState.connState,
                )
                state.rokuState.activeAppName?.let {
                    Spacer(Modifier.height(2.dp))
                    Text("Now: $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(Dimens.gapSmall))
                PillButton(label = "Change Roku", onClick = onChangeDevice)
            }
            SofaCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Text("Apps", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Dimens.gapSmall))
                // Settings > Tv > Quick launch apps lets the user pick a
                // favorites subset (and order) instead of always showing
                // every installed app - empty means show everything, same
                // as before that setting existed.
                val favoriteIds = state.tvSettings.favoriteChannelIds
                val displayedChannels = if (favoriteIds.isEmpty()) {
                    state.channels
                } else {
                    favoriteIds.mapNotNull { id -> state.channels.firstOrNull { it.id == id } }
                }
                // The real device's installed-app list (see TvViewModel.loadChannels)
                // can run well past 6 - scrollable so all of it stays reachable
                // instead of silently truncating to the hardcoded fallback's size.
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(displayedChannels, key = { it.id }) { channel ->
                        PillButton(
                            label = channel.name,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { viewModel.launchChannel(channel.id) },
                        )
                    }
                }
            }
            if (state.timer.runState == TimerRunState.RUNNING && state.timer.kind == TimerKind.WATCH) {
                SofaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Filled.Timer, size = 28.dp, containerColor = SofaColors.current.warn, contentColor = SofaColors.current.onWarn)
                        Text(
                            "Watch timer active",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(start = 8.dp).weight(1f),
                        )
                    }
                    Spacer(Modifier.height(Dimens.gapSmall))
                    PillButton(label = "Cancel timer", onClick = { viewModel.cancelWatchTimer() })
                }
            }
        }

        // Center: remote
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            RemoteButton(Icons.Filled.KeyboardArrowUp, "Up", onClick = { viewModel.sendKey(RokuKeys.UP) })
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
                RemoteButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Left", onClick = { viewModel.sendKey(RokuKeys.LEFT) })
                RemoteButton(Icons.Filled.RadioButtonChecked, "OK", filled = true, onClick = { viewModel.sendKey(RokuKeys.SELECT) })
                RemoteButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Right", onClick = { viewModel.sendKey(RokuKeys.RIGHT) })
            }
            RemoteButton(Icons.Filled.KeyboardArrowDown, "Down", onClick = { viewModel.sendKey(RokuKeys.DOWN) })
            Spacer(Modifier.height(Dimens.gapMedium))
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapLarge)) {
                PillButton(label = "HOME", onClick = { viewModel.sendKey(RokuKeys.HOME) })
                PillButton(label = "BACK", onClick = { viewModel.sendKey(RokuKeys.BACK) })
            }
            Spacer(Modifier.height(Dimens.gapMedium))
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
                RemoteButton(Icons.Filled.FastRewind, "Rewind", onClick = { viewModel.sendKey(RokuKeys.REWIND) })
                RemoteButton(Icons.Filled.PlayArrow, "Play/Pause", filled = true, onClick = { viewModel.sendKey(RokuKeys.PLAY) })
                RemoteButton(Icons.Filled.FastForward, "Fast forward", onClick = { viewModel.sendKey(RokuKeys.FAST_FORWARD) })
            }
        }

        // Right: volume + movie controls
        Column(
            modifier = Modifier.width(180.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapSmall),
        ) {
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text("Volume", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Dimens.gapSmall))
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                    RemoteButton(Icons.AutoMirrored.Filled.VolumeDown, "Volume down", size = 48.dp, onClick = { viewModel.sendKey(RokuKeys.VOLUME_DOWN) })
                    RemoteButton(Icons.AutoMirrored.Filled.VolumeUp, "Volume up", size = 48.dp, onClick = { viewModel.sendKey(RokuKeys.VOLUME_UP) })
                    RemoteButton(Icons.AutoMirrored.Filled.VolumeOff, "Mute", size = 48.dp, onClick = { viewModel.sendKey(RokuKeys.VOLUME_MUTE) })
                }
            }
            KeyboardCard(onSend = { viewModel.sendText(it) }, onBackspace = { viewModel.sendKey(RokuKeys.BACKSPACE) })
            Spacer(Modifier.weight(1f))
            PillButton(
                label = "Movie Mode",
                modifier = Modifier.fillMaxWidth(),
                selected = true,
                onClick = { viewModel.movieMode() },
            )
            PillButton(
                label = "I'm Done Watching",
                modifier = Modifier.fillMaxWidth(),
                onClick = { viewModel.doneWatching() },
            )
        }
    }
}

/**
 * Types into whatever field currently has focus on the Roku (a search box,
 * a login field, etc.) - real ECP functionality (`/keypress/Lit_<char>`
 * per character, see RokuEcpClient.literalKeypress), not a full on-screen
 * QWERTY grid: the Roku's own on-screen keyboard still does the navigating,
 * this just saves clicking through it one letter at a time.
 */
@Composable
private fun KeyboardCard(onSend: (String) -> Unit, onBackspace: () -> Unit) {
    var text by remember { mutableStateOf("") }
    SofaCard(modifier = Modifier.fillMaxWidth()) {
        Text("Keyboard", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(
            "Tap a text field on the TV first, then type here",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Dimens.gapSmall))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onBackspace() }) {
                Icon(Icons.Filled.Backspace, contentDescription = "Backspace")
            }
            IconButton(
                onClick = {
                    if (text.isNotEmpty()) {
                        onSend(text)
                        text = ""
                    }
                },
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }
}
