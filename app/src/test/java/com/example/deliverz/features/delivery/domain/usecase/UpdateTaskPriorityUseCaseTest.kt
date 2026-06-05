package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.features.delivery.domain.FakeDeliveryRepository
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTaskPriorityUseCaseTest {
  private val repository = FakeDeliveryRepository()
  private val useCase = UpdateTaskPriorityUseCase(repository)

  @Test
  fun queuedTask_priorityUpdatedSuccessfully() = runTest {
    val task = repository.addTask(status = TaskStatus.QUEUED, priority = Priority.NORMAL)

    val result = useCase.execute(task.id, Priority.HIGH)

    assertTrue(result is DeliveryResult.Success)
    assertEquals(Priority.HIGH, repository.task(task.id).priority)
  }

  @Test
  fun dispatchedTask_priorityUpdatedSuccessfully() = runTest {
    val task = repository.addTask(status = TaskStatus.DISPATCHED, priority = Priority.NORMAL)

    val result = useCase.execute(task.id, Priority.HIGH)

    assertTrue(result is DeliveryResult.Success)
    assertEquals(Priority.HIGH, repository.task(task.id).priority)
  }

  @Test
  fun inTransitTask_returnsInvalidPriorityChangeError() = runTest {
    val task = repository.addTask(status = TaskStatus.IN_TRANSIT)

    val result = useCase.execute(task.id, Priority.HIGH)

    val error = (result as DeliveryResult.Error).error
    assertEquals(DomainError.InvalidPriorityChange("Robot already en route"), error)
  }

  @Test
  fun stuckTask_returnsInvalidPriorityChangeError_withReRoutingMessage() = runTest {
    val task = repository.addTask(status = TaskStatus.STUCK)

    val result = useCase.execute(task.id, Priority.HIGH)

    val error = (result as DeliveryResult.Error).error
    assertEquals(DomainError.InvalidPriorityChange("Robot is re-routing"), error)
  }

  @Test
  fun deliveredTask_returnsInvalidPriorityChangeError() = runTest {
    val task = repository.addTask(status = TaskStatus.DELIVERED)

    val result = useCase.execute(task.id, Priority.HIGH)

    val error = (result as DeliveryResult.Error).error
    assertEquals(DomainError.InvalidPriorityChange("Task already completed"), error)
  }

  @Test
  fun failedTask_returnsInvalidPriorityChangeError() = runTest {
    val task = repository.addTask(status = TaskStatus.FAILED)

    val result = useCase.execute(task.id, Priority.HIGH)

    val error = (result as DeliveryResult.Error).error
    assertEquals(DomainError.InvalidPriorityChange("Task already completed"), error)
  }

  @Test
  fun unknownTaskId_returnsTaskNotFoundError() = runTest {
    val result = useCase.execute("missing", Priority.HIGH)

    val error = (result as DeliveryResult.Error).error
    assertEquals(DomainError.TaskNotFound, error)
  }
}

