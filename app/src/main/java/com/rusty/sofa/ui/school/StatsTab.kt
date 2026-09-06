package com.rusty.sofa.ui.school

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.util.formatDurationShort

@Composable
fun StatsTab(state: SchoolUiState) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        StatCard("Sessions completed", "${state.stats.sessionsCompleted}", Modifier.weight(1f))
        StatCard("Studied today", formatDurationShort(state.stats.studyMillisToday), Modifier.weight(1f))
        StatCard("Studied this week", formatDurationShort(state.stats.studyMillisThisWeek), Modifier.weight(1f))
        StatCard("Current streak", "${state.stats.currentStreakDays} day(s)", Modifier.weight(1f))
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    SofaCard(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.headlineLarge)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
