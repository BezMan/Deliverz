package com.example.deliverz.features.delivery.domain.result

sealed class DomainError {
  data object TaskNotFound : DomainError()
  data class InvalidTask(val reason: String) : DomainError()
  data class InvalidPriorityChange(val reason: String) : DomainError()
  data object RobotUnavailable : DomainError()
}

