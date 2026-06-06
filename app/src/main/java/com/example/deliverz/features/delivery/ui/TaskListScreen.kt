package com.example.deliverz.features.delivery.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.deliverz.R
import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.features.delivery.domain.model.Location
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.theme.DeliverzTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
  modifier: Modifier = Modifier,
  viewModel: DeliveryViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val etaCountdowns by viewModel.etaCountdowns.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var showCreateSheet by remember { mutableStateOf(false) }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var taskToCancel by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        is UiEvent.ShowSnackbar -> {
          scope.launch { snackbarHostState.showSnackbar(event.message) }
        }
        is UiEvent.TaskCreated -> {
          showCreateSheet = false
        }
      }
    }
  }

  Scaffold(
    modifier = modifier,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showCreateSheet = true },
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
      ) {
        Icon(
          imageVector = Icons.Default.Add,
          contentDescription = stringResource(R.string.add_task_content_description)
        )
      }
    }
  ) { padding ->
    TaskListContent(
      state = uiState,
      etaCountdowns = etaCountdowns,
      onPriorityToggle = { task ->
        val newPriority = if (task.priority == Priority.HIGH) Priority.NORMAL else Priority.HIGH
        viewModel.updatePriority(task.id, newPriority)
      },
      onRetryClick = { taskId -> viewModel.retryTask(taskId) },
      onCancelClick = { taskId -> taskToCancel = taskId },
      modifier = Modifier
        .fillMaxSize()
        .padding(padding),
    )
  }

  if (showCreateSheet) {
    CreateTaskBottomSheet(
      onDismiss = { showCreateSheet = false },
      onSubmit = { priority, origin, destination ->
        viewModel.createTask(priority, origin, destination)
      },
      locations = viewModel.mockLocations,
      sheetState = sheetState
    )
  }

  taskToCancel?.let { taskId ->
    AlertDialog(
      onDismissRequest = { taskToCancel = null },
      title = { Text("Cancel Task?") },
      text = { Text("Are you sure you want to remove this task? This cannot be undone.") },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.cancelTask(taskId)
            taskToCancel = null
          }
        ) {
          Text("Yes", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { taskToCancel = null }) {
          Text("No")
        }
      }
    )
  }
}

@Composable
fun TaskListContent(
  state: DeliveryUiState,
  etaCountdowns: Map<String, Long>,
  onPriorityToggle: (DeliveryTask) -> Unit,
  onRetryClick: (String) -> Unit,
  onCancelClick: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  when (state) {
    DeliveryUiState.Loading -> LoadingContent(modifier)
    is DeliveryUiState.Error -> ErrorContent(state.message, modifier)
    is DeliveryUiState.Success ->
      TaskSections(
        tasks = state.tasks,
        etaCountdowns = etaCountdowns,
        onPriorityToggle = onPriorityToggle,
        onRetryClick = onRetryClick,
        onCancelClick = onCancelClick,
        modifier = modifier,
      )
  }
}

@Composable
private fun LoadingContent(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    CircularProgressIndicator()
  }
}

@Composable
private fun ErrorContent(message: String, modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.padding(24.dp),
    verticalArrangement = Arrangement.Center,
  ) {
    Text(text = message, style = MaterialTheme.typography.bodyLarge)
  }
}

