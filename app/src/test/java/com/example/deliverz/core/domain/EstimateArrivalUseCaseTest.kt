package com.example.deliverz.core.domain

import com.example.deliverz.features.delivery.domain.model.Location
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EstimateArrivalUseCaseTest {
  private val useCase = EstimateArrivalUseCase()

  @Test
  fun sameFloor_knownCoords_returnsCorrectDuration() {
    val from = Location("A", x = 0.0, y = 0.0, floor = 1)
    val to = Location("B", x = 3.0, y = 4.0, floor = 1)

    val result = useCase.execute(from, to)

    assertEquals(6.25, result.inWholeMilliseconds / 1000.0, 0.001)
  }

  @Test
  fun twoFloorsApart_addsCorrectPenalty() {
    val from = Location("A", x = 0.0, y = 0.0, floor = 1)
    val to = Location("B", x = 0.0, y = 0.0, floor = 3)

    val result = useCase.execute(from, to)

    assertEquals(60, result.inWholeSeconds)
  }

  @Test
  fun nullFloors_treatedAsFloorZero() {
    val from = Location("A", x = 0.0, y = 0.0, floor = null)
    val to = Location("B", x = 0.0, y = 0.0, floor = 2)

    val result = useCase.execute(from, to)

    assertEquals(60, result.inWholeSeconds)
  }

  @Test
  fun sameLocation_returnsNearZeroDuration() {
    val location = Location("A", x = 10.0, y = 15.0, floor = 1)

    val result = useCase.execute(location, location)

    assertTrue(result.inWholeSeconds < 1)
  }

  @Test
  fun oneFloorApart_addsSinglePenalty() {
    val from = Location("A", x = 0.0, y = 0.0, floor = 1)
    val to = Location("B", x = 0.0, y = 0.0, floor = 2)

    val result = useCase.execute(from, to)

    assertEquals(30, result.inWholeSeconds)
  }
}

