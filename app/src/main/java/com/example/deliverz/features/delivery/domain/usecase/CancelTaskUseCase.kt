package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.features.delivery.domain.DeliveryRepository
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import javax.inject.Inject

class CancelTaskUseCase @Inject constructor(
    private val repository: DeliveryRepository
) {
    suspend operator fun invoke(taskId: String): DeliveryResult<Unit> {
        return repository.cancelTask(taskId)
    }
}
