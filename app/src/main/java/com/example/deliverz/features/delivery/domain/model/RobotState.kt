package com.example.deliverz.features.delivery.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class RobotState(
    val currentPosition: GridPosition,
    val inventory: List<String>,
    val maxCapacity: Int = 5
)
