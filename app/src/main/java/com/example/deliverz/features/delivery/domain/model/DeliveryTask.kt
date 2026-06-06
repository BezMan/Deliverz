package com.example.deliverz.features.delivery.domain.model

data class DeliveryTask(
  val id: String,
  val createdAt: Long,
  val priority: Priority,
  val origin: Location,
  val destination: Location,
  val status: TaskStatus,
  val assignedRobotId: String?,
  val estimatedArrivalSeconds: Long?,
  val retryCount: Int = 0,
  val errorMessage: String?,
  val completedAt: Long? = null,
)

