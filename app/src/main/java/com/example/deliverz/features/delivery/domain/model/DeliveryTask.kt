package com.example.deliverz.features.delivery.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class DeliveryTask(
  val id: String,
  val createdAt: Long,
  val priority: Priority,
  val origin: GridPosition,
  val destination: GridPosition,
  val status: TaskStatus,
  val assignedRobotId: String?,
  val estimatedArrivalSeconds: Long?,
  val retryCount: Int = 0,
  val errorMessage: String?,
  val completedAt: Long? = null,
  val path: List<GridPosition> = emptyList(),
  val currentPathIndex: Int = 0,
) {
  val currentPosition: GridPosition? = path.getOrNull(currentPathIndex)
  val totalSteps: Int = path.size
  val remainingSteps: Int = (path.size - currentPathIndex).coerceAtLeast(0)
  val progress: Float = if (totalSteps > 1) currentPathIndex.toFloat() / (totalSteps - 1) else 0f
}
