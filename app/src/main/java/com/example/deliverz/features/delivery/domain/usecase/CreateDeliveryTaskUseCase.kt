package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.core.pathfinding.AStarPathfinder
import com.example.deliverz.core.util.RobotConstants
import com.example.deliverz.features.delivery.domain.DeliveryRepository
import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.core.pathfinding.hasSameCoordinatesAs
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class CreateDeliveryTaskUseCase
@Inject
constructor(
  private val repository: DeliveryRepository,
  private val pathfinder: AStarPathfinder,
) {
  suspend fun execute(
    priority: Priority,
    packageName: String,
    origin: GridPosition,
    destination: GridPosition,
  ): DeliveryResult<DeliveryTask> {
    if (origin.hasSameCoordinatesAs(destination)) {
      return DeliveryResult.Error(DomainError.InvalidTask("Origin and destination must differ"))
    }

    val robot = repository.observeRobotState().first()
    
    // Logic: If package is NOT in inventory, it's a pickup. Check capacity.
    if (packageName.isNotBlank() && !robot.inventory.contains(packageName)) {
        if (robot.inventory.size >= robot.maxCapacity) {
            return DeliveryResult.Error(DomainError.InvalidTask("Robot cargo is full (max 5 items)"))
        }
    }

    val path = pathfinder.findPath(origin, destination)
    val etaSeconds = if (path != null) {
        ((path.size - 1).coerceAtLeast(0) * RobotConstants.STEP_DELAY_MS) / 1000
    } else 0L

    return repository.createTask(priority, packageName, origin, destination, etaSeconds)
  }
}
