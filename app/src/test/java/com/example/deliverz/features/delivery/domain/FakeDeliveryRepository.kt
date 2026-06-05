package com.example.deliverz.features.delivery.domain

import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.features.delivery.domain.model.Location
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.result.DeliveryResult
import com.example.deliverz.features.delivery.domain.result.DomainError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeDeliveryRepository : DeliveryRepository {
  private val tasks = MutableStateFlow<List<DeliveryTask>>(emptyList())
  private var nextId = 1
  private var nextCreatedAt = 1L

  override suspend fun createTask(
    priority: Priority,
    origin: Location,
    destination: Location,
    estimatedArrivalSeconds: Long,
  ): DeliveryResult<DeliveryTask> {
    val task =
      DeliveryTask(
        id = "task-${nextId++}",
        createdAt = nextCreatedAt++,
        priority = priority,
        origin = origin,
        destination = destination,
        status = TaskStatus.QUEUED,
        assignedRobotId = null,
        estimatedArrivalSeconds = estimatedArrivalSeconds,
        errorMessage = null,
      )
    tasks.value += task
    return DeliveryResult.Success(task)
  }

  override fun observeAllTasks(): Flow<List<DeliveryTask>> = tasks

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
      )
    tasks.value = tasks.value.map { if (it.id == taskId) retried else it }
    return DeliveryResult.Success(retried)
  }

  override fun getMockLocations(): List<Location> = listOf(pharmacy, icu)

  fun addTask(
    status: TaskStatus,
    priority: Priority = Priority.NORMAL,
    retryCount: Int = 0,
    errorMessage: String? = null,
  ): DeliveryTask {
    val task =
      DeliveryTask(
        id = "task-${nextId++}",
        createdAt = nextCreatedAt++,
        priority = priority,
        origin = pharmacy,
        destination = icu,
        status = status,
        assignedRobotId = if (status == TaskStatus.QUEUED) null else "robot-1",
        estimatedArrivalSeconds = 120,
        retryCount = retryCount,
        errorMessage = errorMessage,
      )
    tasks.value += task
    return task
  }

  fun task(id: String): DeliveryTask = tasks.value.first { it.id == id }

  private companion object {
    val pharmacy = Location("Pharmacy", x = 10.0, y = 15.0, floor = 1)
    val icu = Location("ICU", x = 60.0, y = 70.0, floor = 3)
  }
}

