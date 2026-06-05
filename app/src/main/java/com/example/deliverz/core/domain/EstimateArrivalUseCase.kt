package com.example.deliverz.core.domain

import com.example.deliverz.core.util.RobotConstants
import com.example.deliverz.features.delivery.domain.model.Location
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class EstimateArrivalUseCase @Inject constructor() {
  fun execute(from: Location, to: Location): Duration {
    val horizontal = sqrt((from.x - to.x).pow(2) + (from.y - to.y).pow(2))
    val floorPenalty =
      abs((from.floor ?: 0) - (to.floor ?: 0)) * RobotConstants.FLOOR_TRANSITION_SECONDS
    return (horizontal / RobotConstants.SPEED_MPS + floorPenalty).seconds
  }
}

