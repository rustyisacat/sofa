package com.rusty.sofa.ui.school

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rusty.sofa.ui.components.BigActionButton
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.timer.TimerRunState
import com.rusty.sofa.util.formatDueDate
import com.rusty.sofa.util.formatMillisClock

@Composable
fun OverviewTab(viewModel: SchoolViewModel, state: SchoolUiState) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text("Current session", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                if (state.timer.runState == TimerRunState.RUNNING || state.timer.runState == TimerRunState.PAUSED) {
                    Text(
                        "${state.timer.label} · ${if (state.timer.runState == TimerRunState.PAUSED) "Paused" else "Running"}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                } else {
                    Text("No active session", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            val next = state.assignments.filterNot { it.completed }.minByOrNull { it.dueDateEpochDay * 10_000 + it.dueTimeMinutes }
            val today = state.assignments.filterNot { it.completed }
                .filter { it.dueDateEpochDay == java.time.LocalDate.now().toEpochDay() }
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text("Assignments", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (next != null) "Next: ${next.name} (${formatDueDate(next.dueDateEpochDay)})" else "Nothing due",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("Due today: ${today.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
                BigActionButton("Start Study", Icons.Filled.Timer, modifier = Modifier.weight(1f), onClick = { viewModel.startStudySession() })
                BigActionButton("Pomodoro", Icons.Filled.Timer, modifier = Modifier.weight(1f), onClick = { viewModel.startPomodoro() })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
                BigActionButton("Lock Laptop", Icons.Filled.Lock, modifier = Modifier.weight(1f), onClick = { viewModel.lockLaptop() })
                BigActionButton("Calculator", Icons.Filled.Calculate, modifier = Modifier.weight(1f), onClick = { viewModel.openCalculatorOnLaptop() })
            }
            BigActionButton(
                "I'm Done Studying",
                Icons.Filled.CheckCircle,
                modifier = Modifier.fillMaxWidth(),
                accent = MaterialTheme.colorScheme.secondary,
                onClick = { viewModel.finishStudying() },
            )
        }
    }
}
