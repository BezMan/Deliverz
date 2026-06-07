package com.example.deliverz.core.domain

import com.example.deliverz.core.util.RobotConstants
import com.example.deliverz.core.pathfinding.AStarPathfinder
import com.example.deliverz.core.pathfinding.GridPosition
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

class EstimateArrivalUseCase @Inject constructor(
  private val pathfinder: AStarPathfinder
) {
  fun execute(from: GridPosition, to: GridPosition): Duration {
    val path = pathfinder.findPath(from, to)
    val steps = path?.size ?: 0
    val travelSteps = (steps - 1).coerceAtLeast(0)
    return (travelSteps * RobotConstants.STEP_DELAY_MS).milliseconds
  }
}