@Composable
private fun TaskSections(
  tasks: List<DeliveryTask>,
  etaCountdowns: Map<String, Long>,
  onPriorityToggle: (DeliveryTask) -> Unit,
  onRetryClick: (String) -> Unit,
  onCancelClick: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val active = tasks.filter { it.status == TaskStatus.STUCK || it.status == TaskStatus.IN_TRANSIT || it.status == TaskStatus.DISPATCHED }
  val queued = tasks.filter { it.status == TaskStatus.QUEUED }
  val history = tasks.filter { it.status == TaskStatus.FAILED || it.status == TaskStatus.DELIVERED }
  val activeTitle = stringResource(R.string.section_active)
  val queuedTitle = stringResource(R.string.section_queued)
  val historyTitle = stringResource(R.string.section_history)

  LazyColumn(
    modifier = modifier,
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (tasks.isEmpty()) {
      item { EmptyTasksMessage() }
    }
    taskSection(activeTitle, active, etaCountdowns, onPriorityToggle, onRetryClick, onCancelClick)
    taskSection(queuedTitle, queued, etaCountdowns, onPriorityToggle, onRetryClick, onCancelClick)
    taskSection(historyTitle, history, etaCountdowns, onPriorityToggle, onRetryClick, onCancelClick)
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.taskSection(
  title: String,
  tasks: List<DeliveryTask>,
  etaCountdowns: Map<String, Long>,
  onPriorityToggle: (DeliveryTask) -> Unit,
  onRetryClick: (String) -> Unit,
  onCancelClick: (String) -> Unit,
) {
  if (tasks.isEmpty()) return
  item { SectionTitle(title) }
  items(tasks, key = { it.id }) { task ->
    TaskCard(
      task = task,
      etaSeconds = etaCountdowns[task.id],
      onPriorityClick = { onPriorityToggle(task) },
      onRetryClick = { onRetryClick(task.id) },
      onCancelClick = { onCancelClick(task.id) }
    )
  }
}

@Composable
private fun SectionTitle(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.titleMedium,
    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
  )
}

@Composable
private fun EmptyTasksMessage() {
  Text(
    text = stringResource(R.string.empty_tasks),
    style = MaterialTheme.typography.bodyLarge,
    modifier = Modifier.padding(24.dp),
  )
}

@Composable
private fun TaskCard(
  task: DeliveryTask,
  etaSeconds: Long?,
  onPriorityClick: () -> Unit,
  onRetryClick: () -> Unit,
  onCancelClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isPriorityEnabled = task.status == TaskStatus.QUEUED || task.status == TaskStatus.DISPATCHED
  val isStuck = task.status == TaskStatus.STUCK
  val isCancelable = task.status != TaskStatus.DELIVERED && task.status != TaskStatus.FAILED

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    tonalElevation = if (isStuck) 8.dp else 1.dp,
    border = if (isStuck) BorderStroke(2.dp, MaterialTheme.colorScheme.error) else null
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.task_id_prefix, task.id.take(8)),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        StatusBadge(task.status)
      }

      Text(
        text = "${task.origin.label} (F${task.origin.floor ?: 0}) -> ${task.destination.label} (F${task.destination.floor ?: 0})",
        style = MaterialTheme.typography.bodyLarge
      )

      if (task.completedAt != null) {
        Column {
          Text(text = "Started: ${task.createdAt.formatTime()}", style = MaterialTheme.typography.labelSmall)
          Text(text = "Finished: ${task.completedAt.formatTime()}", style = MaterialTheme.typography.labelSmall)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          AssistChip(
            onClick = onPriorityClick,
            label = { Text(task.priority.label()) },
            enabled = isPriorityEnabled,
            colors = if (task.priority == Priority.HIGH) {
              AssistChipDefaults.assistChipColors(
                labelColor = MaterialTheme.colorScheme.error,
                disabledLabelColor = MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
              )
            } else {
              AssistChipDefaults.assistChipColors()
            }
          )
          val eta = etaText(task, etaSeconds)
          if (eta.isNotEmpty()) {
            Text(
              text = eta,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (isStuck) FontWeight.Bold else FontWeight.Normal),
              color = if (isStuck) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (isCancelable) {
            TextButton(
              onClick = onCancelClick,
              colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
              Text("Cancel")
            }
          }

          if (task.status == TaskStatus.FAILED) {
            Button(
              onClick = onRetryClick,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
              modifier = Modifier.height(32.dp)
            ) {
              Text(text = stringResource(R.string.action_retry), style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }

      task.errorMessage?.let {
        Text(
          text = it,
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodySmall
        )
      }
    }
  }
}

@Composable
private fun StatusBadge(status: TaskStatus) {
  val containerColor = when (status) {
    TaskStatus.STUCK -> MaterialTheme.colorScheme.errorContainer
    TaskStatus.IN_TRANSIT -> MaterialTheme.colorScheme.primaryContainer
    TaskStatus.DISPATCHED -> MaterialTheme.colorScheme.secondaryContainer
    TaskStatus.DELIVERED -> MaterialTheme.colorScheme.tertiaryContainer
    TaskStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
    TaskStatus.QUEUED -> MaterialTheme.colorScheme.surfaceVariant
  }
  val contentColor = when (status) {
    TaskStatus.STUCK -> MaterialTheme.colorScheme.onErrorContainer
    TaskStatus.IN_TRANSIT -> MaterialTheme.colorScheme.onPrimaryContainer
    TaskStatus.DISPATCHED -> MaterialTheme.colorScheme.onSecondaryContainer
    TaskStatus.DELIVERED -> MaterialTheme.colorScheme.onTertiaryContainer
    TaskStatus.FAILED -> MaterialTheme.colorScheme.onErrorContainer
    TaskStatus.QUEUED -> MaterialTheme.colorScheme.onSurfaceVariant
  }

  Surface(
    color = containerColor,
    contentColor = contentColor,
    shape = MaterialTheme.shapes.extraSmall,
  ) {
    Text(
      text = status.label().uppercase(),
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      style = MaterialTheme.typography.labelSmall
    )
  }
}

@Composable
private fun etaText(task: DeliveryTask, etaSeconds: Long?): String =
  when (task.status) {
    TaskStatus.IN_TRANSIT -> stringResource(R.string.eta_value, (etaSeconds ?: 0).formatEta())
    TaskStatus.STUCK -> stringResource(R.string.eta_value, (etaSeconds ?: 0).formatEta())
    TaskStatus.DISPATCHED -> stringResource(R.string.eta_value, (task.estimatedArrivalSeconds ?: 0).formatEta())
    else -> ""
  }

private fun Long.formatEta(): String {
  val minutes = this / 60
  val seconds = this % 60
  return "%02d:%02d".format(minutes, seconds)
}

private fun Long.formatTime(): String {
  val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
  return sdf.format(Date(this))
}

@Composable
private fun TaskStatus.label(): String =
  when (this) {
    TaskStatus.QUEUED -> stringResource(R.string.status_queued)
    TaskStatus.DISPATCHED -> stringResource(R.string.status_dispatched)
    TaskStatus.IN_TRANSIT -> stringResource(R.string.status_in_transit)
    TaskStatus.STUCK -> stringResource(R.string.status_stuck)
    TaskStatus.DELIVERED -> stringResource(R.string.status_delivered)
    TaskStatus.FAILED -> stringResource(R.string.status_failed)
  }

@Composable
private fun Priority.label(): String =
  when (this) {
    Priority.HIGH -> stringResource(R.string.priority_high)
    Priority.NORMAL -> stringResource(R.string.priority_normal)
  }

@Preview(showBackground = true)
@Composable
private fun TaskListContentEmptyPreview() {
  DeliverzTheme {
    TaskListContent(
      state = DeliveryUiState.Success(emptyList()),
      etaCountdowns = emptyMap(),
      onPriorityToggle = {},
      onRetryClick = {},
      onCancelClick = {}
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun TaskListContentMixedPreview() {
  DeliverzTheme {
    TaskListContent(
      state = DeliveryUiState.Success(sampleTasks),
      etaCountdowns = mapOf("2" to 85),
      onPriorityToggle = {},
      onRetryClick = {},
      onCancelClick = {}
    )
  }
}

private val sampleTasks =
  listOf(
    sampleTask("1", TaskStatus.STUCK, Priority.HIGH, error = "Obstacle detected - re-routing"),
    sampleTask("2", TaskStatus.IN_TRANSIT, Priority.NORMAL),
    sampleTask("3", TaskStatus.QUEUED, Priority.HIGH),
    sampleTask("4", TaskStatus.FAILED, Priority.NORMAL, error = "Could not re-route"),
  )

private fun sampleTask(
  id: String,
  status: TaskStatus,
  priority: Priority,
  error: String? = null,
): DeliveryTask =
  DeliveryTask(
    id = id,
    createdAt = System.currentTimeMillis(),
    priority = priority,
    origin = Location("Pharmacy", 10.0, 15.0, 1),
    destination = Location("ICU", 60.0, 70.0, 3),
    status = status,
    assignedRobotId = if (status == TaskStatus.QUEUED) null else "robot-1",
    estimatedArrivalSeconds = 120,
    errorMessage = error,
    completedAt = if (status == TaskStatus.DELIVERED) System.currentTimeMillis() else null
  )
