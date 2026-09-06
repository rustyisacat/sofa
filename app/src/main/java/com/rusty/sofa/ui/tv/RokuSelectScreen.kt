package com.rusty.sofa.ui.tv

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rusty.sofa.data.model.RokuDevice
import com.rusty.sofa.ui.components.EmptyState
import com.rusty.sofa.ui.components.IconBadge
import com.rusty.sofa.ui.components.PillButton
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.theme.Dimens

@Composable
fun RokuSelectScreen(
    devices: List<RokuDevice>,
    onSelect: (RokuDevice) -> Unit,
    onRescan: () -> Unit,
    onManualIp: (String) -> Unit,
) {
    var manualIp by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Text("Which Roku do you want to use?", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(Dimens.gapMedium))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
            items(devices, key = { it.id }) { device ->
                SofaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(device) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Filled.Tv, containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer)
                        Column(modifier = Modifier.padding(start = Dimens.gapMedium)) {
                            Text(device.displayName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${device.modelName.ifBlank { "Roku" }} · ${device.ip}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Dimens.gapMedium))
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
            PillButton(label = "Rescan", onClick = onRescan)
            OutlinedTextField(
                value = manualIp,
                onValueChange = { manualIp = it },
                label = { Text("Add by IP") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            PillButton(label = "Add", onClick = { if (manualIp.isNotBlank()) onManualIp(manualIp) })
        }
    }
}

@Composable
fun NoDevicesContent(onRescan: () -> Unit, onManualIp: (String) -> Unit) {
    var manualIp by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        EmptyState(
            Icons.Filled.SearchOff,
            "No Roku devices found",
            subtitle = "Make sure the Roku and this Echo Show are on the same Wi-Fi network",
        )
        Spacer(Modifier.height(Dimens.gapMedium))
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
            PillButton(label = "Rescan", onClick = onRescan)
        }
        Spacer(Modifier.height(Dimens.gapMedium))
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
            OutlinedTextField(
                value = manualIp,
                onValueChange = { manualIp = it },
                label = { Text("Enter Roku IP manually") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            PillButton(label = "Connect", onClick = { if (manualIp.isNotBlank()) onManualIp(manualIp) })
        }
    }
}
