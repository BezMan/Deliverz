package com.example.deliverz.features.delivery.domain

import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.RobotState
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import com.example.deliverz.core.pathfinding.AStarPathfinder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeDeliveryRepository(
    private val pathfinder: AStarPathfinder = AStarPathfinder()
) : DeliveryRepository {
  private val tasks = MutableStateFlow<List<DeliveryTask>>(emptyList())
  private val robot = MutableStateFlow(RobotState(GridPosition(1, 1), emptyList()))
  private var nextId = 1
  private var nextCreatedAt = 1L

  override suspend fun createTask(
    priority: Priority,
    type: TaskType,
    packageName: String,
    origin: GridPosition,
    destination: GridPosition,
    estimatedArrivalSeconds: Long,
  ): DeliveryResult<DeliveryTask> {
    val path = pathfinder.findPath(origin, destination)
      ?: return DeliveryResult.Error(DomainError.InvalidTask("No path found"))

    val task =
      DeliveryTask(
        id = "task-${nextId++}",
        createdAt = nextCreatedAt++,
        priority = priority,
        type = type,
        packageName = packageName,
        origin = origin,
        destination = destination,
        status = TaskStatus.QUEUED,
        assignedRobotId = null,
        estimatedArrivalSeconds = estimatedArrivalSeconds,
        errorMessage = null,
        path = path,
        currentPathIndex = 0
      )
    tasks.value += task
    return DeliveryResult.Success(task)
  }

  override fun observeAllTasks(): Flow<List<DeliveryTask>> = tasks
  override fun observeRobotState(): Flow<RobotState> = robot

  override suspend fun updatePriority(
    taskId: String,
    newPriority: Priority,
  ): DeliveryResult<Unit> {
    if (tasks.value.none { it.id == taskId }) {
      return DeliveryResult.Error(DomainError.TaskNotFound)
    }

    tasks.value = tasks.value.map { if (it.id == taskId) it.copy(priority = newPriority) else it }
    return DeliveryResult.Success(Unit)
  }

  override suspend fun retryTask(taskId: String): DeliveryResult<DeliveryTask> {
    val task = tasks.value.firstOrNull { it.id == taskId }
      ?: return DeliveryResult.Error(DomainError.TaskNotFound)
    val retried =
      task.copy(
        status = TaskStatus.QUEUED,
        retryCount = task.retryCount + 1,
        errorMessage = null,
        assignedRobotId = null,
        currentPathIndex = 0,
        completedAt = null
      )
    tasks.value = tasks.value.map { if (it.id == taskId) retried else it }
    return DeliveryResult.Success(retried)
  }

  override suspend fun cancelTask(taskId: String): DeliveryResult<Unit> {
    tasks.value = tasks.value.filter { it.id != taskId }
    return DeliveryResult.Success(Unit)
  }

  override fun getMockLocations(): List<GridPosition> = listOf(pharmacy, icu)

  fun addTask(
    status: TaskStatus,
    priority: Priority = Priority.NORMAL,
    retryCount: Int = 0,
    errorMessage: String? = null,
  ): DeliveryTask {
    val path = pathfinder.findPath(pharmacy, icu) ?: emptyList()
    val task =
      DeliveryTask(
        id = "task-${nextId++}",
        createdAt = nextCreatedAt++,
        priority = priority,
        type = TaskType.PICKUP,
        packageName = "Test",
        origin = pharmacy,
        destination = icu,
        status = status,
        assignedRobotId = if (status == TaskStatus.QUEUED) null else "robot-1",
        estimatedArrivalSeconds = 120,
        retryCount = retryCount,
        errorMessage = errorMessage,
        path = path,
        currentPathIndex = 0
      )
    tasks.value += task
    return task
  }

  fun task(id: String): DeliveryTask = tasks.value.first { it.id == id }

  private companion object {
    val pharmacy = GridPosition(10, 15, "Pharmacy")
    val icu = GridPosition(60, 70, "ICU")
  }
}
