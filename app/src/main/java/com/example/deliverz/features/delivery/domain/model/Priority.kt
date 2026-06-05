package com.example.deliverz.features.delivery.domain.model

enum class Priority {
  HIGH,
  NORMAL,
}

fun Priority.toggled(): Priority =
  when (this) {
    Priority.HIGH -> Priority.NORMAL
    Priority.NORMAL -> Priority.HIGH
  }

