package com.lifeos.feature.tasks

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.core.designsystem.LifeOsCard
import com.lifeos.core.designsystem.LifeOsSpacing
import com.lifeos.domain.model.Task
import com.lifeos.domain.model.TaskPriority
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

@Composable
fun TasksRoute(
    openTaskEditorRequest: Int = 0,
    onAddTaskRequestConsumed: () -> Unit = {},
    openTaskId: Long? = null,
    onTaskRequestConsumed: () -> Unit = {},
    viewModel: TasksViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var isEditorVisible by rememberSaveable { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<Task?>(null) }
    var taskPendingDeletion by remember { mutableStateOf<Task?>(null) }

    LaunchedEffect(openTaskEditorRequest) {
        if (openTaskEditorRequest > 0) {
            editingTask = null
            isEditorVisible = true
            onAddTaskRequestConsumed()
        }
    }
    LaunchedEffect(openTaskId) {
        if (openTaskId != null) {
            viewModel.setFilter(TaskFilter.ALL)
            val loaded = viewModel.uiState.first { it.selectedFilter == TaskFilter.ALL && !it.isLoading }
            loaded.items.firstOrNull { it.task.id == openTaskId }?.task?.let { task ->
                editingTask = task
                isEditorVisible = true
            }
            onTaskRequestConsumed()
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.taskEffects.collectLatest { effect ->
            if (effect == TasksEffect.Saved) {
                isEditorVisible = false
                editingTask = null
            }
        }
    }

    TasksScreen(
        state = state,
        onFilter = viewModel::setFilter,
        onSort = viewModel::setSort,
        onSearch = viewModel::setSearchQuery,
        onRetry = viewModel::retry,
        onClearError = viewModel::clearError,
        onAdd = { editingTask = null; isEditorVisible = true },
        onEdit = { task -> editingTask = task; isEditorVisible = true },
        onDelete = { task -> taskPendingDeletion = task },
        onCompletedChange = viewModel::setCompleted,
    )

    if (isEditorVisible) {
        TaskEditorSheet(
            existing = editingTask,
            isSaving = state.isSaving,
            errorMessage = state.errorMessage,
            onDismiss = { isEditorVisible = false; editingTask = null },
            onSave = viewModel::saveTask,
        )
    }

    taskPendingDeletion?.let { task ->
        AlertDialog(
            onDismissRequest = { taskPendingDeletion = null },
            title = { Text("Delete task?") },
            text = { Text("\"${task.title}\" will be permanently deleted. This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteTask(task.id); taskPendingDeletion = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { taskPendingDeletion = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TasksScreen(
    state: TasksUiState,
    onFilter: (TaskFilter) -> Unit,
    onSort: (TaskSort) -> Unit,
    onSearch: (String) -> Unit,
    onRetry: () -> Unit,
    onClearError: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onCompletedChange: (Long, Boolean) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Rounded.Add, contentDescription = "Add task")
            }
        },
    ) { inset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inset).padding(horizontal = LifeOsSpacing.lg),
            contentPadding = PaddingValues(top = LifeOsSpacing.lg, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(LifeOsSpacing.md),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Your tasks", style = MaterialTheme.typography.headlineMedium)
                    Text("A clear space for what matters today.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearch,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Search tasks") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                )
            }
            item { FilterBar(state.selectedFilter, onFilter) }
            item { SortMenu(state.selectedSort, onSort) }
            if (state.isLoading) {
                item { CircularProgressIndicator(Modifier.padding(30.dp)) }
            } else if (state.errorMessage != null && state.items.isEmpty()) {
                item {
                    EmptyTaskState("Tasks couldn't be loaded", state.errorMessage, "Retry", onRetry)
                }
            } else if (state.items.isEmpty()) {
                item {
                    EmptyTaskState(
                        title = if (state.searchQuery.isNotBlank()) "No matching tasks" else "No ${state.selectedFilter.label.lowercase()} tasks",
                        message = if (state.searchQuery.isNotBlank()) "Try another search or change the filter." else "Add a task to start organizing your day.",
                        actionLabel = if (state.searchQuery.isNotBlank()) "Clear search" else "Add task",
                        action = if (state.searchQuery.isNotBlank()) ({ onSearch("") }) else onAdd,
                    )
                }
            } else {
                if (state.errorMessage != null) {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(state.errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = onClearError) { Text("Dismiss") }
                        }
                    }
                }
                items(state.items, key = { it.task.id }) { item ->
                    TaskCard(
                        task = item.task,
                        isOverdue = item.isOverdue,
                        onCompletionChange = { completed -> onCompletedChange(item.task.id, completed) },
                        onEdit = { onEdit(item.task) },
                        onDelete = { onDelete(item.task) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterBar(selected: TaskFilter, onSelected: (TaskFilter) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TaskFilter.entries.forEach { filter ->
            FilterChip(selected = filter == selected, onClick = { onSelected(filter) }, label = { Text(filter.label) })
        }
    }
}

@Composable
private fun SortMenu(selected: TaskSort, onSelected: (TaskSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Sort by", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = { expanded = true }) { Text(selected.label) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TaskSort.entries.forEach { sort ->
                DropdownMenuItem(
                    text = { Text(sort.label) },
                    onClick = { expanded = false; onSelected(sort) },
                )
            }
        }
    }
}

