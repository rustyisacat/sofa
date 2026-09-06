package com.rusty.sofa.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rusty.sofa.ui.components.ScreenHeader
import com.rusty.sofa.ui.theme.Dimens
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TvScreen(viewModel: TvViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    LaunchedEffect(Unit) { viewModel.enterTvMode() }
    DisposableEffect(Unit) { onDispose { viewModel.leaveTvMode() } }

    Column(modifier = Modifier.fillMaxSize().padding(Dimens.screenPadding)) {
        ScreenHeader(title = "TV Mode", onBack = onBack) {
            val clockFmt = if (state.clockFormat == "H24") "HH:mm" else "h:mm a"
            Text(
                SimpleDateFormat(clockFmt, Locale.getDefault()).format(now),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // weight(1f), not fillMaxSize(): see the matching comment in
        // SchoolScreen.kt - fillMaxSize() as a non-first Column child claims
        // the whole Column's height instead of what's left under the header
        // row, which overflows a 480px panel and clips content silently.
        Column(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.Center) {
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
        CircularProgressIndicator(modifier = Modifier.size(36.dp), color = MaterialTheme.colorScheme.primary)
        Text(
            "Searching for Roku devices…",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Dimens.gapMedium),
        )
    }
}
