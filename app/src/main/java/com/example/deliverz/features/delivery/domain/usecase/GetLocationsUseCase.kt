package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.DeliveryRepository
import javax.inject.Inject

class GetLocationsUseCase @Inject constructor(
    private val repository: DeliveryRepository
) {
    operator fun invoke(): List<GridPosition> {
        return repository.getMockLocations()
    }
}
