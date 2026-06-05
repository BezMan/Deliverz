package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.features.delivery.domain.DeliveryRepository
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class UpdateTaskPriorityUseCase
@Inject
constructor(
  private val repository: DeliveryRepository,
) {
  suspend fun execute(
    taskId: String,
    newPriority: Priority,
  ): DeliveryResult<Unit> {
    val task =
      repository.observeAllTasks().first().firstOrNull { it.id == taskId }
        ?: return DeliveryResult.Error(DomainError.TaskNotFound)

    val error =
      when (task.status) {
        TaskStatus.QUEUED, TaskStatus.DISPATCHED -> null
        TaskStatus.IN_TRANSIT -> DomainError.InvalidPriorityChange("Robot already en route")
        TaskStatus.STUCK -> DomainError.InvalidPriorityChange("Robot is re-routing")
        TaskStatus.DELIVERED, TaskStatus.FAILED ->
          DomainError.InvalidPriorityChange("Task already completed")
      }

    if (error != null) return DeliveryResult.Error(error)
    return repository.updatePriority(taskId, newPriority)
  }
}

