package com.example.deliverz.features.delivery.domain.model

import com.example.deliverz.core.pathfinding.GridPosition
import kotlinx.serialization.Serializable

@Serializable
data class RobotState(
    val currentPosition: GridPosition,
    val inventory: List<String>,
    val totalStepsTaken: Long = 0,
    val maxCapacity: Int = 5
)
