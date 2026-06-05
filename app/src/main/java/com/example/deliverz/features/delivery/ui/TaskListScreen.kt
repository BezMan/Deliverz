package com.example.deliverz.features.delivery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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

@Composable
fun TaskListScreen(
  modifier: Modifier = Modifier,
  viewModel: DeliveryViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val etaCountdowns by viewModel.etaCountdowns.collectAsStateWithLifecycle()

  LaunchedEffect(viewModel) {
    viewModel.events.collect {
      // Snackbar host arrives with the create-task and retry flows.
    }
  }

  TaskListContent(
    state = uiState,
    etaCountdowns = etaCountdowns,
    modifier = modifier,
  )
}

@Composable
fun TaskListContent(
  state: DeliveryUiState,
  etaCountdowns: Map<String, Long>,
  modifier: Modifier = Modifier,
) {
  Scaffold(modifier = modifier) { padding ->
    when (state) {
      DeliveryUiState.Loading -> LoadingContent(Modifier.fillMaxSize().padding(padding))
      is DeliveryUiState.Error -> ErrorContent(state.message, Modifier.fillMaxSize().padding(padding))
      is DeliveryUiState.Success ->
        TaskSections(
          tasks = state.tasks,
          etaCountdowns = etaCountdowns,
          modifier = Modifier.fillMaxSize().padding(padding),
        )
    }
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
    taskSection(activeTitle, active, etaCountdowns)
    taskSection(queuedTitle, queued, etaCountdowns)
    taskSection(historyTitle, history, etaCountdowns)
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.taskSection(
  title: String,
  tasks: List<DeliveryTask>,
  etaCountdowns: Map<String, Long>,
) {
  if (tasks.isEmpty()) return
  item { SectionTitle(title) }
  items(tasks, key = { it.id }) { task ->
    TaskCard(task = task, etaSeconds = etaCountdowns[task.id])
  }
}

@Composable
private fun SectionTitle(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.titleMedium,
    modifier = Modifier.padding(top = 10.dp),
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
  modifier: Modifier = Modifier,
) {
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
        Text(text = stringResource(R.string.task_id_prefix, task.id.take(8)))
        AssistChip(onClick = {}, label = { Text(task.status.label()) }, enabled = false)
      }
      Text(text = "${task.origin.label} -> ${task.destination.label}")
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        AssistChip(onClick = {}, label = { Text(task.priority.label()) })
        Text(text = etaText(task, etaSeconds))
      }
      task.errorMessage?.let { Text(text = it, color = MaterialTheme.colorScheme.error) }
    }
  }
}

@Composable
private fun etaText(task: DeliveryTask, etaSeconds: Long?): String =
  when (task.status) {
    TaskStatus.IN_TRANSIT -> stringResource(R.string.eta_value, (etaSeconds ?: 0).formatEta())
    TaskStatus.STUCK -> stringResource(R.string.eta_paused)
    else -> stringResource(R.string.eta_not_available)
  }

private fun Long.formatEta(): String {
  val minutes = this / 60
  val seconds = this % 60
  return "%02d:%02d".format(minutes, seconds)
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
    TaskListContent(state = DeliveryUiState.Success(emptyList()), etaCountdowns = emptyMap())
  }
}

@Preview(showBackground = true)
@Composable
private fun TaskListContentMixedPreview() {
  DeliverzTheme {
    TaskListContent(
      state = DeliveryUiState.Success(sampleTasks),
      etaCountdowns = mapOf("2" to 85),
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
    createdAt = id.toLong(),
    priority = priority,
    origin = Location("Pharmacy", 10.0, 15.0, 1),
    destination = Location("ICU", 60.0, 70.0, 3),
    status = status,
    assignedRobotId = if (status == TaskStatus.QUEUED) null else "robot-1",
    estimatedArrivalSeconds = 120,
    errorMessage = error,
  )
