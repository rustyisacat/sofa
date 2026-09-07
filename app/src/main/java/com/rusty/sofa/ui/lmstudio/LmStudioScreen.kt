package com.rusty.sofa.ui.lmstudio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.rusty.sofa.ui.components.ScreenHeader
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.ui.theme.SofaColors
import kotlinx.coroutines.delay

@Composable
fun LmStudioScreen(viewModel: LmStudioViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(Dimens.screenPadding)) {
        ScreenHeader(title = "LM Studio", onBack = onBack)
        Text(
            state.lastMessage.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = when (state.lastResult) {
                LmStudioResult.SUCCESS -> SofaColors.current.success
                LmStudioResult.FAILURE -> SofaColors.current.danger
                LmStudioResult.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            minLines = 1,
        )
        Spacer(Modifier.height(Dimens.gapSmall))
        OutlinedButton(
            onClick = { viewModel.unloadAll() },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SofaColors.current.danger),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.height(18.dp))
                Text(if (state.busyKey == LmStudioModels.UNLOAD_ALL_KEY) "Unloading…" else "Unload All Models")
            }
        }
        Spacer(Modifier.height(Dimens.gapMedium))
        LazyColumn(
            modifier = Modifier.fillMaxSize().weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapSmall),
        ) {
            items(LmStudioModels.ALL, key = { it.key }) { model ->
                LmStudioModelRow(
                    model = model,
                    note = state.notes[model.key].orEmpty(),
                    loading = state.busyKey == model.key,
                    loaded = model.key in state.loadedKeys,
                    enabled = !state.busy,
                    onLoad = { viewModel.load(model) },
                    onNoteChange = { viewModel.updateNote(model.key, it) },
                )
            }
        }
    }
}

@Composable
private fun LmStudioModelRow(
    model: LmStudioModelDef,
    note: String,
    loading: Boolean,
    loaded: Boolean,
    enabled: Boolean,
    onLoad: () -> Unit,
    onNoteChange: (String) -> Unit,
) {
    var noteText by remember(model.key) { mutableStateOf(note) }
    // remember(model.key) only re-seeds noteText if the key itself changes -
    // it won't pick up `note` arriving late from settingsRepository.settings'
    // first real emission (a beat after this row's first composition, same
    // race as HomeViewModel's weather bug). Sync from upstream until the
    // user actually starts typing, so a screen opened right after a save
    // shows the real note instead of a blank field.
    var userEdited by remember(model.key) { mutableStateOf(false) }
    LaunchedEffect(note) {
        if (!userEdited) noteText = note
    }

    // Debounced save: writing to DataStore on every keystroke would be
    // wasteful and can visibly lag typing on this device - wait for a short
    // pause instead, same tradeoff as any other free-text field in Sofa.
    LaunchedEffect(noteText) {
        if (noteText == note) return@LaunchedEffect
        delay(500)
        onNoteChange(noteText)
    }

    SofaCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                Text(
                    model.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (loaded) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(SofaColors.current.success, CircleShape),
                        )
                        Text("Loaded", style = MaterialTheme.typography.labelSmall, color = SofaColors.current.success)
                    }
                }
            }
            Button(onClick = onLoad, enabled = enabled) { Text(if (loading) "Loading…" else "Load") }
        }
        Spacer(Modifier.height(Dimens.gapSmall))
        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it; userEdited = true },
            placeholder = { Text("What's this model for?", style = MaterialTheme.typography.bodySmall) },
            textStyle = MaterialTheme.typography.bodySmall,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedTextColor = SofaColors.current.faintText,
            ),
        )
    }
}
