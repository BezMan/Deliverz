package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.features.delivery.domain.InMemoryDeliveryRepository
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateTaskPriorityUseCaseTest {
  private val repository = InMemoryDeliveryRepository()
  private val useCase = UpdateTaskPriorityUseCase(repository)

  @Test
  fun queuedTask_updatesPrioritySuccessfully() = runTest {
    val task = repository.addTask(status = TaskStatus.QUEUED, priority = Priority.NORMAL)

    val result = useCase.execute(task.id, Priority.HIGH)

    assertTrue(result is DeliveryResult.Success)
    assertEquals(Priority.HIGH, repository.task(task.id).priority)
  }

  @Test
  fun inTransitTask_returnsError() = runTest {
    val task = repository.addTask(status = TaskStatus.IN_TRANSIT)

    val result = useCase.execute(task.id, Priority.HIGH)

    assertTrue(result is DeliveryResult.Error)
  }
}

private fun assertTrue(actual: Any?) {
    if (actual != true) throw AssertionError("Expected true but was $actual")
}
