package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.core.domain.EstimateArrivalUseCase
import com.example.deliverz.features.delivery.domain.FakeDeliveryRepository
import com.example.deliverz.features.delivery.domain.model.Location
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateDeliveryTaskUseCaseTest {
  private val repository = FakeDeliveryRepository()
  private val useCase = CreateDeliveryTaskUseCase(repository, EstimateArrivalUseCase())

  @Test
  fun validInput_createsTaskWithQueuedStatus() = runTest {
    val result = useCase.execute(Priority.HIGH, pharmacy, icu)

    val task = (result as DeliveryResult.Success).data
    assertEquals(TaskStatus.QUEUED, task.status)
  }

  @Test
  fun validInput_taskHasGeneratedId_notEmpty() = runTest {
    val result = useCase.execute(Priority.HIGH, pharmacy, icu)

    val task = (result as DeliveryResult.Success).data
    assertTrue(task.id.isNotBlank())
  }

  @Test
  fun validInput_taskHasCorrectPriorityAndLocations() = runTest {
    val result = useCase.execute(Priority.NORMAL, pharmacy, icu)

    val task = (result as DeliveryResult.Success).data
    assertEquals(Priority.NORMAL, task.priority)
    assertEquals(pharmacy, task.origin)
    assertEquals(icu, task.destination)
  }

  @Test
  fun sameOriginAndDestinationCoordinates_returnsInvalidTaskError() = runTest {
    val sameCoordinates = pharmacy.copy(label = "Same spot, different label")

    val result = useCase.execute(Priority.HIGH, pharmacy, sameCoordinates)

    val error = (result as DeliveryResult.Error).error
    assertTrue(error is DomainError.InvalidTask)
  }

  @Test
  fun validInput_estimatedArrivalIsCalculated_notNull() = runTest {
    val result = useCase.execute(Priority.HIGH, pharmacy, icu)

    val task = (result as DeliveryResult.Success).data
    assertNotNull(task.estimatedArrivalSeconds)
    assertTrue(task.estimatedArrivalSeconds!! > 0)
  }

  private companion object {
    val pharmacy = Location("Pharmacy", x = 10.0, y = 15.0, floor = 1)
    val icu = Location("ICU", x = 60.0, y = 70.0, floor = 3)
  }
}

