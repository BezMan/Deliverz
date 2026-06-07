package com.example.deliverz.features.delivery.domain.model

import com.example.deliverz.core.pathfinding.GridPosition
import kotlinx.serialization.Serializable

@Serializable
data class DeliveryTask(
  val id: String,
  val createdAt: Long,
  val completedAt: Long? = null,
  val priority: Priority,
  val type: TaskType,
  val packageName: String,
  val origin: GridPosition,
  val destination: GridPosition,
  val status: TaskStatus,
  val assignedRobotId: String? = null,
  val estimatedArrivalSeconds: Long?,
  val retryCount: Int = 0,
  val errorMessage: String? = null,
  val path: List<GridPosition> = emptyList(),
  val servicePath: List<GridPosition> = emptyList(),
  val currentPathIndex: Int = 0,
) {
  val currentPosition: GridPosition? = if (currentPathIndex < servicePath.size) {
    servicePath.getOrNull(currentPathIndex)
  } else {
    path.getOrNull(currentPathIndex - servicePath.size)
  }
  val totalSteps: Int = servicePath.size + path.size
  val remainingSteps: Int = (totalSteps - currentPathIndex).coerceAtLeast(0)
  val progress: Float = if (totalSteps > 1) currentPathIndex.toFloat() / (totalSteps - 1) else 0f
}
