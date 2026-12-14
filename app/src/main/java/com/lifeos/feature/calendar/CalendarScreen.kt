package com.lifeos.feature.calendar

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lifeos.core.designsystem.LifeOsCard
import com.lifeos.core.designsystem.LifeOsSpacing
import com.lifeos.domain.model.CalendarEvent
import com.lifeos.domain.model.Reminder
import com.lifeos.domain.model.ReminderRelatedType
import com.lifeos.domain.model.Task
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.flow.collectLatest

@Composable
fun CalendarRoute(
    onOpenTask: (Long) -> Unit = {},
    viewModel: CalendarViewModel = hiltViewModel(),
    reminderViewModel: ReminderViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val reminderState by reminderViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var editorEvent by remember { mutableStateOf<CalendarEvent?>(null) }
    var eventEditorVisible by rememberSaveable { mutableStateOf(false) }
    var editorReminder by remember { mutableStateOf<Reminder?>(null) }
    var reminderEditorVisible by rememberSaveable { mutableStateOf(false) }
    var pendingEventDelete by remember { mutableStateOf<CalendarEvent?>(null) }
    var pendingReminderDelete by remember { mutableStateOf<Reminder?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) reminderViewModel.setNotificationDeniedInfo()
    }
    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    DisposableEffect(lifecycleOwner, reminderViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) reminderViewModel.refreshExactAlarmAvailability()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.calendarEffects.collectLatest { effect ->
            if (effect == CalendarEffect.EventSaved) { eventEditorVisible = false; editorEvent = null }
        }
    }
    LaunchedEffect(reminderViewModel) {
        reminderViewModel.reminderSaved.collectLatest { reminderEditorVisible = false; editorReminder = null }
    }

    CalendarScreen(
        state = state,
        reminderState = reminderState,
        onPreviousMonth = { viewModel.navigateMonth(-1) },
        onNextMonth = { viewModel.navigateMonth(1) },
        onToday = { viewModel.selectDate(LocalDate.now()) },
        onSelectDate = viewModel::selectDate,
        onAddEvent = { editorEvent = null; eventEditorVisible = true },
        onAddReminder = { editorReminder = null; reminderEditorVisible = true },
        onEditEvent = { editorEvent = it; eventEditorVisible = true },
        onDeleteEvent = { pendingEventDelete = it },
        onEditReminder = { editorReminder = it; reminderEditorVisible = true },
        onDeleteReminder = { pendingReminderDelete = it },
        onReminderEnabled = { reminder, enabled ->
            ensureNotificationPermission()
            reminderViewModel.setEnabled(reminder, enabled)
        },
        onOpenTask = onOpenTask,
        onCompleteTask = viewModel::setTaskCompleted,
        onOpenExactSettings = reminderViewModel::openExactAlarmSettings,
        onRetry = viewModel::retry,
        onRetryReminders = reminderViewModel::retry,
        onClearErrors = { viewModel.clearError(); reminderViewModel.clearMessages() },
    )

    if (eventEditorVisible) {
        EventEditorSheet(editorEvent, state.selectedDate, state.isSaving, state.errorMessage,
            onDismiss = { eventEditorVisible = false }, onSave = viewModel::saveEvent)
    }
    if (reminderEditorVisible) {
        ReminderEditorSheet(editorReminder, state.selectedDate, reminderState.isSaving, reminderState.errorMessage,
            relatedTasks = state.tasks, relatedEvents = state.events, onDismiss = { reminderEditorVisible = false },
            onSave = { existing, input -> ensureNotificationPermission(); reminderViewModel.saveReminder(existing, input) })
    }
    pendingEventDelete?.let { event ->
        AlertDialog(onDismissRequest = { pendingEventDelete = null }, title = { Text("Delete event?") },
            text = { Text("${event.title} will be permanently deleted.") },
            confirmButton = { TextButton(onClick = { viewModel.deleteEvent(event.id); pendingEventDelete = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { pendingEventDelete = null }) { Text("Cancel") } })
    }
    pendingReminderDelete?.let { reminder ->
        AlertDialog(onDismissRequest = { pendingReminderDelete = null }, title = { Text("Delete reminder?") },
            text = { Text("${reminder.title} will be deleted and its scheduled alert cancelled.") },
            confirmButton = { TextButton(onClick = { reminderViewModel.deleteReminder(reminder.id); pendingReminderDelete = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { pendingReminderDelete = null }) { Text("Cancel") } })
    }
}

@Composable
private fun CalendarScreen(
    state: CalendarUiState,
    reminderState: ReminderUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onAddEvent: () -> Unit,
    onAddReminder: () -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onDeleteEvent: (CalendarEvent) -> Unit,
    onEditReminder: (Reminder) -> Unit,
    onDeleteReminder: (Reminder) -> Unit,
    onReminderEnabled: (Reminder, Boolean) -> Unit,
    onOpenTask: (Long) -> Unit,
    onCompleteTask: (Long, Boolean) -> Unit,
    onOpenExactSettings: () -> Unit,
    onRetry: () -> Unit,
    onRetryReminders: () -> Unit,
    onClearErrors: () -> Unit,
) {
    Scaffold(
        floatingActionButton = {
            androidx.compose.material3.FloatingActionButton(onClick = onAddEvent) {
                Icon(Icons.Rounded.Add, contentDescription = "Create calendar event")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = LifeOsSpacing.lg),
            contentPadding = PaddingValues(top = LifeOsSpacing.lg, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(LifeOsSpacing.md),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Calendar", style = MaterialTheme.typography.headlineMedium)
                        Text("Plan your time, one day at a time.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onToday) { Text("Today") }
                }
            }
            state.errorMessage?.let { message -> item { ErrorRow(message, onRetry, onClearErrors, showRetry = true) } }
            reminderState.errorMessage?.let { message -> item { ErrorRow(message, onRetryReminders, onClearErrors, showRetry = true) } }
            reminderState.infoMessage?.let { message -> item { InfoRow(message, onClearErrors) } }
            item { MonthCalendar(state, onPreviousMonth, onNextMonth, onSelectDate) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(state.selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())), style = MaterialTheme.typography.titleLarge)
                        Text("Daily agenda", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onAddEvent) { Icon(Icons.Rounded.Event, null); Text("Event") }
                }
            }
            if (state.isLoading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (state.agenda.isEmpty()) item { AgendaEmpty(onAddEvent) }
            else items(state.agenda, key = { "${it.kind}-${it.id}" }) { entry ->
                AgendaCard(entry, onOpenTask, onCompleteTask, onEditEvent, onDeleteEvent, state.events)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Local reminders", style = MaterialTheme.typography.titleLarge)
                        Text("Alerts stay on this device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onAddReminder) { Icon(Icons.Rounded.NotificationsNone, null); Text("Add") }
                }
            }
            if (!reminderState.exactAlarmAvailable) {
                item {
                    LifeOsCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Reminders may be delayed", style = MaterialTheme.typography.titleSmall)
                            Text("Android may defer alarms while the device is idle. Precise alarm access is optional.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = onOpenExactSettings) { Text("Enable precise reminders") }
                        }
                    }
                }
            }
            if (reminderState.isLoading) item { CircularProgressIndicator() }
            else if (reminderState.reminders.isEmpty()) item { ReminderEmpty(onAddReminder) }
            else items(reminderState.reminders, key = { "reminder-${it.id}" }) { reminder ->
                ReminderCard(reminder, onEditReminder, onDeleteReminder) { onReminderEnabled(reminder, it) }
            }
        }
    }
}

