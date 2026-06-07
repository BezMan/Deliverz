package com.example.deliverz.features.delivery.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.deliverz.R
import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.RobotState
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.theme.DeliverzTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private val Purple = Color(0xFF7E57C2)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
  modifier: Modifier = Modifier,
  viewModel: DeliveryViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val robotState by viewModel.robotState.collectAsStateWithLifecycle()
  val etaCountdowns by viewModel.etaCountdowns.collectAsStateWithLifecycle()
  
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current

  var showCreateSheet by remember { mutableStateOf(false) }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var taskToCancel by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        is UiEvent.ShowSnackbar -> {
          // Use standard Toast for visibility over BottomSheet
          android.widget.Toast.makeText(context, event.message, android.widget.Toast.LENGTH_LONG).show()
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
        containerColor = Purple,
        contentColor = Color.White
      ) {
        Icon(
          imageVector = Icons.Default.Add,
          contentDescription = stringResource(R.string.add_task_content_description)
        )
      }
    }
  ) { padding ->
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
        Surface(tonalElevation = 4.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
                // 1. Map View with Border
                val activeTask = (uiState as? DeliveryUiState.Success)?.tasks?.firstOrNull { it.status == TaskStatus.IN_TRANSIT || it.status == TaskStatus.DISPATCHED }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .border(1.dp, Purple, MaterialTheme.shapes.small)
                        .clip(MaterialTheme.shapes.small)
                ) {
                    RobotMapView(
                        robotPosition = robotState.currentPosition,
                        activeTask = activeTask,
                        locations = viewModel.mockLocations,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                // 2. Robot Dashboard BELOW the map
                Text("Robot Dashboard", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Pos: (${robotState.currentPosition.x}, ${robotState.currentPosition.y}) | Steps: ${robotState.totalStepsTaken}", 
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Cargo: ${robotState.inventory.size}/${robotState.maxCapacity} ${if (robotState.inventory.isNotEmpty()) "(${robotState.inventory.joinToString()})" else ""}", 
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        TaskListContent(
          state = uiState,
          etaCountdowns = etaCountdowns,
          onPriorityToggle = { task ->
            val newPriority = if (task.priority == Priority.HIGH) Priority.NORMAL else Priority.HIGH
            viewModel.updatePriority(task.id, newPriority)
          },
          onRetryClick = { taskId -> viewModel.retryTask(taskId) },
          onCancelClick = { taskId -> taskToCancel = taskId },
          modifier = Modifier.weight(1f),
        )
    }
  }

  if (showCreateSheet) {
    CreateTaskBottomSheet(
      onDismiss = { showCreateSheet = false },
      onSubmit = { priority, type, name, origin, destination ->
        viewModel.createTask(priority, type, name, origin, destination)
      },
      locations = viewModel.mockLocations,
      packageOptions = viewModel.availablePackageTypes,
      inventory = robotState.inventory,
      robotPosition = robotState.currentPosition,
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
  val active = tasks.filter { it.status == TaskStatus.IN_TRANSIT || it.status == TaskStatus.DISPATCHED }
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
    taskSection(activeTitle, active, etaCountdowns, onPriorityToggle, onRetryClick, onCancelClick, false)
    taskSection(queuedTitle, queued, etaCountdowns, onPriorityToggle, onRetryClick, onCancelClick, false)
    taskSection(historyTitle, history, etaCountdowns, onPriorityToggle, onRetryClick, onCancelClick, true)
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.taskSection(
  title: String,
  tasks: List<DeliveryTask>,
  etaCountdowns: Map<String, Long>,
  onPriorityToggle: (DeliveryTask) -> Unit,
  onRetryClick: (String) -> Unit,
  onCancelClick: (String) -> Unit,
  isHistory: Boolean
) {
  if (tasks.isEmpty()) return
  item { SectionTitle(title) }
  items(tasks, key = { it.id }) { task ->
    TaskCard(
      task = task,
      etaSeconds = etaCountdowns[task.id],
      onPriorityClick = { onPriorityToggle(task) },
      onRetryClick = { onRetryClick(task.id) },
      onCancelClick = { onCancelClick(task.id) },
      isHistory = isHistory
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
  isHistory: Boolean,
  modifier: Modifier = Modifier,
) {
  val isPriorityEnabled = task.status == TaskStatus.QUEUED || task.status == TaskStatus.DISPATCHED
  val isCancelable = task.status != TaskStatus.DELIVERED && task.status != TaskStatus.FAILED

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    tonalElevation = 1.dp,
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
        text = if (task.packageName.isNotBlank()) task.packageName else "Movement Only",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
      )
      
      Text(
        text = "${task.origin.label ?: "(${task.origin.x}, ${task.origin.y})"} -> ${task.destination.label ?: "(${task.destination.x}, ${task.destination.y})"} ",
        style = MaterialTheme.typography.bodyLarge
      )

      if (task.status == TaskStatus.IN_TRANSIT) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Steps Left: ${task.remainingSteps}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
          )
          androidx.compose.material3.LinearProgressIndicator(
            progress = { task.progress },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      if (task.completedAt != null) {
        Text(
          text = "${task.createdAt.formatTime()} - ${task.completedAt.formatTime()}", 
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          if (!isHistory) {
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
          }
          val eta = etaText(task, etaSeconds)
          if (eta.isNotEmpty()) {
            Text(
              text = eta,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface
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
    TaskStatus.IN_TRANSIT -> MaterialTheme.colorScheme.primaryContainer
    TaskStatus.DISPATCHED -> MaterialTheme.colorScheme.secondaryContainer
    TaskStatus.DELIVERED -> MaterialTheme.colorScheme.tertiaryContainer
    TaskStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
    TaskStatus.QUEUED -> MaterialTheme.colorScheme.surfaceVariant
  }
  val contentColor = when (status) {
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
private fun etaText(task: DeliveryTask, etaSeconds: Long?): String {
    val displaySeconds = if (task.status == TaskStatus.DISPATCHED) {
        task.estimatedArrivalSeconds ?: 0L
    } else {
        etaSeconds ?: 0L
    }
    
    return if (displaySeconds > 0 && (task.status == TaskStatus.DISPATCHED || task.status == TaskStatus.IN_TRANSIT)) {
        stringResource(R.string.eta_value, displaySeconds.formatEta())
    } else ""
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
    type = TaskType.DELIVERY,
    packageName = "Meds A",
    origin = GridPosition(10, 15, "Pharmacy"),
    destination = GridPosition(60, 70, "ICU"),
    status = status,
    assignedRobotId = if (status == TaskStatus.QUEUED) null else "robot-1",
    estimatedArrivalSeconds = 120,
    errorMessage = error,
    completedAt = if (status == TaskStatus.DELIVERED) System.currentTimeMillis() else null
  )
