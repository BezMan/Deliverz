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

/**
 * Production-ready simulation of a hospital delivery system.
 *
 * This repository is called "Simulated" because it performs real-time physics simulation
 * (moving the robot tile-by-tile) and handles the autonomous mission dispatching logic
 * using coroutines. It serves as the single source of truth for robot telemetry and task history.
 *
 * @property applicationScope The [CoroutineScope] used for background simulation tasks.
 * @property pathfinder The [AStarPathfinder] used for calculating optimal routes between grid positions.
 */
@Singleton
class SimulatedDeliveryRepository
@Inject
constructor(
    @param:ApplicationScope private val applicationScope: CoroutineScope,
    private val pathfinder: AStarPathfinder,
) : DeliveryRepository {
  /** The current list of all known delivery tasks, including queued, active, and completed. */
  private val tasks = MutableStateFlow<List<DeliveryTask>>(emptyList())
  
  /** Real-time telemetry of the robot, including position, inventory, and total distance traveled. */
  private val robotState = MutableStateFlow(RobotState(GridPosition(1, 1, "Home Base"), emptyList(), 0))
  
  /** The job responsible for the background queue processing loop. */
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
        if (currentRobot.inventory.size + pendingPickups >= RobotConstants.MAX_CARGO_CAPACITY) {
            return DeliveryResult.Error(DomainError.InvalidTask("Robot cargo will be full (max ${RobotConstants.MAX_CARGO_CAPACITY} items)"))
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
            assignedRobotId = null,
            estimatedArrivalSeconds = estimatedArrivalSeconds,
            errorMessage = null,
            path = path,
          )
      tasks.value += task.copy(assignedRobotId = RobotConstants.ROBOT_ID)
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

  override suspend fun cancelTask(taskId: String): DeliveryResult<Unit> {
    tasks.value = tasks.value.filter { it.id != taskId }
    return DeliveryResult.Success(Unit)
  }

  override fun getMockLocations(): List<GridPosition> = mockLocations

  /**
   * Starts or resumes the background queue processor if it's not already running.
   */
  private fun ensureQueueProcessor() {
    if (queueJob?.isActive == true) return
    processQueue()
  }

  /**
   * Main simulation loop that continuously monitors for new queued tasks.
   * If an active task is already running, it waits. Otherwise, it polls the
   * next best task to execute based on priority and distance.
   */
  private fun processQueue() {
    applicationScope.launch {
      while (true) {
        val currentTasks = tasks.value
        if (currentTasks.any { it.status.isActive() }) {
          val activeTask = currentTasks.first { it.status.isActive() }
          if (tasks.value.any { it.id == activeTask.id }) {
              delay(RobotConstants.IDLE_DELAY_MS)
              continue
          }
        }
        // Poll for the next eligible task; if the queue is empty, wait before checking again
        val nextTask = tasks.value.nextQueuedTask(robotState.value.currentPosition, pathfinder) ?: run { delay(RobotConstants.IDLE_DELAY_MS); continue }
        runTask(nextTask)
      }
    }.also { queueJob = it }
  }

  /**
   * Executes a specific delivery task by simulating movement through the grid.
   *
   * The execution happens in two phases:
   * 1. **Service Path**: Moving from the current robot position to the task's origin (pickup).
   * 2. **Delivery Path**: Moving from the origin to the task's destination (drop-off).
   *
   * This function also handles inventory changes (picking up/dropping off packages)
   * and batching of drop-off tasks at the final destination.
   *
   * @param task The [DeliveryTask] to execute.
   */
  private suspend fun runTask(task: DeliveryTask) {
    val currentPos = robotState.value.currentPosition
    
    // For DROP_OFF, the "origin" is effectively where we are now.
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
        delay(RobotConstants.UNLOAD_DELAY_MS) // Small delay for "unloading" animation/logic
        completeTaskAtCurrentLocation(nextBatchTask.id)
        nextBatchTask = tasks.value.find { it.status == TaskStatus.QUEUED && it.type == TaskType.DROP_OFF && it.destination.x == finalPos.x && it.destination.y == finalPos.y }
    }
  }

  /**
   * Completes a task at the current location and updates the robot's inventory
   * if the task involved dropping off a package.
   */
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
    val mockLocations = listOf(
        GridPosition(1, 1, "Dock Station"),
        GridPosition(10, 15, "Pharmacy"),
        GridPosition(60, 80, "ICU"),
        GridPosition(32, 22, "Lab"),
        GridPosition(85, 12, "ER"),
        GridPosition(10, 78, "Storage"),
        GridPosition(65, 23, "Radiology"),
        GridPosition(90, 80, "Ward 3B")
    )
  }
}

private fun List<DeliveryTask>.replace(task: DeliveryTask): List<DeliveryTask> = map { if (it.id == task.id) task else it }

  /**
   * Selects the next task to be processed from the queue based on the following heuristic:
   * 1. **Priority**: High priority tasks are always selected first (FIFO within priority).
   * 2. **Locality**: If there's a [TaskType.DROP_OFF] task for the robot's current location, it's prioritized.
   * 3. **Proximity**: Otherwise, the task with the shortest path from the current position is chosen.
   *
   * @param robotPos The current [GridPosition] of the robot.
   * @param pathfinder The [AStarPathfinder] used to calculate distances.
   * @return The next [DeliveryTask] to process, or null if no eligible tasks exist.
   */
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
