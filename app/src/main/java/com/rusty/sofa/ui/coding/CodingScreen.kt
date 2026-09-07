package com.rusty.sofa.ui.coding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.data.model.ConnState
import com.rusty.sofa.network.laptop.LaptopConnState
import com.rusty.sofa.ui.components.EmptyState
import com.rusty.sofa.ui.components.ScreenHeader
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.components.StatusRow
import com.rusty.sofa.ui.components.rememberPressScale
import com.rusty.sofa.ui.theme.Dimens

@Composable
fun CodingScreen(viewModel: CodingViewModel, onBack: () -> Unit, onOpenSettings: () -> Unit, onOpenLmStudio: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val edit by viewModel.editState.collectAsState()
    val lastRun by viewModel.lastRunMessage.collectAsState()

    LaunchedEffect(Unit) { viewModel.enterCodingMode() }
    DisposableEffect(Unit) { onDispose { viewModel.leaveCodingMode() } }

    val layout = state.layoutMode
    // A layout-mode switch can shrink pageCount out from under a page the user was already on
    // (e.g. Dense's 3 pages -> Compact's... actually growing is fine, but Compact(5) -> Dense(3)
    // isn't) - clamp rather than trust edit.page directly.
    val page = edit.page.coerceIn(0, layout.pageCount - 1)
    val visible = state.shortcuts.filter { !it.hidden }
    val hidden = state.shortcuts.filter { it.hidden }
    val bySlot = visible.filter { it.page == page }.associateBy { it.slot }

    Box(modifier = Modifier.fillMaxSize()) {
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
                IconButton(onClick = { viewModel.toggleEditMode() }) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Edit layout",
                        tint = if (edit.editMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onOpenLmStudio) { Icon(Icons.Filled.Memory, contentDescription = "LM Studio") }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
            }
            Text(
                when {
                    edit.editMode && edit.selectedId != null -> "Tap another tile to swap, or the same tile to cancel"
                    edit.editMode -> "Tap a tile to move it, an empty slot to add one back, or the ✕ to hide"
                    else -> lastRun.orEmpty()
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 1,
            )
            Spacer(Modifier.height(4.dp))

            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.gapSmall),
            ) {
                for (row in 0 until layout.rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall),
                    ) {
                        for (col in 0 until layout.columns) {
                            val slot = row * layout.columns + col
                            val shortcut = bySlot[slot]
                            GridTile(
                                shortcut = shortcut,
                                editMode = edit.editMode,
                                selected = shortcut != null && shortcut.id == edit.selectedId,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                onTap = {
                                    when {
                                        shortcut == null && edit.editMode -> viewModel.onEditTapEmpty(page, slot)
                                        shortcut != null && edit.editMode -> viewModel.onEditTapFilled(shortcut)
                                        shortcut != null -> viewModel.run(shortcut)
                                    }
                                },
                                onHide = { shortcut?.let { viewModel.hide(it) } },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(Dimens.gapSmall))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                IconButton(onClick = { viewModel.prevPage() }, enabled = page > 0) {
                    Icon(
                        Icons.Filled.ChevronLeft,
                        contentDescription = "Previous page",
                        tint = if (page > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(horizontal = Dimens.gapMedium)) {
                    repeat(layout.pageCount) { p ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    if (p == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    CircleShape,
                                ),
                        )
                    }
                }
                IconButton(onClick = { viewModel.nextPage() }, enabled = page < layout.pageCount - 1) {
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = "Next page",
                        tint = if (page < layout.pageCount - 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (edit.pickerTarget != null) {
            HiddenShortcutPicker(
                hidden = hidden,
                onPick = { viewModel.placeHiddenShortcut(it) },
                onDismiss = { viewModel.closePicker() },
            )
        }
    }
}

@Composable
private fun GridTile(
    shortcut: CodingShortcut?,
    editMode: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onHide: () -> Unit,
) {
    val (interactionSource, scale) = rememberPressScale(0.94f)
    val shape = RoundedCornerShape(Dimens.cardCorner)
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        editMode -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(
                if (shortcut != null) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent,
                shape,
            )
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onTap),
        contentAlignment = Alignment.Center,
    ) {
        if (shortcut != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    codingIconFor(shortcut.icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    shortcut.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            if (editMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(18.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                        .clickable(onClick = onHide),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Hide",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        } else if (editMode) {
            Icon(
                Icons.Filled.Add,
                contentDescription = "Add shortcut here",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alpha(0.6f),
            )
        }
    }
}

@Composable
private fun HiddenShortcutPicker(hidden: List<CodingShortcut>, onPick: (CodingShortcut) -> Unit, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        SofaCard(
            modifier = Modifier
                .width(360.dp)
                .fillMaxHeight(0.8f)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {},
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Add a hidden shortcut", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
            }
            if (hidden.isEmpty()) {
                EmptyState(Icons.Filled.VisibilityOff, "Nothing hidden", subtitle = "Hide a tile from the grid to bring it back here")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(hidden, key = { it.id }) { shortcut ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onPick(shortcut) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(codingIconFor(shortcut.icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text(shortcut.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
            }
        }
    }
}