@Composable
private fun MonthCalendar(state: CalendarUiState, onPrevious: () -> Unit, onNext: () -> Unit, onSelect: (LocalDate) -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(LifeOsSpacing.md), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious) { Icon(Icons.Rounded.ArrowBackIosNew, "Previous month") }
                Text(state.month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, "Next month") }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            calendarDays(state.month).chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    (week + List(7 - week.size) { null }).forEach { date ->
                        Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                            if (date != null) CalendarDay(
                                date = date,
                                selected = date == state.selectedDate,
                                today = date == state.today,
                                hasItems = date in state.markedDates,
                                onClick = { onSelect(date) },
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(MaterialTheme.colorScheme.primary, "Selected")
                LegendDot(MaterialTheme.colorScheme.tertiary, "Scheduled")
                LegendDot(MaterialTheme.colorScheme.secondary, "Today")
            }
        }
    }
}

@Composable
private fun CalendarDay(date: LocalDate, selected: Boolean, today: Boolean, hasItems: Boolean, onClick: () -> Unit) {
    val container = when {
        selected -> MaterialTheme.colorScheme.primary
        today -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val foreground = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Column(
        Modifier.size(40.dp).clip(CircleShape).background(container).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium, color = foreground, fontWeight = if (selected || today) FontWeight.Bold else FontWeight.Normal)
        Box(Modifier.size(5.dp).clip(CircleShape).background(if (hasItems) if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.tertiary else container))
    }
}

