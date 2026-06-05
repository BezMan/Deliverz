package com.example.deliverz.features.delivery.ui

import com.example.deliverz.features.delivery.domain.model.DeliveryTask

sealed interface DeliveryUiState {
  data object Loading : DeliveryUiState
  data class Success(val tasks: List<DeliveryTask>) : DeliveryUiState
  data class Error(val message: String) : DeliveryUiState
}

