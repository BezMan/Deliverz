package com.example.deliverz.core.domain

import com.example.deliverz.features.delivery.domain.model.GridPosition
import com.example.deliverz.features.delivery.domain.usecase.FindShortestPathUseCase
import org.junit.Assert.assertEquals
import org.junit.Test

class EstimateArrivalUseCaseTest {
  private val useCase = EstimateArrivalUseCase(FindShortestPathUseCase())

  @Test
  fun sameFloor_knownCoords_returnsCorrectDuration() {
    val from = GridPosition(1, 1, "A")
    val to = GridPosition(4, 5, "B")

    val result = useCase.execute(from, to)

    // Manhattan distance is (4-1) + (5-1) = 3 + 4 = 7 steps.
    // 7 steps * 250ms = 1750ms
    assertEquals(1750L, result.inWholeMilliseconds)
  }

  @Test
  fun sameLocation_returnsZeroDuration() {
    val location = GridPosition(10, 15, "A")

    val result = useCase.execute(location, location)

    assertEquals(0L, result.inWholeMilliseconds)
  }
}
