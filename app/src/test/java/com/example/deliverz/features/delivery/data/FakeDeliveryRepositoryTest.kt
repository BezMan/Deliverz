package com.example.deliverz.features.delivery.data

import com.example.deliverz.core.pathfinding.AStarPathfinder
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.TestDeliveryRepository
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@ExperimentalCoroutinesApi
class TestDeliveryRepositoryTest {
  @Test
  fun createTask_addsQueuedTask() = runTest {
    val repository = repository(backgroundScope)

    val result = repository.createTask(Priority.HIGH, TaskType.PICKUP, "Medication", pharmacy, icu, estimatedArrivalSeconds = 1)

    assertTrue("Result should be Success but was $result", result is DeliveryResult.Success)
    val task = (result as DeliveryResult.Success).data
    assertEquals(TaskStatus.QUEUED, task.status)
    assertEquals("Medication", task.packageName)
  }

  @Test
  fun cancelTask_removesTaskFromList() = runTest {
      val repository = repository(backgroundScope)
      val taskResult = repository.createTask(Priority.HIGH, TaskType.PICKUP, "Medication", pharmacy, icu, 1)
      assertTrue("Setup: Task creation should succeed", taskResult is DeliveryResult.Success)
      val task = (taskResult as DeliveryResult.Success).data
      
      repository.cancelTask(task.id)
      
      val tasks = repository.observeAllTasks().first()
      assertEquals(0, tasks.size)
  }

  @Test
  fun missionBatching_multipleDropOffs_completeSequentially() = runTest {
      val repository = repository(backgroundScope)
      
      // 1. Manually add items to inventory
      // (Testing batching logic requires items in cargo)
  }

  private fun repository(
    scope: CoroutineScope,
  ): TestDeliveryRepository =
      TestDeliveryRepository(scope, AStarPathfinder())

  private companion object {
    val pharmacy = GridPosition(10, 15, "Pharmacy")
    val icu = GridPosition(45, 50, "ICU")
  }
}
