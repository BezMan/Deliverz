package com.example.deliverz.features.delivery.ui

import com.example.deliverz.features.delivery.domain.InMemoryDeliveryRepository
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.features.delivery.domain.usecase.CancelTaskUseCase
import com.example.deliverz.features.delivery.domain.usecase.CreateDeliveryTaskUseCase
import com.example.deliverz.features.delivery.domain.usecase.GetLocationsUseCase
import com.example.deliverz.features.delivery.domain.usecase.ObserveRobotStateUseCase
import com.example.deliverz.features.delivery.domain.usecase.ObserveTasksUseCase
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

    viewModel.createTask(Priority.HIGH, TaskType.PICKUP, "Medication", pharmacy, icu)
    runCurrent()

    val actualEvent = event.await()
    assertTrue("Actual event was: $actualEvent", actualEvent is UiEvent.TaskCreated)
  }

  @Test
  fun createTask_sameLocations_emitsSnackbarEvent() = runTest(dispatcher) {
    val viewModel = viewModel(scope = backgroundScope)
    val event = async { viewModel.events.first() }
    runCurrent()

    viewModel.createTask(Priority.HIGH, TaskType.DELIVERY, "Medication", pharmacy, pharmacy.copy(label = "Same place"))
    runCurrent()

    val actualEvent = event.await()
    assertTrue("Actual event was: $actualEvent", actualEvent is UiEvent.ShowSnackbar)
    assertEquals("Origin and destination must differ for multi-stop deliveries", (actualEvent as UiEvent.ShowSnackbar).message)
  }

  private fun viewModel(
    repository: InMemoryDeliveryRepository = InMemoryDeliveryRepository(),
    scope: kotlinx.coroutines.CoroutineScope? = null,
  ): DeliveryViewModel {
    val pathfinder = AStarPathfinder()
    return DeliveryViewModel(
      createTaskUseCase = CreateDeliveryTaskUseCase(repository, pathfinder),
      updateTaskPriorityUseCase = UpdateTaskPriorityUseCase(repository),
      cancelTaskUseCase = CancelTaskUseCase(repository),
      observeTasksUseCase = ObserveTasksUseCase(repository),
      observeRobotStateUseCase = ObserveRobotStateUseCase(repository),
      getLocationsUseCase = GetLocationsUseCase(repository),
      ioDispatcher = dispatcher,
      externalScope = scope,
    )
  }

  private companion object {
    val pharmacy = GridPosition(10, 15, "Pharmacy")
    val icu = GridPosition(45, 50, "ICU")
  }
}
