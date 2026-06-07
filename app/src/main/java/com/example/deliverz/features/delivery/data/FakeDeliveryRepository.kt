package com.example.deliverz.features.delivery.data

import com.example.deliverz.core.di.ApplicationScope
import com.example.deliverz.core.pathfinding.AStarPathfinder
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.core.util.RobotConstants
import com.example.deliverz.features.delivery.domain.DeliveryRepository
import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.RobotState
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Singleton
class FakeDeliveryRepository
@Inject
constructor(
  @ApplicationScope private val applicationScope: CoroutineScope,
  private val pathfinder: AStarPathfinder,
) : DeliveryRepository {
  private val tasks = MutableStateFlow<List<DeliveryTask>>(emptyList())
  private val robotState = MutableStateFlow(RobotState(GridPosition(1, 1, "Home Base"), emptyList()))
  private var queueJob: Job? = null

  override suspend fun createTask(
    priority: Priority,
    type: TaskType,
    packageName: String,
    origin: GridPosition,
    destination: GridPosition,
    estimatedArrivalSeconds: Long,
  ): DeliveryResult<DeliveryTask> {
    val currentRobot = robotState.value
    val allTasks = tasks.value

    val pendingPickups = allTasks.count { 
        (it.status == TaskStatus.QUEUED || it.status == TaskStatus.DISPATCHED) && 
        (it.type == TaskType.PICKUP || it.type == TaskType.DELIVERY) &&
        it.packageName.isNotBlank()
    }
    
    if (packageName.isNotBlank() && (type == TaskType.PICKUP || type == TaskType.DELIVERY)) {
        if (currentRobot.inventory.size + pendingPickups >= currentRobot.maxCapacity) {
            return DeliveryResult.Error(DomainError.InvalidTask("Robot cargo will be full (max 5 items)"))
        }
    }

    val path = pathfinder.findPath(origin, destination)
      ?: return DeliveryResult.Error(DomainError.InvalidTask("No path found between locations"))

    val task =
      DeliveryTask(
        id = UUID.randomUUID().toString(),
        createdAt = System.currentTimeMillis(),
        priority = priority,
        type = type,
        packageName = packageName,
        origin = origin,
        destination = destination,
        status = TaskStatus.QUEUED,
        assignedRobotId = ROBOT_ID,
        estimatedArrivalSeconds = estimatedArrivalSeconds,
        errorMessage = null,
        path = path,
      )
    tasks.value = tasks.value + task
    ensureQueueProcessor()
    return DeliveryResult.Success(task)
  }

  override fun observeAllTasks(): Flow<List<DeliveryTask>> = tasks.map { it.sortedForDisplay() }
  override fun observeRobotState(): Flow<RobotState> = robotState

  override suspend fun updatePriority(taskId: String, newPriority: Priority): DeliveryResult<Unit> {
    val existing = tasks.value.firstOrNull { it.id == taskId } ?: return DeliveryResult.Error(DomainError.TaskNotFound)
    tasks.value = tasks.value.replace(existing.copy(priority = newPriority))
    return DeliveryResult.Success(Unit)
  }

  override suspend fun retryTask(taskId: String): DeliveryResult<DeliveryTask> {
    val existing = tasks.value.firstOrNull { it.id == taskId } ?: return DeliveryResult.Error(DomainError.TaskNotFound)
    val path = pathfinder.findPath(existing.origin, existing.destination) ?: return DeliveryResult.Error(DomainError.InvalidTask("No path found for retry"))
    val retried = existing.copy(status = TaskStatus.QUEUED, assignedRobotId = null, retryCount = existing.retryCount + 1, errorMessage = null, path = path, currentPathIndex = 0, completedAt = null)
    tasks.value = tasks.value.replace(retried)
    ensureQueueProcessor()
    return DeliveryResult.Success(retried)
  }

  override suspend fun cancelTask(taskId: String): DeliveryResult<Unit> {
    tasks.value = tasks.value.filter { it.id != taskId }
    return DeliveryResult.Success(Unit)
  }

  override fun getMockLocations(): List<GridPosition> = mockLocations

  private fun ensureQueueProcessor() {
    if (queueJob?.isActive == true) return
    processQueue()
  }

  private fun processQueue() {
    applicationScope.launch {
      while (true) {
        val currentTasks = tasks.value
        if (currentTasks.any { it.status.isActive() }) {
          val activeTask = currentTasks.first { it.status.isActive() }
          if (tasks.value.none { it.id == activeTask.id }) { } else { delay(IDLE_DELAY_MS); continue }
        }
        val nextTask = tasks.value.nextQueuedTask(robotState.value.currentPosition, pathfinder) ?: run { delay(IDLE_DELAY_MS); continue }
        runTask(nextTask)
      }
    }.also { queueJob = it }
  }

  private suspend fun runTask(task: DeliveryTask) {
    val currentPos = robotState.value.currentPosition
    
    // For DROP_OFF, the "origin" is effectively where we are now.
    // We shouldn't travel back to the old origin if we've already moved.
    val actualOrigin = if (task.type == TaskType.DROP_OFF) currentPos else task.origin

    // 1. Calculate Path to Origin (Empty Travel)
    val servicePath = if (currentPos.x != actualOrigin.x || currentPos.y != actualOrigin.y) {
        pathfinder.findPath(currentPos, actualOrigin) ?: emptyList()
    } else emptyList<GridPosition>()

    val deadTimeSeconds = ((servicePath.size - 1).coerceAtLeast(0) * RobotConstants.STEP_DELAY_MS) / 1000
    
    if (!updateTaskIfPresent(task.id) { 
        it.copy(status = TaskStatus.DISPATCHED, servicePath = servicePath, estimatedArrivalSeconds = deadTimeSeconds) 
    }) return
    
    // Simulation: Move to Origin
    for (index in 0 until servicePath.size) {
        val remainingDeadTime = ((servicePath.size - 1 - index).coerceAtLeast(0) * RobotConstants.STEP_DELAY_MS) / 1000
        if (!updateTaskIfPresent(task.id) { it.copy(currentPathIndex = index, estimatedArrivalSeconds = remainingDeadTime) }) return
        robotState.value = robotState.value.copy(currentPosition = servicePath[index], totalStepsTaken = robotState.value.totalStepsTaken + 1)
        delay(RobotConstants.STEP_DELAY_MS)
    }

    // Reach Origin -> Trigger Pickup
    if (task.type == TaskType.PICKUP || task.type == TaskType.DELIVERY) {
        if (task.packageName.isNotBlank()) {
            robotState.value = robotState.value.copy(inventory = robotState.value.inventory + task.packageName)
        }
    }

    // 2. Start Delivery Path
    // Recalculate path from current physical position to destination to avoid "snapping"
    val deliveryPath = pathfinder.findPath(robotState.value.currentPosition, task.destination) ?: emptyList()
    
    if (!updateTaskIfPresent(task.id) { 
        it.copy(status = TaskStatus.IN_TRANSIT, path = deliveryPath, servicePath = servicePath, currentPathIndex = servicePath.size, estimatedArrivalSeconds = 0) 
    }) return

    // Simulation: Move to Destination
    for (index in 1 until deliveryPath.size) {
        val totalIndex = servicePath.size + index
        if (!updateTaskIfPresent(task.id) { it.copy(currentPathIndex = totalIndex) }) return
        robotState.value = robotState.value.copy(currentPosition = deliveryPath[index], totalStepsTaken = robotState.value.totalStepsTaken + 1)
        delay(RobotConstants.STEP_DELAY_MS)
    }

    // Reach Destination -> Complete current task
    completeTaskAtCurrentLocation(task.id)

    // BATCHING: Complete any other queued DROP_OFF tasks for this same destination
    val finalPos = robotState.value.currentPosition
    var nextBatchTask = tasks.value.find { it.status == TaskStatus.QUEUED && it.type == TaskType.DROP_OFF && it.destination.x == finalPos.x && it.destination.y == finalPos.y }
    
    while (nextBatchTask != null) {
        delay(500) // Small delay for "unloading" animation/logic
        completeTaskAtCurrentLocation(nextBatchTask.id)
        nextBatchTask = tasks.value.find { it.status == TaskStatus.QUEUED && it.type == TaskType.DROP_OFF && it.destination.x == finalPos.x && it.destination.y == finalPos.y }
    }
  }

  private fun completeTaskAtCurrentLocation(taskId: String) {
    val task = tasks.value.firstOrNull { it.id == taskId } ?: return
    
    // Side Effect: Remove from inventory if it's a drop-off or delivery
    if (task.type == TaskType.DROP_OFF || task.type == TaskType.DELIVERY) {
        if (task.packageName.isNotBlank()) {
            robotState.value = robotState.value.copy(inventory = robotState.value.inventory - task.packageName)
        }
    }

    updateTaskIfPresent(taskId) { 
        it.copy(status = TaskStatus.DELIVERED, completedAt = System.currentTimeMillis()) 
    }
  }

  private fun updateTaskIfPresent(taskId: String, update: (DeliveryTask) -> DeliveryTask): Boolean {
    val exists = tasks.value.any { it.id == taskId }
    if (!exists) return false
    tasks.value = tasks.value.map { task -> if (task.id == taskId) update(task) else task }
    return true
  }

  private companion object {
    const val ROBOT_ID = "robot-1"
    const val IDLE_DELAY_MS = 250L
    val mockLocations = listOf(
        GridPosition(1, 1, "Dock Station"),
        GridPosition(10, 15, "Pharmacy"),
        GridPosition(60, 80, "ICU"),
        GridPosition(32, 22, "Lab"),
        GridPosition(85, 12, "ER"),
        GridPosition(5, 8, "Storage"),
        GridPosition(65, 23, "Radiology"),
        GridPosition(90, 80, "Ward 3B")
    )
  }
}

