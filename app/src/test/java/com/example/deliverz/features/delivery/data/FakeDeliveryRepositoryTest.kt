package com.example.deliverz.features.delivery.data

import com.example.deliverz.features.delivery.domain.model.Location
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@ExperimentalCoroutinesApi
class FakeDeliveryRepositoryTest {
  @Test
  fun createTask_addsQueuedTask() = runTest {
    val repository = repository(this)

    val result = repository.createTask(Priority.HIGH, pharmacy, icu, estimatedArrivalSeconds = 1)

    val task = (result as DeliveryResult.Success).data
    assertEquals(TaskStatus.QUEUED, task.status)
  }

  @Test
  fun queueProcessor_runsOneTaskAtATime() = runTest {
    val repository = repository(this)
    val first = (repository.createTask(Priority.NORMAL, pharmacy, icu, 1) as DeliveryResult.Success).data
    val second = (repository.createTask(Priority.NORMAL, icu, pharmacy, 1) as DeliveryResult.Success).data

    advanceUntilIdle()

    val tasks = repository.observeAllTasks().first()
    assertEquals(TaskStatus.DELIVERED, tasks.first { it.id == first.id }.status)
    assertEquals(TaskStatus.DELIVERED, tasks.first { it.id == second.id }.status)
  }

  @Test
  fun retryTask_preservesIdAndMovesTaskBackToQueued() = runTest {
    val repository = repository(this, DeliveryScenario.STUCK_FAILED)
    val failed = (repository.createTask(Priority.HIGH, pharmacy, icu, 1) as DeliveryResult.Success).data
    advanceUntilIdle()

    val result = repository.retryTask(failed.id)

    val retried = (result as DeliveryResult.Success).data
    assertEquals(failed.id, retried.id)
    assertEquals(TaskStatus.QUEUED, retried.status)
    assertEquals(Priority.HIGH, retried.priority)
    assertEquals(1, retried.retryCount)
    advanceUntilIdle()
  }

  @Test
  fun stuckFailedScenario_emitsFailed() = runTest {
    val repository = repository(this, DeliveryScenario.STUCK_FAILED)
    val task = (repository.createTask(Priority.HIGH, pharmacy, icu, 1) as DeliveryResult.Success).data

    advanceUntilIdle()

    val tasks = repository.observeAllTasks().first()
    assertEquals(TaskStatus.FAILED, tasks.first { it.id == task.id }.status)
    assertTrue(tasks.first { it.id == task.id }.errorMessage!!.isNotBlank())
  }

  private fun repository(
    scope: CoroutineScope,
    scenario: DeliveryScenario = DeliveryScenario.NORMAL,
  ): FakeDeliveryRepository =
    FakeDeliveryRepository(scope, object : DeliveryScenarioProvider {
      override fun nextScenario(): DeliveryScenario = scenario
    })

  private companion object {
    val pharmacy = Location("Pharmacy", x = 10.0, y = 15.0, floor = 1)
    val icu = Location("ICU", x = 60.0, y = 70.0, floor = 3)
  }
}
