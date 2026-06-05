package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.features.delivery.domain.FakeDeliveryRepository
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RetryDeliveryTaskUseCaseTest {
  private val repository = FakeDeliveryRepository()
  private val useCase = RetryDeliveryTaskUseCase(repository)

  @Test
  fun failedTask_movesBackToQueued_preservesIdAndCurrentPriority() = runTest {
    val failed =
      repository.addTask(
        status = TaskStatus.FAILED,
        priority = Priority.HIGH,
        retryCount = 2,
        errorMessage = "Could not re-route",
      )

    val result = useCase.execute(failed.id)

    val retried = (result as DeliveryResult.Success).data
    assertEquals(failed.id, retried.id)
    assertEquals(TaskStatus.QUEUED, retried.status)
    assertEquals(Priority.HIGH, retried.priority)
    assertEquals(3, retried.retryCount)
    assertEquals(null, retried.errorMessage)
  }

  @Test
  fun queuedTask_returnsInvalidTaskError() = runTest {
    val queued = repository.addTask(status = TaskStatus.QUEUED)

    val result = useCase.execute(queued.id)

    val error = (result as DeliveryResult.Error).error
    assertEquals(DomainError.InvalidTask("Only failed tasks can be retried"), error)
  }

  @Test
  fun unknownTaskId_returnsTaskNotFoundError() = runTest {
    val result = useCase.execute("missing")

    val error = (result as DeliveryResult.Error).error
    assertEquals(DomainError.TaskNotFound, error)
  }
}

