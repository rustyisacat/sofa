package com.rusty.sofa.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rusty.sofa.ui.theme.Dimens

@Composable
fun TvScreen(viewModel: TvViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.enterTvMode() }
    DisposableEffect(Unit) { onDispose { viewModel.leaveTvMode() } }

    Column(modifier = Modifier.fillMaxSize().padding(Dimens.screenPadding)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
            Text("TV Mode", style = MaterialTheme.typography.headlineMedium)
        }
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            when (state.screen) {
                TvScreenState.LOADING, TvScreenState.DISCOVERING -> DiscoveringContent()
                TvScreenState.NO_DEVICES -> NoDevicesContent(
                    onRescan = { viewModel.rescan() },
                    onManualIp = { viewModel.addManualIp(it) },
                )
                TvScreenState.SELECT_DEVICE -> RokuSelectScreen(
                    devices = state.knownDevices,
                    onSelect = { viewModel.selectDevice(it) },
                    onRescan = { viewModel.rescan() },
                    onManualIp = { viewModel.addManualIp(it) },
                )
                TvScreenState.REMOTE -> RokuRemoteScreen(viewModel, state, onChangeDevice = { viewModel.showDeviceList() })
            }
        }
    }
}

@Composable
private fun DiscoveringContent() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(40.dp))
        Text("Searching for Roku devices…", style = MaterialTheme.typography.bodyLarge)
    }
}
