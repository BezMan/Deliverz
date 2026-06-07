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

/**
 * Lightweight repository for Unit Testing.
 *
 * This version is called "Test" because it omits the complex real-time simulation loops
 * found in the production repository. It provides extra "hooks" like [addTask] to
 * allow tests to instantly put the app into a specific state (e.g., testing list sorting
 * or priority logic) without waiting for robot travel.
 */
class TestDeliveryRepository(
    private val pathfinder: AStarPathfinder = AStarPathfinder()
) : DeliveryRepository {
  private val tasks = MutableStateFlow<List<DeliveryTask>>(emptyList())
  private val robot = MutableStateFlow(RobotState(GridPosition(1, 1), emptyList(), 0))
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

  override suspend fun cancelTask(taskId: String): DeliveryResult<Unit> {
    tasks.value = tasks.value.filter { it.id != taskId }
    return DeliveryResult.Success(Unit)
  }

  override fun getMockLocations(): List<GridPosition> = listOf(pharmacy, icu)

  /**
   * Helper for tests to inject a task in a specific state.
   */
  fun addTask(
    status: TaskStatus,
    priority: Priority = Priority.NORMAL,
    type: TaskType = TaskType.DELIVERY,
    errorMessage: String? = null,
  ): DeliveryTask {
    val path = pathfinder.findPath(pharmacy, icu) ?: emptyList()
    val task =
      DeliveryTask(
        id = "task-${nextId++}",
        createdAt = nextCreatedAt++,
        priority = priority,
        type = type,
        packageName = "Test",
        origin = pharmacy,
        destination = icu,
        status = status,
        assignedRobotId = if (status == TaskStatus.QUEUED) null else "robot-1",
        estimatedArrivalSeconds = 120,
        errorMessage = errorMessage,
        path = path,
        currentPathIndex = 0
      )
    tasks.value += task
    return task
  }

  fun setRobotPosition(pos: GridPosition) {
      robot.value = robot.value.copy(currentPosition = pos)
  }

  fun task(id: String): DeliveryTask = tasks.value.first { it.id == id }

  private companion object {
    val pharmacy = GridPosition(10, 15, "Pharmacy")
    val icu = GridPosition(45, 50, "ICU")
  }
}