@Composable
private fun EmptyTaskState(title: String, message: String, actionLabel: String, action: () -> Unit) {
    LifeOsCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = action) { Text(actionLabel) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditorSheet(
    existing: Task?,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (Task?, TaskEditorInput) -> Unit,
) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val defaultDateTime = remember(existing?.id) {
        existing?.dueDate?.atZone(zone)?.toLocalDateTime()
            ?: LocalDateTime.now(zone).plusHours(1).withSecond(0).withNano(0)
    }
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember(existing?.id) { mutableStateOf(existing?.description.orEmpty()) }
    var priority by remember(existing?.id) { mutableStateOf(existing?.priority ?: TaskPriority.MEDIUM) }
    var category by remember(existing?.id) { mutableStateOf(existing?.category?.ifBlank { "Personal" } ?: "Personal") }
    var isRecurring by remember(existing?.id) { mutableStateOf(existing?.isRecurring ?: false) }
    var dueDate by remember(existing?.id) { mutableStateOf(defaultDateTime.toLocalDate()) }
    var dueTime by remember(existing?.id) { mutableStateOf(defaultDateTime.toLocalTime()) }
    var categoryExpanded by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val categories = listOf("Personal", "Work", "Health", "Study", "Errands")

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(if (existing == null) "Add a task" else "Edit task", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Task title *") },
                isError = title.isBlank(),
                supportingText = if (title.isBlank()) ({ Text("A title is required") }) else null,
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Description (optional)") },
                minLines = 2,
                maxLines = 4,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Priority", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { option ->
                        FilterChip(selected = priority == option, onClick = { priority = option }, label = { Text(option.name.lowercase().replaceFirstChar(Char::uppercase)) })
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Category", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(onClick = { categoryExpanded = true }) { Text(category) }
                DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                    categories.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { category = option; categoryExpanded = false }) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        DatePickerDialog(context, { _, year, month, day -> dueDate = LocalDate.of(year, month + 1, day) }, dueDate.year, dueDate.monthValue - 1, dueDate.dayOfMonth).show()
                    },
                ) { Text(dueDate.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))) }
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        TimePickerDialog(context, { _, hour, minute -> dueTime = LocalTime.of(hour, minute) }, dueTime.hour, dueTime.minute, android.text.format.DateFormat.is24HourFormat(context)).show()
                    },
                ) { Text(dueTime.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))) }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Repeat task", style = MaterialTheme.typography.titleSmall)
                    Text("Mark this task as recurring", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = isRecurring, onCheckedChange = { isRecurring = it })
            }
            if (errorMessage != null) Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Button(
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                enabled = title.isNotBlank() && !isSaving,
                onClick = {
                    onSave(existing, TaskEditorInput(title, description, priority, category, dueDate, dueTime, isRecurring))
                },
            ) {
                if (isSaving) CircularProgressIndicator()
                else Text(if (existing == null) "Save task" else "Save changes")
            }
        }
    }
}
