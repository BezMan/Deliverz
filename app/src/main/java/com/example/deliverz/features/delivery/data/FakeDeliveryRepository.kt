package com.example.deliverz.features.delivery.data

import com.example.deliverz.core.di.ApplicationScope
import com.example.deliverz.features.delivery.domain.DeliveryRepository
import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.features.delivery.domain.model.Location
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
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
  private val scenarioProvider: DeliveryScenarioProvider,
) : DeliveryRepository {
  private val tasks = MutableStateFlow<List<DeliveryTask>>(emptyList())
  private var queueJob: Job? = null

  override suspend fun createTask(
    priority: Priority,
    origin: Location,
    destination: Location,
    estimatedArrivalSeconds: Long,
  ): DeliveryResult<DeliveryTask> {
    val task =
      DeliveryTask(
        id = UUID.randomUUID().toString(),
        createdAt = System.currentTimeMillis(),
        priority = priority,
        origin = origin,
        destination = destination,
        status = TaskStatus.QUEUED,
        assignedRobotId = null,
        estimatedArrivalSeconds = estimatedArrivalSeconds,
        errorMessage = null,
      )
    tasks.value = tasks.value + task
    ensureQueueProcessor()
    return DeliveryResult.Success(task)
  }

  override fun observeAllTasks(): Flow<List<DeliveryTask>> = tasks.map { it.sortedForDisplay() }

  override suspend fun updatePriority(
    taskId: String,
    newPriority: Priority,
  ): DeliveryResult<Unit> {
    val existing = tasks.value.firstOrNull { it.id == taskId }
      ?: return DeliveryResult.Error(DomainError.TaskNotFound)
    tasks.value = tasks.value.replace(existing.copy(priority = newPriority))
    return DeliveryResult.Success(Unit)
  }

  override suspend fun retryTask(taskId: String): DeliveryResult<DeliveryTask> {
    val existing = tasks.value.firstOrNull { it.id == taskId }
      ?: return DeliveryResult.Error(DomainError.TaskNotFound)
    val retried =
      existing.copy(
        status = TaskStatus.QUEUED,
        assignedRobotId = null,
        retryCount = existing.retryCount + 1,
        errorMessage = null,
      )
    tasks.value = tasks.value.replace(retried)
    ensureQueueProcessor()
    return DeliveryResult.Success(retried)
  }

  override suspend fun cancelTask(taskId: String): DeliveryResult<Unit> {
    val existing = tasks.value.firstOrNull { it.id == taskId }
      ?: return DeliveryResult.Error(DomainError.TaskNotFound)
    
    tasks.value = tasks.value.filter { it.id != taskId }
    // If we cancelled the active task, the queue processor will see no active tasks
    // in the next loop iteration (IDLE_DELAY_MS) and start the next one.
    return DeliveryResult.Success(Unit)
  }

  override fun getMockLocations(): List<Location> = mockLocations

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
            // Re-evaluate immediately
          } else {
            delay(IDLE_DELAY_MS)
            continue
          }
        }
        val nextTask = tasks.value.nextQueuedTask() ?: run {
          delay(IDLE_DELAY_MS)
          continue
        }
        runTask(nextTask)
      }
    }.also { queueJob = it }
  }

  private suspend fun runTask(task: DeliveryTask) {
    if (!updateTaskIfPresent(task.id) { it.copy(status = TaskStatus.DISPATCHED, assignedRobotId = ROBOT_ID) }) return
    delay(DISPATCH_DELAY_MS)
    if (!updateTaskIfPresent(task.id) { it.copy(status = TaskStatus.IN_TRANSIT) }) return
    delay(IN_TRANSIT_START_DELAY_MS)

    when (scenarioProvider.nextScenario()) {
      DeliveryScenario.NORMAL -> finishDelivery(task.id, task.estimatedArrivalSeconds)
      DeliveryScenario.STUCK_RECOVERED -> runRecoveredStuckDelivery(task.id, task.estimatedArrivalSeconds)
      DeliveryScenario.STUCK_FAILED -> runFailedStuckDelivery(task.id, task.estimatedArrivalSeconds)
    }
  }

  private suspend fun finishDelivery(taskId: String, etaSeconds: Long?) {
    val delayTime = (etaSeconds ?: DEFAULT_ETA_SECONDS) * DELIVERY_DELAY_SCALE_MS
    delay(delayTime)
    updateTaskIfPresent(taskId) { it.copy(status = TaskStatus.DELIVERED, errorMessage = null, completedAt = System.currentTimeMillis()) }
  }

  private suspend fun runRecoveredStuckDelivery(taskId: String, etaSeconds: Long?) {
    delay(((etaSeconds ?: DEFAULT_ETA_SECONDS) * DELIVERY_DELAY_SCALE_MS) / 2)
    if (!updateTaskIfPresent(taskId) {
      it.copy(status = TaskStatus.STUCK, errorMessage = "Obstacle detected - re-routing")
    }) return
    delay(STUCK_DELAY_MS)
    if (!updateTaskIfPresent(taskId) { it.copy(status = TaskStatus.IN_TRANSIT, errorMessage = null) }) return
    finishDelivery(taskId, etaSeconds)
  }

  private suspend fun runFailedStuckDelivery(taskId: String, etaSeconds: Long?) {
    delay(((etaSeconds ?: DEFAULT_ETA_SECONDS) * DELIVERY_DELAY_SCALE_MS) / 2)
    if (!updateTaskIfPresent(taskId) {
      it.copy(status = TaskStatus.STUCK, errorMessage = "Obstacle detected - re-routing")
    }) return
    delay(STUCK_DELAY_MS)
    updateTaskIfPresent(taskId) { it.copy(status = TaskStatus.FAILED, errorMessage = "Could not re-route", completedAt = System.currentTimeMillis()) }
  }

  private fun updateTaskIfPresent(taskId: String, update: (DeliveryTask) -> DeliveryTask): Boolean {
    val exists = tasks.value.any { it.id == taskId }
    if (!exists) return false
    tasks.value = tasks.value.map { task -> if (task.id == taskId) update(task) else task }
    return true
  }

  private companion object {
    const val ROBOT_ID = "robot-1"
    const val DEFAULT_ETA_SECONDS = 30L
    const val DISPATCH_DELAY_MS = 1_500L
    const val IN_TRANSIT_START_DELAY_MS = 2_000L
    const val DELIVERY_DELAY_SCALE_MS = 1_000L
    const val STUCK_DELAY_MS = 8_000L
    const val IDLE_DELAY_MS = 250L

    val mockLocations =
      listOf(
        Location("Pharmacy", x = 10.0, y = 15.0, floor = 1),
        Location("ICU", x = 60.0, y = 70.0, floor = 3),
        Location("Lab", x = 30.0, y = 40.0, floor = 2),
        Location("Storage", x = 5.0, y = 8.0, floor = 1),
        Location("Radiology", x = 55.0, y = 35.0, floor = 2),
        Location("Ward 3B", x = 80.0, y = 60.0, floor = 2),
      )
  }
}

