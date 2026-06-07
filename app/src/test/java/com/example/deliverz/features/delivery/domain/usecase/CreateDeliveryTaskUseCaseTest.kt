package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.features.delivery.domain.InMemoryDeliveryRepository
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import com.example.deliverz.core.pathfinding.AStarPathfinder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateDeliveryTaskUseCaseTest {
  private val pathfinder = AStarPathfinder()
  private val repository = InMemoryDeliveryRepository(pathfinder)
  private val useCase = CreateDeliveryTaskUseCase(repository, pathfinder)

  @Test
  fun validInput_createsTaskWithQueuedStatus() = runTest {
    val result = useCase.execute(Priority.HIGH, TaskType.PICKUP, "Medication", pharmacy, icu)

    assertTrue("Result should be Success but was $result", result is DeliveryResult.Success)
    val task = (result as DeliveryResult.Success).data
    assertEquals(TaskStatus.QUEUED, task.status)
  }

  @Test
  fun validInput_taskHasGeneratedId_notEmpty() = runTest {
    val result = useCase.execute(Priority.HIGH, TaskType.PICKUP, "Medication", pharmacy, icu)

    assertTrue("Result should be Success but was $result", result is DeliveryResult.Success)
    val task = (result as DeliveryResult.Success).data
    assertTrue(task.id.isNotBlank())
  }

  @Test
  fun sameOriginAndDestination_deliveryType_returnsError() = runTest {
    val sameCoordinates = pharmacy.copy(label = "Same spot")

    val result = useCase.execute(Priority.HIGH, TaskType.DELIVERY, "Medication", pharmacy, sameCoordinates)

    assertTrue("Result should be Error but was $result", result is DeliveryResult.Error)
    val error = (result as DeliveryResult.Error).error
    assertTrue(error is DomainError.InvalidTask)
    assertEquals("Origin and destination must differ for multi-stop deliveries", (error as DomainError.InvalidTask).reason)
  }

  @Test
  fun validInput_estimatedArrivalIsCalculated() = runTest {
    val result = useCase.execute(Priority.HIGH, TaskType.PICKUP, "Medication", pharmacy, icu)

    assertTrue("Result should be Success but was $result", result is DeliveryResult.Success)
    val task = (result as DeliveryResult.Success).data
    assertNotNull(task.estimatedArrivalSeconds)
    assertTrue(task.estimatedArrivalSeconds!! > 0)
  }

  private companion object {
    val pharmacy = GridPosition(10, 15, "Pharmacy")
    val icu = GridPosition(45, 50, "ICU")
  }
}
