package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.features.delivery.domain.DeliveryRepository
import com.example.deliverz.features.delivery.domain.model.RobotState
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveRobotStateUseCase @Inject constructor(
    private val repository: DeliveryRepository
) {
    operator fun invoke(): Flow<RobotState> {
        return repository.observeRobotState()
    }
}
