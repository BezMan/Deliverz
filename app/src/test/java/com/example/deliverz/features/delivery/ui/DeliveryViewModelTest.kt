package com.example.deliverz.features.delivery.ui

import com.example.deliverz.core.domain.EstimateArrivalUseCase
import com.example.deliverz.features.delivery.domain.FakeDeliveryRepository
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.features.delivery.domain.usecase.CreateDeliveryTaskUseCase
import com.example.deliverz.features.delivery.domain.usecase.RetryDeliveryTaskUseCase
import com.example.deliverz.features.delivery.domain.usecase.UpdateTaskPriorityUseCase
import com.example.deliverz.core.pathfinding.AStarPathfinder
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeliveryViewModelTest {
  private val dispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun initialState_isLoading() = runTest(dispatcher) {
    val viewModel = viewModel(scope = backgroundScope)

    assertEquals(DeliveryUiState.Loading, viewModel.uiState.value)
  }

  @Test
  fun createTask_success_emitsTaskCreatedEvent() = runTest(dispatcher) {
    val viewModel = viewModel(scope = backgroundScope)
    val event = async { viewModel.events.first() }
    runCurrent()

    viewModel.createTask(Priority.HIGH, TaskType.PICKUP, "Package", pharmacy, icu)
    runCurrent()

    assertTrue(event.await() is UiEvent.TaskCreated)
  }

  @Test
  fun createTask_sameLocations_emitsSnackbarEvent() = runTest(dispatcher) {
    val viewModel = viewModel(scope = backgroundScope)
    val event = async { viewModel.events.first() }
    runCurrent()

    viewModel.createTask(Priority.HIGH, TaskType.PICKUP, "Package", pharmacy, pharmacy.copy(label = "Same place"))
    runCurrent()

    assertEquals(UiEvent.ShowSnackbar("Origin and destination must differ"), event.await())
  }

  @Test
  fun updatePriority_onInTransitTask_emitsSnackbarEvent() = runTest(dispatcher) {
    val repository = FakeDeliveryRepository()
    val task = repository.addTask(status = TaskStatus.IN_TRANSIT, priority = Priority.NORMAL)
    val viewModel = viewModel(repository, scope = backgroundScope)
    val event = async { viewModel.events.first() }
    runCurrent()

    viewModel.updatePriority(task.id, Priority.HIGH)
    runCurrent()

    assertEquals(UiEvent.ShowSnackbar("Robot already en route"), event.await())
  }

  @Test
  fun retryTask_onFailedTask_movesTaskBackToQueued() = runTest(dispatcher) {
    val repository = FakeDeliveryRepository()
    val failed = repository.addTask(status = TaskStatus.FAILED, priority = Priority.HIGH)
    val viewModel = viewModel(repository, scope = backgroundScope)

    viewModel.retryTask(failed.id)
    runCurrent()

    val result = repository.observeAllTasks().first().first { it.id == failed.id }
    assertEquals(TaskStatus.QUEUED, result.status)
  }

  private fun viewModel(
    repository: FakeDeliveryRepository = FakeDeliveryRepository(),
    scope: kotlinx.coroutines.CoroutineScope? = null,
  ): DeliveryViewModel {
    val pathfinder = AStarPathfinder()
    return DeliveryViewModel(
      createTaskUseCase = CreateDeliveryTaskUseCase(repository, EstimateArrivalUseCase(pathfinder)),
      updateTaskPriorityUseCase = UpdateTaskPriorityUseCase(repository),
      retryDeliveryTaskUseCase = RetryDeliveryTaskUseCase(repository),
      repository = repository,
      ioDispatcher = dispatcher,
      externalScope = scope,
    )
  }

  private companion object {
    val pharmacy = GridPosition(10, 15, "Pharmacy")
    val icu = GridPosition(60, 70, "ICU")
  }
}
