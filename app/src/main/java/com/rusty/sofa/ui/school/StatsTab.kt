package com.rusty.sofa.ui.school

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rusty.sofa.ui.components.IconBadge
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.util.formatDurationShort

@Composable
fun StatsTab(state: SchoolUiState) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
        StatCard(Icons.Filled.CheckCircle, "Sessions completed", "${state.stats.sessionsCompleted}", Modifier.weight(1f))
        StatCard(Icons.Filled.Today, "Studied today", formatDurationShort(state.stats.studyMillisToday), Modifier.weight(1f))
        StatCard(Icons.Filled.CalendarViewWeek, "Studied this week", formatDurationShort(state.stats.studyMillisThisWeek), Modifier.weight(1f))
        StatCard(Icons.Filled.LocalFireDepartment, "Current streak", "${state.stats.currentStreakDays} day(s)", Modifier.weight(1f))
    }
}

@Composable
private fun StatCard(icon: ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    SofaCard(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconBadge(icon, size = 44.dp)
            Spacer(Modifier.height(Dimens.gapSmall))
            Text(value, style = MaterialTheme.typography.headlineLarge)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
