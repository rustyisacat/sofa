package com.rusty.sofa.ui.coding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.data.model.ConnState
import com.rusty.sofa.data.model.DefaultCodingShortcuts
import com.rusty.sofa.network.laptop.LaptopConnState
import com.rusty.sofa.ui.components.ScreenHeader
import com.rusty.sofa.ui.components.StatusRow
import com.rusty.sofa.ui.components.rememberPressScale
import com.rusty.sofa.ui.theme.Dimens

@Composable
fun CodingScreen(viewModel: CodingViewModel, onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val lastRun by viewModel.lastRunMessage.collectAsState()

    LaunchedEffect(Unit) { viewModel.enterCodingMode() }
    DisposableEffect(Unit) { onDispose { viewModel.leaveCodingMode() } }

    Column(modifier = Modifier.fillMaxSize().padding(Dimens.screenPadding)) {
        ScreenHeader(title = "Coding Mode", onBack = onBack) {
            StatusRow(
                label = if (state.connState == LaptopConnState.CONNECTED) "Laptop connected" else "Laptop offline",
                state = when (state.connState) {
                    LaptopConnState.CONNECTED -> ConnState.CONNECTED
                    LaptopConnState.CONNECTING -> ConnState.CONNECTING
                    LaptopConnState.OFFLINE -> ConnState.OFFLINE
                },
                modifier = Modifier.padding(end = Dimens.gapSmall),
            )
            IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Edit shortcuts") }
        }
        lastRun?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))

        val grouped = state.shortcuts
            .groupBy { it.category }
            .toList()
            .sortedBy { (category, _) -> DefaultCodingShortcuts.CATEGORY_ORDER.indexOf(category).let { if (it < 0) Int.MAX_VALUE else it } }

        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapSmall),
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            grouped.forEach { (category, shortcuts) ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        category,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                    )
                }
                items(shortcuts, key = { it.id }) { shortcut ->
                    ShortcutTile(shortcut, onClick = { viewModel.run(shortcut) })
                }
            }
        }
    }
}

@Composable
private fun ShortcutTile(shortcut: CodingShortcut, onClick: () -> Unit) {
    val (interactionSource, scale) = rememberPressScale(0.94f)
    val shape = RoundedCornerShape(Dimens.cardCorner)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.15f)
            .scale(scale)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(codingIconFor(shortcut.icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.height(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                shortcut.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}
