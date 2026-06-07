package com.example.deliverz.features.delivery.data

import com.example.deliverz.core.pathfinding.AStarPathfinder
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@ExperimentalCoroutinesApi
class FakeDeliveryRepositoryTest {
  @Test
  fun createTask_addsQueuedTask() = runTest {
    val repository = repository(backgroundScope)

    val result = repository.createTask(Priority.HIGH, TaskType.PICKUP, "test", pharmacy, icu, estimatedArrivalSeconds = 1)

    val task = (result as DeliveryResult.Success).data
    assertEquals(TaskStatus.QUEUED, task.status)
  }

  @Test
  fun retryTask_preservesIdAndMovesTaskBackToQueued() = runTest {
    val repository = repository(backgroundScope)
    val taskResult = repository.createTask(Priority.HIGH, TaskType.PICKUP, "test", pharmacy, icu, 1)
    val task = (taskResult as DeliveryResult.Success).data
    
    val result = repository.retryTask(task.id)

    val retried = (result as DeliveryResult.Success).data
    assertEquals(task.id, retried.id)
    assertEquals(TaskStatus.QUEUED, retried.status)
    assertEquals(Priority.HIGH, retried.priority)
    assertEquals(1, retried.retryCount)
  }

  private fun repository(
    scope: CoroutineScope,
  ): FakeDeliveryRepository =
    FakeDeliveryRepository(scope, AStarPathfinder())

  private companion object {
    val pharmacy = GridPosition(10, 15, "Pharmacy")
    val icu = GridPosition(60, 70, "ICU")
  }
}
