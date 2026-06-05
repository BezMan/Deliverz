package com.example.deliverz.features.delivery.domain.result

sealed class DeliveryResult<out T> {
  data class Success<T>(val data: T) : DeliveryResult<T>()
  data class Error(val error: DomainError) : DeliveryResult<Nothing>()
}

