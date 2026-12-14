package com.lifeos.feature.habits

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.core.designsystem.LifeOsCard
import com.lifeos.core.designsystem.LifeOsSpacing
import com.lifeos.core.designsystem.LifeOsTheme
import com.lifeos.domain.model.Habit
import com.lifeos.domain.model.HabitFrequency
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun HabitsRoute(viewModel: HabitsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var editorHabit by remember { mutableStateOf<Habit?>(null) }
    var editorVisible by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Habit?>(null) }
    var pendingHabitSave by remember { mutableStateOf<Pair<Habit?, HabitEditorInput>?>(null) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val pending = pendingHabitSave
        pendingHabitSave = null
        if (pending != null) {
            viewModel.saveHabit(pending.first, pending.second)
            if (!granted) coroutineScope.launch {
                snackbarHostState.showSnackbar("Habit saved. Allow notifications for LifeOS to receive its scheduled reminder.")
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.habitSaved.collect {
            editorVisible = false
            editorHabit = null
        }
    }

    HabitsScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onAdd = { editorHabit = null; editorVisible = true },
        onEdit = { editorHabit = it; editorVisible = true },
        onDelete = { pendingDelete = it },
        onActiveChange = viewModel::setActive,
        onComplete = viewModel::setCompleted,
        onHistory = viewModel::selectHistoryHabit,
        onMonthChange = viewModel::changeHistoryMonth,
        onDismissError = viewModel::dismissError,
        onRetry = viewModel::retry,
    )

    if (editorVisible) {
        HabitEditorSheet(editorHabit, state.isSaving, state.errorMessage, onDismiss = { editorVisible = false }) { habit, input ->
            val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                input.preferredReminderTime != null &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) {
                pendingHabitSave = habit to input
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.saveHabit(habit, input)
            }
        }
    }
    pendingDelete?.let { habit ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete habit?") },
            text = { Text("Delete ${habit.name} and its completion history? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteHabit(habit.id); pendingDelete = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun HabitsScreen(
    state: HabitsUiState,
    snackbarHostState: SnackbarHostState,
    onAdd: () -> Unit,
    onEdit: (Habit) -> Unit,
    onDelete: (Habit) -> Unit,
    onActiveChange: (Habit, Boolean) -> Unit,
    onComplete: (Long, Boolean) -> Unit,
    onHistory: (Long?) -> Unit,
    onMonthChange: (LocalDate) -> Unit,
    onDismissError: () -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = { FloatingActionButton(onClick = onAdd) { Icon(Icons.Rounded.Add, "Create habit") } },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = LifeOsSpacing.lg),
            contentPadding = PaddingValues(top = LifeOsSpacing.lg, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(LifeOsSpacing.md),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Habits", style = MaterialTheme.typography.headlineMedium)
                    Text("Small steps, repeated with care.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (state.errorMessage != null) {
                item { ErrorBanner(state.errorMessage, onDismissError, onRetry) }
            }
            if (state.isLoading) {
                item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            } else {
                item { HabitOverview(state) }
                item { SectionTitle("Your routine", "${state.totalActive} active") }
                if (state.cards.isEmpty()) {
                    item { HabitEmptyState(onAdd) }
                } else {
                    items(state.cards, key = { it.habit.id }) { card ->
                        HabitCard(
                            state = card,
                            onComplete = { onComplete(card.habit.id, !card.isCompletedToday) },
                            onEdit = { onEdit(card.habit) },
                            onDelete = { onDelete(card.habit) },
                            onActiveChange = { onActiveChange(card.habit, it) },
                            onHistory = { onHistory(card.habit.id) },
                        )
                    }
                }
                if (state.inactiveHabits.isNotEmpty()) {
                    item { SectionTitle("Paused habits", "${state.inactiveHabits.size}") }
                    items(state.inactiveHabits, key = { "paused-${it.id}" }) { habit ->
                        InactiveHabitCard(habit, onEdit, onDelete) { onActiveChange(habit, true) }
                    }
                }
                item { AnalyticsSection(state) }
                state.historyHabitId?.let { id ->
                    val habitName = (state.cards.map { it.habit } + state.inactiveHabits).firstOrNull { it.id == id }?.name ?: "Habit history"
                    item { HistorySection(habitName, state, onMonthChange) }
                }
            }
        }
    }
}

