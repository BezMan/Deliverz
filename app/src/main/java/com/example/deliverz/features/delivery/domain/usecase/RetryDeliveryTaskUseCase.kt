package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.features.delivery.domain.DeliveryRepository
import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class RetryDeliveryTaskUseCase
@Inject
constructor(
  private val repository: DeliveryRepository,
) {
  suspend fun execute(taskId: String): DeliveryResult<DeliveryTask> {
    val task =
      repository.observeAllTasks().first().firstOrNull { it.id == taskId }
        ?: return DeliveryResult.Error(DomainError.TaskNotFound)

    if (task.status != TaskStatus.FAILED) {
      return DeliveryResult.Error(DomainError.InvalidTask("Only failed tasks can be retried"))
    }

    return repository.retryTask(taskId)
  }
}

