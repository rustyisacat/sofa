package com.rusty.sofa.ui.school

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
import com.rusty.sofa.ui.components.PillButton
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.theme.Dimens
import java.time.LocalDate

@Composable
fun TasksTab(viewModel: SchoolViewModel, state: SchoolUiState) {
    var text by remember { mutableStateOf("") }
    val today = LocalDate.now().toEpochDay()

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        SofaCard(modifier = Modifier.weight(1f).fillMaxSize()) {
            Text("All tasks", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(Dimens.gapSmall))
            val sorted = state.todos.sortedWith(compareBy({ it.completed }, { it.priority.ordinal * -1 }))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(sorted, key = { it.id }) { t ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = t.completed, onCheckedChange = { viewModel.setTodoCompleted(t.id, it) })
                        Text(
                            t.text,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (t.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        IconButton(onClick = { viewModel.deleteTodo(t.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.width(280.dp), verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text("Today's tasks", style = MaterialTheme.typography.titleMedium)
                val todaysTasks = state.todos.filter { !it.completed && (it.dueDateEpochDay == null || it.dueDateEpochDay == today) }
                if (todaysTasks.isEmpty()) {
                    Text("Nothing due today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    todaysTasks.take(5).forEach {
                        Text("• ${it.text}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text("Add task", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(Dimens.gapSmall))
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Task") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(Dimens.gapSmall))
                PillButton(
                    label = "Add",
                    onClick = { if (text.isNotBlank()) { viewModel.addTodo(text); text = "" } },
                )
            }
        }
    }
}
