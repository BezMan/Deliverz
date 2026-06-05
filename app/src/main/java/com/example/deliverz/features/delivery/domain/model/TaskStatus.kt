package com.example.deliverz.features.delivery.domain.model

enum class TaskStatus {
  QUEUED,
  DISPATCHED,
  IN_TRANSIT,
  STUCK,
  DELIVERED,
  FAILED,
}

fun TaskStatus.isPriorityEditable(): Boolean =
  this == TaskStatus.QUEUED || this == TaskStatus.DISPATCHED

