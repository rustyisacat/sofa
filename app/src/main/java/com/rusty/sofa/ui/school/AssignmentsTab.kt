package com.rusty.sofa.ui.school

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Checkbox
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
import com.rusty.sofa.data.model.Priority
import com.rusty.sofa.ui.components.PillButton
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.util.formatDueDate
import java.time.LocalDate

@Composable
fun AssignmentsTab(viewModel: SchoolViewModel, state: SchoolUiState) {
    var name by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var daysOut by remember { mutableStateOf(1) }
    var priority by remember { mutableStateOf(Priority.MEDIUM) }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        SofaCard(modifier = Modifier.weight(1f).fillMaxSize()) {
            Text("Assignments", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(Dimens.gapSmall))
            val sorted = state.assignments.sortedWith(
                compareBy({ it.completed }, { it.dueDateEpochDay }, { it.dueTimeMinutes }),
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(sorted, key = { it.id }) { a ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = a.completed,
                            onCheckedChange = { viewModel.setAssignmentCompleted(a.id, it) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                a.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (a.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "${a.subject} · due ${formatDueDate(a.dueDateEpochDay)} · ${a.priority.name.lowercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { viewModel.deleteAssignment(a.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }

        SofaCard(modifier = Modifier.width(280.dp).fillMaxHeight()) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text("New assignment", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(Dimens.gapSmall))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("Subject") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Dimens.gapSmall))
            Text("Due in $daysOut day(s)", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(0, 1, 3, 7).forEach { d ->
                    PillButton(label = if (d == 0) "Today" else "${d}d", selected = daysOut == d, onClick = { daysOut = d })
                }
            }
            Spacer(Modifier.height(Dimens.gapSmall))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Priority.entries.forEach { p ->
                    PillButton(label = p.name.lowercase(), selected = priority == p, onClick = { priority = p })
                }
            }
            Spacer(Modifier.height(Dimens.gapMedium))
            PillButton(
                label = "Add",
                onClick = {
                    if (name.isNotBlank()) {
                        viewModel.newAssignment(
                            name = name,
                            subject = subject,
                            description = "",
                            dueDate = LocalDate.now().plusDays(daysOut.toLong()),
                            dueTimeMinutes = 23 * 60 + 59,
                            priority = priority,
                        )
                        name = ""
                        subject = ""
                    }
                },
            )
            }
        }
    }
}
