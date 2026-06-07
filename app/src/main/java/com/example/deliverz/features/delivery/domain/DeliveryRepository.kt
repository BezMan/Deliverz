package com.example.deliverz.features.delivery.domain

import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.features.delivery.domain.model.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.RobotState
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import kotlinx.coroutines.flow.Flow

interface DeliveryRepository {
  suspend fun createTask(
    priority: Priority,
    type: TaskType,
    packageName: String,
    origin: GridPosition,
    destination: GridPosition,
    estimatedArrivalSeconds: Long,
  ): DeliveryResult<DeliveryTask>

  fun observeAllTasks(): Flow<List<DeliveryTask>>
  fun observeRobotState(): Flow<RobotState>

  suspend fun updatePriority(
    taskId: String,
    newPriority: Priority,
  ): DeliveryResult<Unit>

  suspend fun retryTask(taskId: String): DeliveryResult<DeliveryTask>

  suspend fun cancelTask(taskId: String): DeliveryResult<Unit>

  fun getMockLocations(): List<GridPosition>
}
