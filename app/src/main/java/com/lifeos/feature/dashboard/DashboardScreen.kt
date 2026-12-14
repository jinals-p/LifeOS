package com.lifeos.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.core.designsystem.LifeOsCard
import com.lifeos.core.designsystem.LifeOsSpacing
import com.lifeos.core.designsystem.LifeOsTheme
import com.lifeos.domain.model.Task
import com.lifeos.domain.model.TaskPriority
import com.lifeos.feature.tasks.TaskCard
import java.time.Instant
import java.time.ZoneId

@Composable
fun DashboardRoute(
    onAddTask: () -> Unit,
    onViewAllTasks: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenCalendar: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardScreen(
        state = uiState,
        onAddTask = onAddTask,
        onViewAllTasks = onViewAllTasks,
        onOpenHabits = onOpenHabits,
        onOpenCalendar = onOpenCalendar,
        onToggleTask = viewModel::setTaskCompleted,
        onRetry = viewModel::retry,
    )
}

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onAddTask: () -> Unit,
    onViewAllTasks: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenCalendar: () -> Unit,
    onToggleTask: (Long, Boolean) -> Unit,
    onRetry: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.padding(horizontal = LifeOsSpacing.lg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = LifeOsSpacing.lg, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(LifeOsSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(state.greeting, style = MaterialTheme.typography.headlineMedium)
                Text(state.dateLabel, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            QuickActions(onAddTask, onViewAllTasks, onOpenHabits, onOpenCalendar)
        }
        if (state.isLoading) {
            item { CircularProgressIndicator(Modifier.fillMaxWidth().wrapContentWidth().padding(24.dp)) }
        } else if (state.errorMessage != null) {
            item { DashboardError(state.errorMessage, onRetry) }
        } else {
            item { TodayProgressCard(state) }
            item {
                SectionHeader("Today's tasks", "${state.pendingToday} pending", onViewAllTasks)
            }
            if (state.todayTasks.isEmpty()) {
                item { EmptyTasksCard("Nothing due today", "Add a task and it will appear in your daily plan.", onAddTask) }
            } else {
                items(state.todayTasks, key = { it.task.id }) { item ->
                    TaskCard(item.task, item.isOverdue, { checked -> onToggleTask(item.task.id, checked) })
                }
            }
            item { SectionHeader("Coming up", "Next tasks") }
            if (state.upcomingTasks.isEmpty()) {
                item { EmptyTasksCard("You're all caught up", "Upcoming tasks will appear here.", onViewAllTasks) }
            } else {
                items(state.upcomingTasks, key = { "upcoming-${it.task.id}" }) { item ->
                    TaskCard(item.task, item.isOverdue, { checked -> onToggleTask(item.task.id, checked) })
                }
            }
        }
    }
}

@Composable
private fun QuickActions(onAdd: () -> Unit, onTasks: () -> Unit, onHabits: () -> Unit, onCalendar: () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(onClick = onAdd, label = { Text("Add task") }, leadingIcon = { Icon(Icons.Rounded.Add, null) })
        AssistChip(onClick = onTasks, label = { Text("All tasks") }, leadingIcon = { Icon(Icons.Rounded.TaskAlt, null) })
        AssistChip(onClick = onHabits, label = { Text("Habits") }, leadingIcon = { Icon(Icons.Rounded.Spa, null) })
        AssistChip(onClick = onCalendar, label = { Text("Calendar") }, leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null) })
    }
}

@Composable
private fun TodayProgressCard(state: DashboardUiState) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(LifeOsSpacing.lg), verticalArrangement = Arrangement.spacedBy(LifeOsSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.TaskAlt, null, tint = MaterialTheme.colorScheme.primary)
                Text("Today's progress", style = MaterialTheme.typography.titleMedium)
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                Text("${(state.progress * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ProgressStat("Total", state.totalToday)
                ProgressStat("Done", state.completedToday)
                ProgressStat("Pending", state.pendingToday)
            }
        }
    }
}

@Composable
private fun ProgressStat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionHeader(title: String, trailing: String, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (onAction != null) TextButton(onClick = onAction) { Text(trailing) }
        else Text(trailing, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyTasksCard(title: String, message: String, action: () -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(LifeOsSpacing.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = action) { Text("Get started") }
        }
    }
}

@Composable
private fun DashboardError(message: String, retry: () -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(LifeOsSpacing.md), verticalAlignment = Alignment.CenterVertically) {
            Text(message, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = retry) { Icon(Icons.Rounded.Refresh, null); Text("Retry") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardPreview() {
    val now = Instant.parse("2026-12-14T09:00:00Z")
    val state = DashboardUiState.fromTasks(
        listOf(Task(title = "Review weekly priorities", dueDate = now.plusSeconds(3600), priority = TaskPriority.HIGH)),
        now,
        ZoneId.of("UTC"),
    )
    LifeOsTheme(darkTheme = false) {
        DashboardScreen(state, {}, {}, {}, {}, { _, _ -> }, {})
    }
}
