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
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rusty.sofa.timer.TimerRunState
import com.rusty.sofa.ui.components.BigActionButton
import com.rusty.sofa.ui.components.IconBadge
import com.rusty.sofa.ui.components.PriorityDot
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.util.formatDueDate
import java.time.LocalDate

@Composable
fun OverviewTab(viewModel: SchoolViewModel, state: SchoolUiState) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                val isActive = state.timer.runState == TimerRunState.RUNNING || state.timer.runState == TimerRunState.PAUSED
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        if (state.timer.runState == TimerRunState.PAUSED) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        size = 36.dp,
                        containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.padding(start = 10.dp)) {
                        Text("Current session", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (isActive) {
                            Text(
                                "${state.timer.label} · ${if (state.timer.runState == TimerRunState.PAUSED) "Paused" else "Running"}",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        } else {
                            Text("No active session", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            val next = state.assignments.filterNot { it.completed }.minByOrNull { it.dueDateEpochDay * 10_000 + it.dueTimeMinutes }
            val today = state.assignments.filterNot { it.completed }
                .filter { it.dueDateEpochDay == LocalDate.now().toEpochDay() }
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text("Assignments", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                if (next != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PriorityDot(next.priority)
                        Text(
                            "${next.name} (${formatDueDate(next.dueDateEpochDay)})",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                } else {
                    Text("Nothing due", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(4.dp))
                Text("Due today: ${today.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            SofaCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Text("Streak", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Dimens.gapSmall))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        Icons.Filled.LocalFireDepartment,
                        size = 40.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (state.stats.currentStreakDays > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.padding(start = 10.dp)) {
                        Text("${state.stats.currentStreakDays} day(s)", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${state.stats.sessionsCompleted} sessions total",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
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
                onAccent = MaterialTheme.colorScheme.onSecondary,
                onClick = { viewModel.finishStudying() },
            )
        }
    }
}