@Composable
private fun AgendaCard(
    item: CalendarAgendaItem,
    onOpenTask: (Long) -> Unit,
    onCompleteTask: (Long, Boolean) -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onDeleteEvent: (CalendarEvent) -> Unit,
    events: List<CalendarEvent>,
) {
    val event = if (item.kind == AgendaKind.EVENT) events.firstOrNull { it.id == item.id } else null
    LifeOsCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(formatTime(item.start.atZone(ZoneId.systemDefault()).toLocalTime()), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Icon(if (item.kind == AgendaKind.EVENT) Icons.Rounded.Event else Icons.Rounded.TaskAlt, null, Modifier.size(18.dp), tint = if (item.kind == AgendaKind.EVENT) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f).clickable { if (item.kind == AgendaKind.TASK) onOpenTask(item.id) else event?.let(onEditEvent) }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (item.kind == AgendaKind.EVENT) "Event" else "Task${if (item.isCompleted) " · Complete" else " · Pending"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.description.isNotBlank()) Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (item.end != null) Text("Until ${formatTime(item.end.atZone(ZoneId.systemDefault()).toLocalTime())}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (item.kind == AgendaKind.TASK) {
                Checkbox(checked = item.isCompleted, onCheckedChange = { onCompleteTask(item.id, it) })
            } else if (event != null) {
                EventMenu(event, onEditEvent, onDeleteEvent)
            }
        }
    }
}

@Composable
private fun EventMenu(event: CalendarEvent, onEdit: (CalendarEvent) -> Unit, onDelete: (CalendarEvent) -> Unit) {
    var expanded by remember(event.id) { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) { Icon(Icons.Rounded.MoreVert, "Event actions") }
        DropdownMenu(expanded, { expanded = false }) {
            DropdownMenuItem(text = { Text("Edit") }, onClick = { expanded = false; onEdit(event) })
            DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) }, onClick = { expanded = false; onDelete(event) })
        }
    }
}

@Composable
private fun ReminderCard(reminder: Reminder, onEdit: (Reminder) -> Unit, onDelete: (Reminder) -> Unit, onEnabled: (Boolean) -> Unit) {
    var expanded by remember(reminder.id) { mutableStateOf(false) }
    LifeOsCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Alarm, null, tint = MaterialTheme.colorScheme.tertiary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(reminder.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${formatDateTime(reminder.reminderTime.atZone(ZoneId.systemDefault()))} · ${reminder.relatedType.displayName()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = reminder.isEnabled, onCheckedChange = onEnabled)
            Box {
                IconButton(onClick = { expanded = true }) { Icon(Icons.Rounded.MoreVert, "Reminder actions") }
                DropdownMenu(expanded, { expanded = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { expanded = false; onEdit(reminder) })
                    DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) }, onClick = { expanded = false; onDelete(reminder) })
                }
            }
        }
    }
}

@Composable
private fun AgendaEmpty(onAddEvent: () -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            Text("Nothing scheduled", style = MaterialTheme.typography.titleMedium)
            Text("Tasks and events for this day will appear here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onAddEvent) { Text("Add an event") }
        }
    }
}

@Composable
private fun ReminderEmpty(onAddReminder: () -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.NotificationsNone, null, tint = MaterialTheme.colorScheme.primary)
            Text("No local reminders yet", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onAddReminder) { Text("Add") }
        }
    }
}

@Composable
private fun ErrorRow(message: String, retry: () -> Unit, dismiss: () -> Unit, showRetry: Boolean) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = dismiss) { Text("Dismiss") }
            if (showRetry) TextButton(onClick = retry) { Text("Retry") }
        }
    }
}

@Composable
private fun InfoRow(message: String, dismiss: () -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = dismiss) { Text("OK") }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventEditorSheet(
    existing: CalendarEvent?,
    selectedDate: LocalDate,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (CalendarEvent?, CalendarEventInput) -> Unit,
) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val initial = remember(existing?.id, selectedDate) {
        existing?.let { LocalDateTime.ofInstant(it.startTime, zone) to LocalDateTime.ofInstant(it.endTime, zone) }
            ?: (selectedDate.atTime(9, 0) to selectedDate.atTime(10, 0))
    }
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember(existing?.id) { mutableStateOf(existing?.description.orEmpty()) }
    var start by remember(existing?.id, selectedDate) { mutableStateOf(initial.first) }
    var end by remember(existing?.id, selectedDate) { mutableStateOf(initial.second) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (existing == null) "Add event" else "Edit event", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Event title *") }, singleLine = true, isError = title.isBlank())
            OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Description (optional)") }, minLines = 2)
            Text("Starts", style = MaterialTheme.typography.labelLarge)
            DateTimePickerRow(start, zone, context) { start = it; if (end <= it) end = it.plusHours(1) }
            Text("Ends", style = MaterialTheme.typography.labelLarge)
            DateTimePickerRow(end, zone, context) { end = it }
            if (errorMessage != null) Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Button(onClick = { onSave(existing, CalendarEventInput(title, description, start.toLocalDate(), start.toLocalTime(), end.toLocalDate(), end.toLocalTime())) }, enabled = title.isNotBlank() && !isSaving && end > start, modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                if (isSaving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(if (existing == null) "Save event" else "Save changes")
            }
        }
    }
}

