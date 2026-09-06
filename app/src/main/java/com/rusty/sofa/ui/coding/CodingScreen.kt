package com.rusty.sofa.ui.coding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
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
import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.network.laptop.LaptopConnState
import com.rusty.sofa.ui.components.StatusRow
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.data.model.ConnState

@Composable
fun CodingScreen(viewModel: CodingViewModel, onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val lastRun by viewModel.lastRunMessage.collectAsState()

    LaunchedEffect(Unit) { viewModel.enterCodingMode() }
    DisposableEffect(Unit) { onDispose { viewModel.leaveCodingMode() } }

    Column(modifier = Modifier.fillMaxSize().padding(Dimens.screenPadding)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
            Text("Coding Mode", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            StatusRow(
                label = if (state.connState == LaptopConnState.CONNECTED) "Laptop connected" else "Laptop offline",
                state = when (state.connState) {
                    LaptopConnState.CONNECTED -> ConnState.CONNECTED
                    LaptopConnState.CONNECTING -> ConnState.CONNECTING
                    LaptopConnState.OFFLINE -> ConnState.OFFLINE
                },
            )
            IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Edit shortcuts") }
        }
        lastRun?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(Dimens.gapSmall))
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapSmall),
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            items(state.shortcuts, key = { it.id }) { shortcut ->
                ShortcutTile(shortcut, onClick = { viewModel.run(shortcut) })
            }
        }
    }
}

@Composable
private fun ShortcutTile(shortcut: CodingShortcut, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.4f)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(Dimens.cardCorner))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(codingIconFor(shortcut.icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.height(22.dp))
            Text(shortcut.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
