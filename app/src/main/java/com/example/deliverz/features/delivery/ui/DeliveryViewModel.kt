package com.example.deliverz.features.delivery.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.deliverz.core.di.IoDispatcher
import com.example.deliverz.core.di.TestScope
import com.example.deliverz.features.delivery.domain.DeliveryRepository
import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.features.delivery.domain.model.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.RobotState
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import com.example.deliverz.features.delivery.domain.usecase.CreateDeliveryTaskUseCase
import com.example.deliverz.features.delivery.domain.usecase.RetryDeliveryTaskUseCase
import com.example.deliverz.features.delivery.domain.usecase.UpdateTaskPriorityUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class DeliveryViewModel
@Inject
constructor(
  private val createTaskUseCase: CreateDeliveryTaskUseCase,
  private val updateTaskPriorityUseCase: UpdateTaskPriorityUseCase,
  private val retryDeliveryTaskUseCase: RetryDeliveryTaskUseCase,
  private val repository: DeliveryRepository,
  @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
  @TestScope private val externalScope: kotlinx.coroutines.CoroutineScope? = null,
) : ViewModel() {
  private val scope = externalScope ?: viewModelScope

  val uiState: StateFlow<DeliveryUiState> =
    repository.observeAllTasks()
      .map { DeliveryUiState.Success(it) as DeliveryUiState }
      .catch { emit(DeliveryUiState.Error(it.message ?: "Unable to load delivery tasks")) }
      .stateIn(scope, SharingStarted.WhileSubscribed(5000), DeliveryUiState.Loading)

  private val mutableEtaCountdowns = MutableStateFlow<Map<String, Long>>(emptyMap())
  val etaCountdowns: StateFlow<Map<String, Long>> = mutableEtaCountdowns

  val robotState: StateFlow<RobotState> = repository.observeRobotState()
    .stateIn(scope, SharingStarted.WhileSubscribed(5000), RobotState(GridPosition(1,1), emptyList()))

  val mockLocations: List<GridPosition> = repository.getMockLocations()

  private val eventsChannel = Channel<UiEvent>(Channel.BUFFERED)
  val events = eventsChannel.receiveAsFlow()

  // Logic for UI reservations
  val availableForDropOff: StateFlow<List<String>> = 
    combine(robotState, repository.observeAllTasks()) { robot, tasks ->
        val targetedForDropOff = tasks.filter { it.status != TaskStatus.DELIVERED && it.status != TaskStatus.FAILED && it.type == TaskType.DROP_OFF }
            .map { it.packageName }
        robot.inventory - targetedForDropOff.toSet()
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val countdownJobs = mutableMapOf<String, Job>()
  private var latestTasks = emptyList<DeliveryTask>()

  init {
    scope.launch {
      repository.observeAllTasks().collect { tasks ->
        latestTasks = tasks
        tasks.forEach { task ->
          if (task.status == TaskStatus.IN_TRANSIT && countdownJobs[task.id] == null) {
            startCountdown(task.id, task.estimatedArrivalSeconds ?: 0)
          }
        }
        tasks.filter { it.status == TaskStatus.DELIVERED || it.status == TaskStatus.FAILED }
          .forEach { removeCountdown(it.id) }
      }
    }
  }

  fun createTask(priority: Priority, type: TaskType, packageName: String, origin: GridPosition, destination: GridPosition) {
    scope.launch {
      when (val result = withContext(ioDispatcher) { createTaskUseCase.execute(priority, type, packageName, origin, destination) }) {
        is DeliveryResult.Success -> eventsChannel.send(UiEvent.TaskCreated(result.data.id))
        is DeliveryResult.Error -> eventsChannel.send(UiEvent.ShowSnackbar(result.error.message()))
      }
    }
  }

  fun updatePriority(taskId: String, newPriority: Priority) {
    scope.launch {
      when (val result = withContext(ioDispatcher) { updateTaskPriorityUseCase.execute(taskId, newPriority) }) {
        is DeliveryResult.Success -> Unit
        is DeliveryResult.Error -> eventsChannel.send(UiEvent.ShowSnackbar(result.error.message()))
      }
    }
  }

  fun retryTask(taskId: String) {
    scope.launch {
      when (val result = withContext(ioDispatcher) { retryDeliveryTaskUseCase.execute(taskId) }) {
        is DeliveryResult.Success -> Unit
        is DeliveryResult.Error -> eventsChannel.send(UiEvent.ShowSnackbar(result.error.message()))
      }
    }
  }

  fun cancelTask(taskId: String) {
    scope.launch {
      when (val result = withContext(ioDispatcher) { repository.cancelTask(taskId) }) {
        is DeliveryResult.Success -> Unit
        is DeliveryResult.Error -> eventsChannel.send(UiEvent.ShowSnackbar(result.error.message()))
      }
    }
  }

  private fun startCountdown(taskId: String, initialSeconds: Long) {
    mutableEtaCountdowns.value = mutableEtaCountdowns.value + (taskId to initialSeconds)
    countdownJobs[taskId] =
      scope.launch {
        try {
          while (true) {
            kotlinx.coroutines.delay(1000)
            val task = latestTasks.firstOrNull { it.id == taskId } ?: return@launch
            when (task.status) {
              TaskStatus.IN_TRANSIT -> decrementCountdown(taskId)
              TaskStatus.DELIVERED, TaskStatus.FAILED -> return@launch
              else -> Unit
            }
          }
        } finally {
          countdownJobs.remove(taskId)
          mutableEtaCountdowns.value = mutableEtaCountdowns.value - taskId
        }
      }
  }

  private fun decrementCountdown(taskId: String) {
    val current = mutableEtaCountdowns.value[taskId] ?: return
    mutableEtaCountdowns.value = mutableEtaCountdowns.value + (taskId to maxOf(0, current - 1))
  }

  private fun removeCountdown(taskId: String) {
    countdownJobs.remove(taskId)?.cancel()
    mutableEtaCountdowns.value = mutableEtaCountdowns.value - taskId
  }
}

private fun DomainError.message(): String =
  when (this) {
    is DomainError.InvalidPriorityChange -> reason
    is DomainError.InvalidTask -> reason
    DomainError.RobotUnavailable -> "Robot is unavailable"
    DomainError.TaskNotFound -> "Task not found"
  }
