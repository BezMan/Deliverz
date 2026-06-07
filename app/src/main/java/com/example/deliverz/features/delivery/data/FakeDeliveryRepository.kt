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
    val allTasks = tasks.value
    val currentRobot = robotState.value

    if (type == TaskType.PICKUP) {
      if (currentRobot.inventory.size >= currentRobot.maxCapacity) {
        return DeliveryResult.Error(DomainError.InvalidTask("Robot is at max capacity"))
      }
      val isPackageBeingPickedUp = allTasks.filter { it.status != TaskStatus.DELIVERED && it.status != TaskStatus.FAILED }
        .any { it.packageName.equals(packageName, ignoreCase = true) }
      if (isPackageBeingPickedUp) {
        return DeliveryResult.Error(DomainError.InvalidTask("Package '$packageName' is already targeted by another task"))
      }
    } else {
      if (!currentRobot.inventory.contains(packageName)) {
        return DeliveryResult.Error(DomainError.InvalidTask("Package '$packageName' is not in robot inventory"))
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
          if (tasks.value.none { it.id == activeTask.id }) {
              // Task might have been cancelled
          } else {
              delay(IDLE_DELAY_MS)
              continue
          }
        }
        val nextTask = tasks.value.nextQueuedTask(robotState.value.currentPosition) ?: run { delay(IDLE_DELAY_MS); continue }
        runTask(nextTask)
      }
    }.also { queueJob = it }
  }

  private suspend fun runTask(task: DeliveryTask) {
    val currentPos = robotState.value.currentPosition
    val servicePath = if (currentPos.x != task.origin.x || currentPos.y != task.origin.y) {
        pathfinder.findPath(currentPos, task.origin) ?: emptyList()
    } else emptyList<GridPosition>()

    // ETA is the "dead time" (time to reach origin)
    val deadTimeSeconds = ((servicePath.size - 1).coerceAtLeast(0) * RobotConstants.STEP_DELAY_MS) / 1000
    
    if (!updateTaskIfPresent(task.id) { 
        it.copy(
            status = TaskStatus.DISPATCHED, 
            servicePath = servicePath, 
            estimatedArrivalSeconds = deadTimeSeconds
        ) 
    }) return
    
    // Simulate dead time travel (if any)
    for (index in 0 until servicePath.size) {
        val remainingDeadTime = ((servicePath.size - 1 - index).coerceAtLeast(0) * RobotConstants.STEP_DELAY_MS) / 1000
        if (!updateTaskIfPresent(task.id) { it.copy(currentPathIndex = index, estimatedArrivalSeconds = remainingDeadTime) }) return
        
        robotState.value = robotState.value.copy(
            currentPosition = servicePath[index],
            totalStepsTaken = robotState.value.totalStepsTaken + 1
        )
        delay(RobotConstants.STEP_DELAY_MS)
    }

    // Now start the actual delivery
    if (!updateTaskIfPresent(task.id) { 
        it.copy(
            status = TaskStatus.IN_TRANSIT, 
            currentPathIndex = servicePath.size, 
            estimatedArrivalSeconds = 0 // Hide ETA during delivery
        ) 
    }) return

    for (index in 0 until task.path.size) {
        val totalIndex = servicePath.size + index
        if (!updateTaskIfPresent(task.id) { it.copy(currentPathIndex = totalIndex) }) return
        
        robotState.value = robotState.value.copy(
            currentPosition = task.path[index],
            totalStepsTaken = robotState.value.totalStepsTaken + 1
        )
        delay(RobotConstants.STEP_DELAY_MS)
    }

    val finalTask = tasks.value.firstOrNull { it.id == task.id } ?: return
    if (finalTask.status == TaskStatus.IN_TRANSIT) {
        if (finalTask.type == TaskType.PICKUP) {
            robotState.value = robotState.value.copy(
                inventory = robotState.value.inventory + finalTask.packageName
            )
        } else {
            robotState.value = robotState.value.copy(
                inventory = robotState.value.inventory - finalTask.packageName
            )
        }
    }
    
    updateTaskIfPresent(task.id) { it.copy(status = TaskStatus.DELIVERED, errorMessage = null, completedAt = System.currentTimeMillis()) }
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

private fun List<DeliveryTask>.nextQueuedTask(robotPos: GridPosition): DeliveryTask? {
    val queued = filter { it.status == TaskStatus.QUEUED }
    if (queued.isEmpty()) return null
    
    val highPriority = queued.filter { it.priority == Priority.HIGH }
    if (highPriority.isNotEmpty()) {
        return highPriority.minByOrNull { it.createdAt }
    }
    
    // NORMAL priority: closest start point
    return queued.minByOrNull { task ->
        kotlin.math.abs(task.origin.x - robotPos.x) + kotlin.math.abs(task.origin.y - robotPos.y)
    }
}

private fun List<DeliveryTask>.sortedForDisplay(): List<DeliveryTask> = sortedWith(compareBy<DeliveryTask> { it.status.displayOrder() }.thenByDescending { it.completedAt ?: 0L }.thenBy { it.priority.queueOrder() }.thenBy { it.createdAt })
private fun TaskStatus.isActive(): Boolean = this == TaskStatus.DISPATCHED || this == TaskStatus.IN_TRANSIT
private fun TaskStatus.displayOrder(): Int = when (this) { TaskStatus.IN_TRANSIT -> 0; TaskStatus.DISPATCHED -> 1; TaskStatus.QUEUED -> 2; TaskStatus.FAILED -> 3; TaskStatus.DELIVERED -> 4 }
private fun Priority.queueOrder(): Int = when (this) { Priority.HIGH -> 0; Priority.NORMAL -> 1 }
