package com.example.deliverz.features.delivery.ui

sealed interface UiEvent {
  data class ShowSnackbar(val message: String) : UiEvent
  data class TaskCreated(val taskId: String) : UiEvent
}