@Composable
private fun HabitOverview(state: HabitsUiState) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(LifeOsSpacing.lg), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Today's rhythm", style = MaterialTheme.typography.titleLarge)
                    Text("${state.completedToday} of ${state.completedToday + state.remainingToday} scheduled habits complete", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${state.dailyRate.percentage}%", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(
                progress = { state.dailyRate.completed.toFloat().let { if (state.dailyRate.scheduled == 0) 0f else it / state.dailyRate.scheduled } },
                Modifier.fillMaxWidth().clip(CircleShape),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatPill("Active", state.totalActive)
                StatPill("Done", state.completedToday)
                StatPill("To go", state.remainingToday)
                StatPill("Best streak", state.longestStreak)
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionTitle(title: String, trailing: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        Text(trailing, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HabitCard(
    state: HabitCardState,
    onComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onActiveChange: (Boolean) -> Unit,
    onHistory: () -> Unit,
) {
    var menuOpen by remember(state.habit.id) { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth().animateContentSize(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(LifeOsSpacing.md), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(
                    onClick = onComplete,
                    enabled = state.isScheduledToday,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                ) {
                    AnimatedContent(state.isCompletedToday, label = "habit-completion") { done ->
                        Icon(if (done) Icons.Rounded.Check else Icons.Rounded.Spa, contentDescription = if (done) "Undo completion" else "Mark complete")
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(state.habit.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            !state.isScheduledToday -> "Rest day · ${scheduleLabel(state.habit)}"
                            state.isCompletedToday -> "Done for today"
                            else -> "Today's habit · ${scheduleLabel(state.habit)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.isCompletedToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StreakBadge(state.streak.current)
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, "Habit actions") }
                    DropdownMenu(menuOpen, { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("History") }, leadingIcon = { Icon(Icons.Rounded.History, null) }, onClick = { menuOpen = false; onHistory() })
                        DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menuOpen = false; onEdit() })
                        DropdownMenuItem(text = { Text("Pause") }, onClick = { menuOpen = false; onActiveChange(false) })
                        DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) }, onClick = { menuOpen = false; onDelete() })
                    }
                }
            }
            if (state.habit.description.isNotBlank()) {
                Text(state.habit.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("This week", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("${state.weeklyCompleted}/${state.weeklyScheduled}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                state.weeklyDays.forEach { day -> WeekdayDot(day) }
            }
            if (state.weeklyScheduled > 0) {
                LinearProgressIndicator(
                    progress = { state.weeklyCompleted.toFloat() / state.weeklyScheduled },
                    Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                    color = MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
            if (state.habit.preferredReminderTime != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.NotificationsNone, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Reminder · ${formatHabitTime(state.habit.preferredReminderTime)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun WeekdayDot(day: HabitDayStatus) {
    val color = when {
        day.isCompleted -> MaterialTheme.colorScheme.primary
        day.date == LocalDate.now() -> MaterialTheme.colorScheme.secondaryContainer
        day.isScheduled -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(day.date.dayOfWeek.name.take(1), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.size(24.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            if (day.isCompleted) Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
            else if (day.date == LocalDate.now()) Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        }
    }
}

@Composable
private fun StreakBadge(count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.RestartAlt, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
            Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Text("streak", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InactiveHabitCard(habit: Habit, onEdit: (Habit) -> Unit, onDelete: (Habit) -> Unit, onActivate: () -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(habit.name, style = MaterialTheme.typography.titleSmall)
                Text("Paused · ${scheduleLabel(habit)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onActivate) { Text("Resume") }
            Box {
                var expanded by remember { mutableStateOf(false) }
                IconButton(onClick = { expanded = true }) { Icon(Icons.Rounded.MoreVert, "Paused habit actions") }
                DropdownMenu(expanded, { expanded = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { expanded = false; onEdit(habit) })
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { expanded = false; onDelete(habit) })
                }
            }
        }
    }
}

@Composable
private fun AnalyticsSection(state: HabitsUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(LifeOsSpacing.sm)) {
        SectionTitle("Your progress", "Habit analytics")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RateCard("This week", state.weeklyRate, Modifier.weight(1f))
            RateCard("This month", state.monthlyRate, Modifier.weight(1f))
        }
        LifeOsCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(LifeOsSpacing.md), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Weekly rhythm", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    state.cards.flatMap { it.weeklyDays }.groupBy { it.date }.toSortedMap().forEach { (date, days) ->
                        val scheduled = days.count(HabitDayStatus::isScheduled)
                        val complete = days.count { it.isScheduled && it.isCompleted }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.width(24.dp).height(64.dp), contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.fillMaxWidth().height(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
                                if (scheduled > 0) Box(
                                    Modifier.fillMaxWidth().height((64f * complete / scheduled).coerceAtLeast(if (complete > 0) 7f else 0f).dp)
                                        .clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                )
                            }
                            Text(date.dayOfWeek.name.take(1), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text("Best current habit streak: ${state.longestStreak} days", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RateCard(title: String, rate: com.lifeos.domain.habit.HabitRate, modifier: Modifier = Modifier) {
    LifeOsCard(modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${rate.percentage}%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("${rate.completed} of ${rate.scheduled} check-ins", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HistorySection(title: String, state: HabitsUiState, onMonthChange: (LocalDate) -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(LifeOsSpacing.md), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("History", style = MaterialTheme.typography.titleLarge)
                    Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onMonthChange(state.historyMonth.minusMonths(1)) }) { Icon(Icons.Rounded.ArrowBackIosNew, "Previous month") }
                Text(state.historyMonth.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())), style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = { onMonthChange(state.historyMonth.plusMonths(1)) }, enabled = state.historyMonth < LocalDate.now().withDayOfMonth(1)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, "Next month")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            val offset = state.historyDays.firstOrNull()?.date?.dayOfWeek?.value?.minus(1) ?: 0
            val cells: List<HabitDayStatus?> = List(offset) { null } + state.historyDays
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    (week + List(7 - week.size) { null }).forEach { day ->
                        Box(Modifier.weight(1f).height(38.dp), contentAlignment = Alignment.Center) {
                            if (day != null) {
                                val color = when {
                                    day.isCompleted -> MaterialTheme.colorScheme.primary
                                    day.isScheduled && day.date < LocalDate.now() -> MaterialTheme.colorScheme.errorContainer
                                    day.date == LocalDate.now() -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                                Box(Modifier.size(32.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                                    Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.labelMedium,
                                        color = if (day.isCompleted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(MaterialTheme.colorScheme.primary, "Completed")
                LegendDot(MaterialTheme.colorScheme.errorContainer, "Missed")
                LegendDot(MaterialTheme.colorScheme.secondaryContainer, "Today")
            }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HabitEmptyState(onAdd: () -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Spa, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Text("Start with one small habit", style = MaterialTheme.typography.titleMedium)
            Text("Choose something simple you can repeat. Your progress stays on this device.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onAdd) { Text("Create a habit") }
        }
    }
}

@Composable
private fun ErrorBanner(message: String, dismiss: () -> Unit, retry: () -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = dismiss) { Text("Dismiss") }
            if (message.contains("load", ignoreCase = true)) TextButton(onClick = retry) { Text("Retry") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HabitEditorSheet(
    existing: Habit?,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (Habit?, HabitEditorInput) -> Unit,
) {
    val context = LocalContext.current
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember(existing?.id) { mutableStateOf(existing?.description.orEmpty()) }
    var frequency by remember(existing?.id) { mutableStateOf(existing?.frequency ?: HabitFrequency.DAILY) }
    var selectedDays by remember(existing?.id) { mutableStateOf(existing?.selectedDays ?: DayOfWeek.entries.toSet()) }
    var reminderTime by remember(existing?.id) { mutableStateOf(existing?.preferredReminderTime) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().imePadding().padding(horizontal = LifeOsSpacing.lg).verticalScroll(rememberScrollState()).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(if (existing == null) "Create a habit" else "Edit habit", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Habit name *") }, singleLine = true, isError = name.isBlank())
            OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Description (optional)") }, minLines = 2, maxLines = 4)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Schedule", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(HabitFrequency.DAILY, HabitFrequency.SELECTED_DAYS).forEachIndexed { index, option ->
                        SegmentedButton(selected = frequency == option, onClick = { frequency = option }, shape = SegmentedButtonDefaults.itemShape(index, 2)) {
                            Text(if (option == HabitFrequency.DAILY) "Every day" else "Selected days")
                        }
                    }
                }
            }
            if (frequency == HabitFrequency.SELECTED_DAYS) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        val selected = day in selectedDays
                        FilterChip(selected = selected, onClick = { selectedDays = if (selected) selectedDays - day else selectedDays + day }, label = { Text(day.name.take(1) + day.name.drop(1).take(2).lowercase()) })
                    }
                }
                if (selectedDays.isEmpty()) Text("Choose at least one day", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Reminder notification", style = MaterialTheme.typography.titleSmall)
                    Text(reminderTime?.let(::formatHabitTime) ?: "No reminder time set", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (reminderTime != null) TextButton(onClick = { reminderTime = null }) { Text("Clear") }
                OutlinedButton(onClick = {
                    val initial = reminderTime ?: LocalTime.of(9, 0)
                    TimePickerDialog(context, { _, hour, minute -> reminderTime = LocalTime.of(hour, minute) }, initial.hour, initial.minute, android.text.format.DateFormat.is24HourFormat(context)).show()
                }) { Text(if (reminderTime == null) "Set time" else "Change") }
            }
            if (reminderTime != null) {
                Text("LifeOS will notify you on this habit's scheduled days. Android may delay alerts when precise alarms are unavailable.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (errorMessage != null) Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = { onSave(existing, HabitEditorInput(name, description, frequency, selectedDays, reminderTime)) },
                enabled = name.isNotBlank() && !isSaving && (frequency == HabitFrequency.DAILY || selectedDays.isNotEmpty()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isSaving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(if (existing == null) "Save habit" else "Save changes")
            }
        }
    }
}

private fun formatHabitTime(value: LocalTime) = value.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
private fun scheduleLabel(habit: Habit): String = when (habit.frequency) {
    HabitFrequency.DAILY -> "Every day"
    HabitFrequency.SELECTED_DAYS -> habit.selectedDays.sortedBy(DayOfWeek::getValue).joinToString { it.name.lowercase().replaceFirstChar(Char::uppercase) }
}

@Preview(showBackground = true)
@Composable
private fun HabitOverviewPreview() {
    LifeOsTheme(darkTheme = false) {
        HabitOverview(HabitsUiState(totalActive = 3, completedToday = 1, remainingToday = 2, longestStreak = 8, dailyRate = com.lifeos.domain.habit.HabitRate(1, 3)))
    }
}