private fun List<DeliveryTask>.replace(task: DeliveryTask): List<DeliveryTask> = map { if (it.id == task.id) task else it }

private fun List<DeliveryTask>.nextQueuedTask(robotPos: GridPosition, pathfinder: AStarPathfinder): DeliveryTask? {
    val queued = filter { it.status == TaskStatus.QUEUED }
    if (queued.isEmpty()) return null
    
    val highPriority = queued.filter { it.priority == Priority.HIGH }
    if (highPriority.isNotEmpty()) {
        return highPriority.minByOrNull { it.createdAt }
    }
    
    // Prioritize DROP_OFFs if we are already at the destination
    val atDestinationDropOff = queued.find { it.type == TaskType.DROP_OFF && it.destination.x == robotPos.x && it.destination.y == robotPos.y }
    if (atDestinationDropOff != null) return atDestinationDropOff

    return queued.minByOrNull { task ->
        val startPoint = if (task.type == TaskType.DROP_OFF) task.destination else task.origin
        pathfinder.findPath(robotPos, startPoint)?.size ?: Int.MAX_VALUE
    }
}

private fun List<DeliveryTask>.sortedForDisplay(): List<DeliveryTask> = sortedWith(compareBy<DeliveryTask> { it.status.displayOrder() }.thenByDescending { it.completedAt ?: 0L }.thenBy { it.priority.queueOrder() }.thenBy { it.createdAt })
private fun TaskStatus.isActive(): Boolean = this == TaskStatus.DISPATCHED || this == TaskStatus.IN_TRANSIT
private fun TaskStatus.displayOrder(): Int = when (this) { TaskStatus.IN_TRANSIT -> 0; TaskStatus.DISPATCHED -> 1; TaskStatus.QUEUED -> 2; TaskStatus.FAILED -> 3; TaskStatus.DELIVERED -> 4 }
private fun Priority.queueOrder(): Int = when (this) { Priority.HIGH -> 0; Priority.NORMAL -> 1 }