private fun List<DeliveryTask>.replace(task: DeliveryTask): List<DeliveryTask> =
  map { if (it.id == task.id) task else it }

private fun List<DeliveryTask>.nextQueuedTask(): DeliveryTask? =
  filter { it.status == TaskStatus.QUEUED }.minWithOrNull(
    compareBy<DeliveryTask> { it.priority.queueOrder() }.thenBy { it.createdAt }
  )

private fun List<DeliveryTask>.sortedForDisplay(): List<DeliveryTask> =
  sortedWith(
    compareBy<DeliveryTask> { it.status.displayOrder() }
      .thenByDescending { it.completedAt ?: 0L }
      .thenBy { it.priority.queueOrder() }
      .thenBy { it.createdAt }
  )

private fun TaskStatus.isActive(): Boolean =
  this == TaskStatus.DISPATCHED || this == TaskStatus.IN_TRANSIT || this == TaskStatus.STUCK

private fun TaskStatus.displayOrder(): Int =
  when (this) {
    TaskStatus.STUCK -> 0
    TaskStatus.IN_TRANSIT -> 1
    TaskStatus.DISPATCHED -> 2
    TaskStatus.QUEUED -> 3
    TaskStatus.FAILED -> 4
    TaskStatus.DELIVERED -> 5
  }

private fun Priority.queueOrder(): Int =
  when (this) {
    Priority.HIGH -> 0
    Priority.NORMAL -> 1
  }

