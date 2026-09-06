package com.rusty.sofa.ui.school

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rusty.sofa.timer.TimerKind
import com.rusty.sofa.timer.TimerRunState
import com.rusty.sofa.ui.components.CircularTimer
import com.rusty.sofa.ui.components.PillButton
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.util.formatMillisClock
import kotlinx.coroutines.delay

@Composable
fun PomodoroTab(viewModel: SchoolViewModel, state: SchoolUiState) {
    var remaining by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.timer) {
        while (state.timer.runState == TimerRunState.RUNNING) {
            remaining = viewModel.timerManager.remainingMillisNow()
            delay(200)
        }
        remaining = viewModel.timerManager.remainingMillisNow()
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        SofaCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
            val phaseLabel = when (state.timer.kind) {
                TimerKind.POMODORO_STUDY -> "Focus"
                TimerKind.POMODORO_SHORT_BREAK -> "Short break"
                TimerKind.POMODORO_LONG_BREAK -> "Long break"
                else -> "Pomodoro"
            }
            val progress = if (state.timer.totalMillis > 0) remaining.toFloat() / state.timer.totalMillis else 0f
            Column(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(phaseLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                CircularTimer(progress = progress, size = 148.dp, strokeWidth = 9.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            formatMillisClock(remaining),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "${state.timer.pomodoroSessionsCompleted} done",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(Dimens.gapSmall))
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                    when (state.timer.runState) {
                        TimerRunState.RUNNING -> PillButton("Pause", icon = Icons.Filled.Pause, onClick = { viewModel.pauseTimer() })
                        TimerRunState.PAUSED -> PillButton("Resume", icon = Icons.Filled.PlayArrow, onClick = { viewModel.resumeTimer() })
                        TimerRunState.FINISHED -> PillButton("Next", icon = Icons.Filled.SkipNext, selected = true, onClick = { viewModel.advancePomodoro() })
                        else -> PillButton("Start", icon = Icons.Filled.PlayArrow, selected = true, onClick = { viewModel.startPomodoro() })
                    }
                    PillButton("Reset", icon = Icons.Filled.Stop, onClick = { viewModel.resetTimer() })
                }
                if (state.timer.runState == TimerRunState.FINISHED) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "$phaseLabel finished — tap Next to continue",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text("Custom timer", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Dimens.gapSmall))
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                    listOf(5, 10, 15, 25, 45).forEach { minutes ->
                        PillButton(label = "${minutes}m", onClick = { viewModel.startCustomCountdown(minutes) })
                    }
                }
            }
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text("Stopwatch", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Dimens.gapSmall))
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                    PillButton(label = "Start", onClick = { viewModel.startStopwatch() })
                    PillButton(label = "Pause/Resume", onClick = {
                        if (state.timer.runState == TimerRunState.RUNNING) viewModel.pauseTimer() else viewModel.resumeTimer()
                    })
                    PillButton(label = "Reset", onClick = { viewModel.resetTimer() })
                }
            }
            SofaCard(modifier = Modifier.fillMaxWidth()) {
                Text("Pomodoro durations", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Dimens.gapSmall))
                Text(
                    "${state.pomodoroConfig.studyMinutes}m focus / ${state.pomodoroConfig.shortBreakMinutes}m short / " +
                        "${state.pomodoroConfig.longBreakMinutes}m long, every ${state.pomodoroConfig.sessionsBeforeLongBreak} sessions",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Edit in Settings > School", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