@Composable
private fun DateTimePickerRow(value: LocalDateTime, zone: ZoneId, context: android.content.Context, onChange: (LocalDateTime) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            DatePickerDialog(context, { _, year, month, day -> onChange(value.withDate(LocalDate.of(year, month + 1, day))) }, value.year, value.monthValue - 1, value.dayOfMonth).show()
        }, modifier = Modifier.weight(1f)) { Text(formatDay(value)) }
        OutlinedButton(onClick = {
            TimePickerDialog(context, { _, hour, minute -> onChange(value.withTime(LocalTime.of(hour, minute))) }, value.hour, value.minute, android.text.format.DateFormat.is24HourFormat(context)).show()
        }, modifier = Modifier.weight(1f)) { Text(formatTime(value.toLocalTime())) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderEditorSheet(
    existing: Reminder?,
    selectedDate: LocalDate,
    isSaving: Boolean,
    errorMessage: String?,
    relatedTasks: List<Task>,
    relatedEvents: List<CalendarEvent>,
    onDismiss: () -> Unit,
    onSave: (Reminder?, ReminderEditorInput) -> Unit,
) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val initial = remember(existing?.id, selectedDate) {
        existing?.reminderTime?.atZone(zone)?.toLocalDateTime()
            ?: maxOf(LocalDateTime.now(zone).plusHours(1).withSecond(0).withNano(0), selectedDate.atTime(9, 0))
    }
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember(existing?.id) { mutableStateOf(existing?.description.orEmpty()) }
    var type by remember(existing?.id) { mutableStateOf(existing?.relatedType ?: ReminderRelatedType.NONE) }
    var relatedId by remember(existing?.id) { mutableStateOf(existing?.relatedId) }
    var reminderDateTime by remember(existing?.id, selectedDate) { mutableStateOf(initial) }
    var typeExpanded by remember { mutableStateOf(false) }
    var relatedExpanded by remember { mutableStateOf(false) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (existing == null) "Create reminder" else "Edit reminder", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Reminder title *") }, singleLine = true)
            OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Description (optional)") }, minLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("For", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Box {
                    OutlinedButton(onClick = { typeExpanded = true }) { Text(type.displayName()) }
                    DropdownMenu(typeExpanded, { typeExpanded = false }) {
                        listOf(ReminderRelatedType.NONE, ReminderRelatedType.TASK, ReminderRelatedType.CALENDAR_EVENT).forEach { option ->
                            DropdownMenuItem(text = { Text(option.displayName()) }, onClick = { type = option; relatedId = null; typeExpanded = false })
                        }
                    }
                }
            }
            if (type == ReminderRelatedType.TASK || type == ReminderRelatedType.CALENDAR_EVENT) {
                val options = if (type == ReminderRelatedType.TASK) relatedTasks.map { it.id to it.title } else relatedEvents.map { it.id to it.title }
                Box {
                    OutlinedButton(onClick = { relatedExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(options.firstOrNull { it.first == relatedId }?.second ?: "Choose ${type.displayName().lowercase()}")
                    }
                    DropdownMenu(relatedExpanded, { relatedExpanded = false }) {
                        options.forEach { (id, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { relatedId = id; relatedExpanded = false }) }
                    }
                }
            }
            DateTimePickerRow(reminderDateTime, zone, context) { reminderDateTime = it }
            Text("Choose a future time. Android may delay reminders while battery saving is active.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (errorMessage != null) Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = {
                    onSave(existing, ReminderEditorInput(title, description, reminderDateTime.atZone(zone).toInstant(), type, relatedId))
                },
                enabled = title.isNotBlank() && !isSaving && (type == ReminderRelatedType.NONE || relatedId != null),
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            ) { if (isSaving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(if (existing == null) "Save reminder" else "Save changes") }
        }
    }
}

private fun LocalDateTime.withDate(date: LocalDate) = LocalDateTime.of(date, toLocalTime())
private fun LocalDateTime.withTime(time: LocalTime) = LocalDateTime.of(toLocalDate(), time)
private fun ReminderRelatedType.displayName() = when (this) {
    ReminderRelatedType.NONE -> "Personal"
    ReminderRelatedType.TASK -> "Task"
    ReminderRelatedType.HABIT -> "Habit"
    ReminderRelatedType.CALENDAR_EVENT -> "Calendar event"
}

private fun formatTime(value: LocalTime) = value.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
private fun formatDay(value: LocalDateTime) = value.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
private fun formatDateTime(value: java.time.ZonedDateTime) = value.format(DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a", Locale.getDefault()))
