package com.example.deliverz.features.delivery.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TaskType {
    DELIVERY,
    PICKUP,
    DROP_OFF
}
