package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.core.pathfinding.AStarPathfinder
import com.example.deliverz.core.util.RobotConstants
import com.example.deliverz.features.delivery.domain.DeliveryRepository
import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.core.pathfinding.hasSameCoordinatesAs
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import javax.inject.Inject

class CreateDeliveryTaskUseCase
@Inject
constructor(
  private val repository: DeliveryRepository,
  private val pathfinder: AStarPathfinder,
) {
  suspend fun execute(
    priority: Priority,
    type: TaskType,
    packageName: String,
    origin: GridPosition,
    destination: GridPosition,
  ): DeliveryResult<DeliveryTask> {
    if (origin.hasSameCoordinatesAs(destination)) {
      return DeliveryResult.Error(DomainError.InvalidTask("Origin and destination must differ"))
    }
    
    if (packageName.isBlank()) {
        return DeliveryResult.Error(DomainError.InvalidTask("Package name cannot be empty"))
    }

    val path = pathfinder.findPath(origin, destination)
    val etaSeconds = if (path != null) {
        ((path.size - 1).coerceAtLeast(0) * RobotConstants.STEP_DELAY_MS) / 1000
    } else 0L

    return repository.createTask(priority, type, packageName, origin, destination, etaSeconds)
  }
}
