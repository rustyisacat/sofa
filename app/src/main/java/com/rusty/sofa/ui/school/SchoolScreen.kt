package com.rusty.sofa.ui.school

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rusty.sofa.ui.components.PillButton
import com.rusty.sofa.ui.theme.Dimens

private enum class SchoolTab { OVERVIEW, POMODORO, ASSIGNMENTS, TASKS, NOTES, STATS }

@Composable
fun SchoolScreen(viewModel: SchoolViewModel, onBack: () -> Unit) {
    var tab by remember { mutableStateOf(SchoolTab.OVERVIEW) }
    val state by viewModel.uiState.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(Dimens.screenPadding)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("School Mode", style = MaterialTheme.typography.headlineMedium)
        }
        Spacer(Modifier.height(Dimens.gapSmall))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
            SchoolTab.entries.forEach {
                PillButton(label = it.label(), selected = tab == it, onClick = { tab = it })
            }
        }
        Spacer(Modifier.height(Dimens.gapSmall))
        Row(modifier = Modifier.fillMaxSize()) {
            when (tab) {
                SchoolTab.OVERVIEW -> OverviewTab(viewModel, state)
                SchoolTab.POMODORO -> PomodoroTab(viewModel, state)
                SchoolTab.ASSIGNMENTS -> AssignmentsTab(viewModel, state)
                SchoolTab.TASKS -> TasksTab(viewModel, state)
                SchoolTab.NOTES -> NotesTab(viewModel, state)
                SchoolTab.STATS -> StatsTab(state)
            }
        }
    }
}

private fun SchoolTab.label() = when (this) {
    SchoolTab.OVERVIEW -> "Overview"
    SchoolTab.POMODORO -> "Pomodoro"
    SchoolTab.ASSIGNMENTS -> "Assignments"
    SchoolTab.TASKS -> "Tasks"
    SchoolTab.NOTES -> "Notes"
    SchoolTab.STATS -> "Stats"
}
