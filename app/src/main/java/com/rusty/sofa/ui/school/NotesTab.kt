package com.rusty.sofa.ui.school

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.rusty.sofa.ui.components.EmptyState
import com.rusty.sofa.ui.components.PillButton
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.theme.Dimens

@Composable
fun NotesTab(viewModel: SchoolViewModel, state: SchoolUiState) {
    var draft by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }

    val visible = state.notes
        .filter { search.isBlank() || it.text.contains(search, ignoreCase = true) }
        .sortedByDescending { it.updatedAtEpochMillis }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        SofaCard(modifier = Modifier.weight(1f).fillMaxSize()) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search notes") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            if (visible.isEmpty()) {
                EmptyState(Icons.Filled.NoteAlt, "No notes yet", subtitle = "Tap, type, save on the right")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(visible, key = { it.id }) { n ->
                        val isEditing = editingId == n.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isEditing) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { draft = n.text; editingId = n.id }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                n.text,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isEditing) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                            )
                            IconButton(onClick = { viewModel.deleteNote(n.id) }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete",
                                    tint = if (isEditing) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.width(300.dp), verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (editingId == null) "New note" else "Editing note",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Dimens.gapSmall))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Tap, type, save") },
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                )
                Spacer(Modifier.height(Dimens.gapSmall))
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                    PillButton(
                        label = "Save",
                        onClick = {
                            if (draft.isNotBlank()) {
                                viewModel.saveNote(editingId, draft)
                                draft = ""
                                editingId = null
                            }
                        },
                    )
                    if (editingId != null) {
                        PillButton(label = "New", onClick = { draft = ""; editingId = null })
                    }
                }
            }
        }
    }
}
